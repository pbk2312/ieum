package com.ieum.planning.adapter.input.web.schedule

import com.ieum.planning.accessToken
import com.ieum.planning.support.IntegrationTest
import com.jayway.jsonpath.JsonPath
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.RepeatedTest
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
class ScheduleApiTest(
    @Autowired private val mockMvc: MockMvc,
) {
    private val owner = newMemberId()
    private val member = newMemberId()
    private val stranger = newMemberId()
    private val date = LocalDate.now(ZoneId.of("Asia/Seoul")).plusDays(7)
    private val gatheringPath = createGathering()
    private val meetupPath = createMeetup()
    private val path = "$meetupPath/schedule"

    @Test
    fun `후보를 올리고 투표하고 확정한다`() {
        call(HttpMethod.GET, path, member).andExpect {
            status { isOk() }
            content {
                json(
                    """{"success":true,"data":{"confirmedCandidateId":null,"candidates":[]},"error":null}""",
                    JsonCompareMode.STRICT,
                )
            }
        }
        propose("19:00").andExpect { status { isCreated() } }
        val id = candidateIds().single()
        call(HttpMethod.PUT, "$path/candidates/$id/votes/me", owner).andExpect { status { isOk() } }

        call(HttpMethod.PUT, "$path/confirmation", owner, """{"candidateId":$id}""").andExpect {
            status { isOk() }
            content {
                json(
                    """
                    {"success":true,"error":null,"data":{"confirmedCandidateId":$id,"candidates":[
                      {"id":$id,"date":"$date","startTime":"19:00","proposerId":$member,"voterIds":[$owner]}]}}
                    """,
                    JsonCompareMode.STRICT,
                )
            }
        }
        propose("20:00").andExpect {
            status { isConflict() }
            jsonPath("$.error.code") { value("CONFLICT") }
        }
        call(HttpMethod.DELETE, "$path/confirmation", owner).andExpect {
            status { isOk() }
            jsonPath("$.data.confirmedCandidateId") { value(null) }
        }
    }

    @Test
    fun `투표를 취소하고 후보를 삭제하면 바뀐 일정을 반환한다`() {
        propose(null).andExpect { jsonPath("$.data.candidates[0].startTime") { value(null) } }
        val candidate = "$path/candidates/${candidateIds().single()}"
        call(HttpMethod.PUT, "$candidate/votes/me", member)

        call(HttpMethod.DELETE, "$candidate/votes/me", member).andExpect {
            status { isOk() }
            jsonPath("$.data.candidates[0].voterIds.length()") { value(0) }
        }
        call(HttpMethod.DELETE, candidate, member).andExpect {
            status { isOk() }
            jsonPath("$.data.candidates.length()") { value(0) }
        }
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "{}",
            """{"date":null}""",
            """{"date":"2027-02-30"}""",
            """{"date":"2020-01-01"}""",
            """{"date":"DATET15:30:00Z"}""",
            """{"date":"DATET10:00:00"}""",
            """{"date":"DATE","startTime":"25:00"}""",
            """{"date":"DATE","startTime":"19:00:30"}""",
            """{"date":"DATE","startTime":"DATET19:00:00"}""",
        ],
    )
    fun `후보가 올바르지 않으면 400 이다`(body: String) {
        call(HttpMethod.POST, "$path/candidates", member, body.replace("DATE", "$date")).andExpect {
            status { isBadRequest() }
            jsonPath("$.success") { value(false) }
        }
    }

    @Test
    fun `확정할 후보를 보내지 않으면 400 이다`() {
        call(HttpMethod.PUT, "$path/confirmation", owner, "{}").andExpect { status { isBadRequest() } }
    }

    @Test
    fun `확정은 모임장만, 삭제는 올린 사람과 모임장만 할 수 있다`() {
        call(HttpMethod.POST, "$path/candidates", owner, body("19:00"))
        val id = candidateIds().single()

        call(HttpMethod.PUT, "$path/confirmation", member, """{"candidateId":$id}""")
            .andExpect { status { isForbidden() } }
        call(HttpMethod.DELETE, "$path/confirmation", member).andExpect { status { isForbidden() } }
        call(HttpMethod.DELETE, "$path/candidates/$id", member).andExpect { status { isForbidden() } }
    }

    @ParameterizedTest
    @CsvSource(
        "GET, ''",
        "POST, /candidates",
        "DELETE, /candidates/ID",
        "PUT, /candidates/ID/votes/me",
        "DELETE, /candidates/ID/votes/me",
        "PUT, /confirmation",
        "DELETE, /confirmation",
    )
    fun `참여하지 않은 회원에게 404 이고 토큰이 없으면 401 이다`(
        method: String,
        suffix: String,
    ) {
        propose("19:00")
        val id = candidateIds().single()
        val target = path + suffix.replace("ID", "$id")
        val body =
            when (suffix) {
                "/candidates" -> body("20:00")
                "/confirmation" -> """{"candidateId":$id}"""
                else -> null
            }

        call(HttpMethod.valueOf(method), target, stranger, body).andExpect {
            status { isNotFound() }
            jsonPath("$.error.message") { value("모임을 찾을 수 없습니다.") }
        }
        mockMvc.request(HttpMethod.valueOf(method), target).andExpect { status { isUnauthorized() } }
    }

    @Test
    fun `투표한 회원이 나가고 모임을 삭제할 수 있다`() {
        propose("19:00")
        val id = candidateIds().single()
        listOf(owner, member).forEach { call(HttpMethod.PUT, "$path/candidates/$id/votes/me", it) }

        call(HttpMethod.DELETE, "$gatheringPath/participants/me", member).andExpect { status { isNoContent() } }
        call(HttpMethod.GET, path, owner).andExpect {
            jsonPath("$.data.candidates[0].voterIds.length()") { value(1) }
            jsonPath("$.data.candidates[0].voterIds[0]") { value(owner) }
        }
        call(HttpMethod.DELETE, gatheringPath, owner).andExpect { status { isNoContent() } }
    }

    @RepeatedTest(5)
    fun `시간이 없는 같은 후보를 동시에 올리면 하나만 성공한다`() {
        val statuses = concurrently({ propose(null) }, { propose(null) })

        assertThat(statuses).containsExactlyInAnyOrder(201, 409)
        assertThat(candidateIds()).hasSize(1)
    }

    @RepeatedTest(5)
    fun `서로 다른 후보를 동시에 확정하면 하나만 성공한다`() {
        propose("10:00")
        propose("19:00")
        val requests =
            candidateIds().map { id ->
                { call(HttpMethod.PUT, "$path/confirmation", owner, """{"candidateId":$id}""") }
            }

        assertThat(concurrently(*requests.toTypedArray())).containsExactlyInAnyOrder(200, 409)
    }

    @RepeatedTest(5)
    fun `투표와 나가기가 겹쳐도 나간 회원의 표가 남지 않는다`() {
        propose("19:00")
        val id = candidateIds().single()

        val statuses =
            concurrently(
                { call(HttpMethod.PUT, "$path/candidates/$id/votes/me", member) },
                { call(HttpMethod.DELETE, "$gatheringPath/participants/me", member) },
            )

        assertThat(statuses[0]).isIn(200, 404)
        assertThat(statuses[1]).isEqualTo(204)
        call(HttpMethod.GET, path, owner).andExpect {
            jsonPath("$.data.candidates[0].voterIds.length()") { value(0) }
        }
    }

    @RepeatedTest(5)
    fun `약속 삭제와 후보 추가가 겹쳐도 오류 없이 약속이 지워진다`() {
        val statuses = concurrently({ call(HttpMethod.DELETE, meetupPath, member) }, { propose("19:00") })

        assertThat(statuses[0]).isEqualTo(204)
        assertThat(statuses[1]).isIn(201, 404)
        call(HttpMethod.GET, path, owner).andExpect {
            status { isNotFound() }
            jsonPath("$.error.message") { value("약속을 찾을 수 없습니다.") }
        }
    }

    private fun createMeetup(): String {
        val body =
            call(HttpMethod.POST, "$gatheringPath/meetups", member, """{"name":"1월 산행"}""")
                .andReturn()
                .response
                .contentAsString
        return "$gatheringPath/meetups/${JsonPath.read<Number>(body, "$.data.id")}"
    }

    private fun createGathering(): String {
        val body =
            call(HttpMethod.POST, "/api/gatherings", owner, """{"name":"주말 등산"}""")
                .andReturn()
                .response
                .contentAsString
        val inviteCode = JsonPath.read<String>(body, "$.data.inviteCode")
        call(HttpMethod.POST, "/api/gathering-invites/$inviteCode/join", member).andExpect { status { isOk() } }
        return "/api/gatherings/${JsonPath.read<Number>(body, "$.data.id")}"
    }

    private fun propose(time: String?): ResultActionsDsl = call(HttpMethod.POST, "$path/candidates", member, body(time))

    private fun body(time: String?): String =
        if (time == null) """{"date":"$date"}""" else """{"date":"$date","startTime":"$time"}"""

    private fun candidateIds(): List<Number> =
        JsonPath.read(
            call(HttpMethod.GET, path, owner).andReturn().response.contentAsString,
            "$.data.candidates[*].id",
        )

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
        private val memberIds = AtomicLong(3_000_000)

        fun newMemberId(): Long = memberIds.incrementAndGet()
    }
}
