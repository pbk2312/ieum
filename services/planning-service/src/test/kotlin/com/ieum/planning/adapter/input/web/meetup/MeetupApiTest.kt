package com.ieum.planning.adapter.input.web.meetup

import com.ieum.planning.accessToken
import com.ieum.planning.domain.meetup.Meetup
import com.ieum.planning.support.IntegrationTest
import com.jayway.jsonpath.JsonPath
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.http.MediaType
import org.springframework.test.json.JsonCompareMode
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActionsDsl
import org.springframework.test.web.servlet.request
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLong

@IntegrationTest
class MeetupApiTest(
    @Autowired private val mockMvc: MockMvc,
) {
    private val owner = newMemberId()
    private val member = newMemberId()
    private val stranger = newMemberId()
    private val path = "${createGathering()}/meetups"

    @Test
    fun `약속을 만들고 일정을 확정하면 목록에 보인다`() {
        call(HttpMethod.GET, path, owner).andExpect {
            status { isOk() }
            jsonPath("$.data.length()") { value(0) }
        }
        val id = create("1월 산행")
        val date = LocalDate.now(ZoneId.of("Asia/Seoul")).plusDays(7)
        val schedule = "$path/$id/schedule"
        val proposed =
            call(HttpMethod.POST, "$schedule/candidates", member, """{"date":"$date","startTime":"19:00"}""")
        val candidateId = proposed.read<Number>("$.data.candidates[0].id")
        call(HttpMethod.PUT, "$schedule/confirmation", owner, """{"candidateId":$candidateId}""")

        call(HttpMethod.GET, path, owner).andExpect {
            status { isOk() }
            content {
                json(
                    """
                    {"success":true,"error":null,"data":[
                      {"id":$id,"name":"1월 산행","creatorId":$member,"candidateCount":1,"confirmedPlaceName":null,
                       "confirmed":{"date":"$date","startTime":"19:00"}}]}
                    """,
                    JsonCompareMode.STRICT,
                )
            }
        }
        call(HttpMethod.DELETE, "$path/$id", member).andExpect { status { isConflict() } }
    }

    @Test
    fun `이름을 바꾸고 삭제한다`() {
        val id = create("1월 산행")

        call(HttpMethod.PATCH, "$path/$id", member, """{"name":"2월 산행"}""").andExpect {
            status { isOk() }
            jsonPath("$.data.name") { value("2월 산행") }
            jsonPath("$.data.confirmed") { value(null) }
        }
        call(HttpMethod.DELETE, "$path/$id", owner).andExpect { status { isNoContent() } }
        call(HttpMethod.DELETE, "$path/$id", owner).andExpect {
            status { isNotFound() }
            jsonPath("$.error.message") { value("약속을 찾을 수 없습니다.") }
        }
    }

    @Test
    fun `모임장이 만든 약속을 다른 참여자가 바꾸거나 지울 수 없다`() {
        val id = create("1월 산행", owner)

        call(HttpMethod.PATCH, "$path/$id", member, """{"name":"2월 산행"}""").andExpect { status { isForbidden() } }
        call(HttpMethod.DELETE, "$path/$id", member).andExpect { status { isForbidden() } }
    }

    @ParameterizedTest
    @ValueSource(strings = ["{}", """{"name":null}""", """{"name":"가"}"""])
    fun `이름이 올바르지 않으면 400 이다`(body: String) {
        val id = create("1월 산행")

        call(HttpMethod.POST, path, member, body).andExpect { status { isBadRequest() } }
        call(HttpMethod.PATCH, "$path/$id", member, body).andExpect { status { isBadRequest() } }
    }

    @ParameterizedTest
    @CsvSource("GET, ''", "POST, ''", "PATCH, /ID", "DELETE, /ID")
    fun `참여하지 않은 회원에게 404 이고 토큰이 없으면 401 이다`(
        method: String,
        suffix: String,
    ) {
        val target = path + suffix.replace("ID", "${create("1월 산행")}")
        val body = if (method in listOf("POST", "PATCH")) """{"name":"2월 산행"}""" else null

        call(HttpMethod.valueOf(method), target, stranger, body).andExpect {
            status { isNotFound() }
            jsonPath("$.error.message") { value("모임을 찾을 수 없습니다.") }
        }
        mockMvc.request(HttpMethod.valueOf(method), target).andExpect { status { isUnauthorized() } }
    }

    @Test
    fun `마지막 한 자리에 약속을 동시에 만들면 하나만 성공한다`() {
        repeat(Meetup.MAX_PER_GATHERING - 1) { create("산행 $it") }

        val statuses =
            concurrently(
                { call(HttpMethod.POST, path, owner, """{"name":"1월 산행"}""") },
                { call(HttpMethod.POST, path, member, """{"name":"2월 산행"}""") },
            )

        assertThat(statuses).containsExactlyInAnyOrder(201, 409)
        call(HttpMethod.GET, path, owner).andExpect {
            jsonPath("$.data.length()") { value(Meetup.MAX_PER_GATHERING) }
        }
    }

    private fun createGathering(): String {
        val created = call(HttpMethod.POST, "/api/gatherings", owner, """{"name":"주말 등산"}""")
        val inviteCode = created.read<String>("$.data.inviteCode")
        call(HttpMethod.POST, "/api/gathering-invites/$inviteCode/join", member).andExpect { status { isOk() } }
        return "/api/gatherings/${created.read<Number>("$.data.id")}"
    }

    private fun create(
        name: String,
        memberId: Long = member,
    ): Number =
        call(HttpMethod.POST, path, memberId, """{"name":"$name"}""")
            .andExpect { status { isCreated() } }
            .read("$.data.id")

    private fun <T> ResultActionsDsl.read(jsonPath: String): T =
        JsonPath.read(andReturn().response.contentAsString, jsonPath)

    private fun concurrently(vararg requests: () -> ResultActionsDsl): List<Int> {
        val barrier = CyclicBarrier(requests.size)
        return Executors.newFixedThreadPool(requests.size).use { executor ->
            requests
                .map { request ->
                    executor.submit<Int> {
                        barrier.await()
                        request().andReturn().response.status
                    }
                }.map { it.get() }
        }
    }

    private fun call(
        method: HttpMethod,
        path: String,
        memberId: Long,
        body: String? = null,
    ): ResultActionsDsl =
        mockMvc.request(method, path) {
            header(HttpHeaders.AUTHORIZATION, "Bearer ${accessToken(memberId)}")
            if (body != null) {
                contentType = MediaType.APPLICATION_JSON
                content = body
            }
        }

    private companion object {
        private val memberIds = AtomicLong(4_000_000)

        fun newMemberId(): Long = memberIds.incrementAndGet()
    }
}
