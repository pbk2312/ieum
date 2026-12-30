package com.ieum.planning.adapter.input.web.gathering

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
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActionsDsl
import org.springframework.test.web.servlet.request
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLong

@IntegrationTest
class GatheringApiTest(
    @Autowired private val mockMvc: MockMvc,
    @Autowired private val jdbcTemplate: JdbcTemplate,
) {
    private val owner = newMemberId()
    private val member = newMemberId()
    private val stranger = newMemberId()

    @Test
    fun `모임을 만들면 201 과 조회 경로를 반환한다`() {
        val response =
            call(HttpMethod.POST, "/api/gatherings", owner, """{"name":"주말 등산","description":"북한산"}""")
                .andExpect {
                    status { isCreated() }
                    jsonPath("$.success") { value(true) }
                    jsonPath("$.data.name") { value("주말 등산") }
                    jsonPath("$.data.description") { value("북한산") }
                    jsonPath("$.data.ownerId") { value(owner) }
                    jsonPath("$.data.maxParticipants") { value(30) }
                    jsonPath("$.data.participants.length()") { value(1) }
                    jsonPath("$.data.participants[0].memberId") { value(owner) }
                    jsonPath("$.data.participants[0].owner") { value(true) }
                    jsonPath("$.data.participants[0].joinedAt") { exists() }
                }.andReturn()
                .response

        val inviteCode = JsonPath.read<String>(response.contentAsString, "$.data.inviteCode")
        call(HttpMethod.GET, requireNotNull(response.getHeader("Location")), owner).andExpect {
            status { isOk() }
            jsonPath("$.data.inviteCode") { value(inviteCode) }
        }
    }

    @ParameterizedTest
    @ValueSource(strings = ["""{"name":"가"}""", """{"description":"이름 없음"}""", """{"name":null}""", "{"])
    fun `생성 요청이 올바르지 않으면 400 이다`(body: String) {
        call(HttpMethod.POST, "/api/gatherings", owner, body).andExpect {
            status { isBadRequest() }
            jsonPath("$.success") { value(false) }
        }
    }

    @Test
    fun `내 모임 목록을 최신순으로 조회한다`() {
        val first = create()
        val second = create()
        join(first, member)

        call(HttpMethod.GET, "/api/gatherings", owner).andExpect {
            status { isOk() }
            jsonPath("$.data.length()") { value(2) }
            jsonPath("$.data[0].id") { value(second.id) }
            jsonPath("$.data[0].participantCount") { value(1) }
            jsonPath("$.data[1].id") { value(first.id) }
            jsonPath("$.data[1].participantCount") { value(2) }
            jsonPath("$.data[1].ownerId") { value(owner) }
        }
        call(HttpMethod.GET, "/api/gatherings", stranger).andExpect {
            status { isOk() }
            jsonPath("$.data.length()") { value(0) }
        }
    }

    @Test
    fun `모임 정보에서 보낸 값만 바꾼다`() {
        val gathering = create()

        call(HttpMethod.PATCH, gathering.path, owner, """{"name":"새 이름"}""").andExpect {
            status { isOk() }
            jsonPath("$.data.name") { value("새 이름") }
            jsonPath("$.data.description") { value("북한산") }
        }
        call(HttpMethod.PATCH, gathering.path, owner, """{"description":""}""").andExpect {
            status { isOk() }
            jsonPath("$.data.name") { value("새 이름") }
            jsonPath("$.data.description") { value(null) }
        }
        call(HttpMethod.PATCH, gathering.path, owner, """{"name":"가"}""").andExpect { status { isBadRequest() } }
    }

    @Test
    fun `모임을 삭제하면 모두에게 404 이고 코드도 무효다`() {
        val gathering = create()
        join(gathering, member)

        call(HttpMethod.DELETE, gathering.path, owner).andExpect { status { isNoContent() } }

        call(HttpMethod.GET, gathering.path, owner).andExpect { status { isNotFound() } }
        call(HttpMethod.GET, gathering.path, member).andExpect { status { isNotFound() } }
        call(HttpMethod.GET, gathering.invitePath, member).andExpect { status { isNotFound() } }
        assertThat(participantCount(gathering)).isZero()
    }

    @Test
    fun `미리보기는 참여자와 모임 ID 를 보여 주지 않는다`() {
        val gathering = create()

        call(HttpMethod.GET, gathering.invitePath, stranger).andExpect {
            status { isOk() }
            jsonPath("$.data.name") { value("주말 등산") }
            jsonPath("$.data.participantCount") { value(1) }
            jsonPath("$.data.maxParticipants") { value(30) }
            jsonPath("$.data.joined") { value(false) }
            jsonPath("$.data.gatheringId") { value(null) }
            jsonPath("$.data.length()") { value(5) }
        }
    }

    @Test
    fun `참여자의 미리보기는 모임 ID 를 알려 준다`() {
        val gathering = create()

        call(HttpMethod.GET, gathering.invitePath, owner).andExpect {
            status { isOk() }
            jsonPath("$.data.joined") { value(true) }
            jsonPath("$.data.gatheringId") { value(gathering.id) }
        }
    }

    @Test
    fun `초대 코드로 참여하고 다시 참여해도 한 번만 등록된다`() {
        val gathering = create()

        repeat(2) {
            join(gathering, member).andExpect {
                status { isOk() }
                jsonPath("$.data.id") { value(gathering.id) }
                jsonPath("$.data.ownerId") { value(owner) }
                jsonPath("$.data.participants.length()") { value(2) }
                jsonPath("$.data.participants[1].memberId") { value(member) }
                jsonPath("$.data.participants[1].owner") { value(false) }
            }
        }
    }

    @Test
    fun `없는 초대 코드는 404 다`() {
        val path = "/api/gathering-invites/unknown"

        call(HttpMethod.GET, path, stranger).andExpect { status { isNotFound() } }
        call(HttpMethod.POST, "$path/join", stranger).andExpect {
            status { isNotFound() }
            jsonPath("$.error.code") { value("NOT_FOUND") }
        }
    }

    @Test
    fun `정원이 차면 409 다`() {
        val gathering = create()
        fillTo(gathering, 30)

        join(gathering, stranger).andExpect {
            status { isConflict() }
            jsonPath("$.error.code") { value("CONFLICT") }
        }
    }

    @Test
    fun `재발급하면 새 코드만 쓸 수 있다`() {
        val gathering = create()

        val body =
            call(HttpMethod.POST, "${gathering.path}/invite-code", owner)
                .andExpect { status { isOk() } }
                .andReturn()
                .response
                .contentAsString
        val newCode = JsonPath.read<String>(body, "$.data.inviteCode")

        join(gathering, member).andExpect { status { isNotFound() } }
        join(gathering.copy(inviteCode = newCode), member).andExpect { status { isOk() } }
    }

    @Test
    fun `내보낸 회원은 이전 코드로 돌아올 수 없다`() {
        val gathering = create()
        join(gathering, member)

        call(HttpMethod.DELETE, "${gathering.path}/participants/$member", owner)
            .andExpect { status { isNoContent() } }

        call(HttpMethod.GET, gathering.path, member).andExpect { status { isNotFound() } }
        join(gathering, member).andExpect { status { isNotFound() } }
        call(HttpMethod.DELETE, "${gathering.path}/participants/$member", owner)
            .andExpect { status { isNotFound() } }
        call(HttpMethod.DELETE, "${gathering.path}/participants/$owner", owner)
            .andExpect { status { isConflict() } }
    }

    @Test
    fun `참여자는 나갈 수 있고 모임장은 409 다`() {
        val gathering = create()
        join(gathering, member)
        val path = "${gathering.path}/participants/me"

        call(HttpMethod.DELETE, path, member).andExpect { status { isNoContent() } }
        call(HttpMethod.DELETE, path, member).andExpect { status { isNotFound() } }
        call(HttpMethod.DELETE, path, owner).andExpect { status { isConflict() } }
    }

    @ParameterizedTest
    @CsvSource("PATCH, ''", "DELETE, ''", "POST, /invite-code", "DELETE, /participants/1")
    fun `관리 요청은 참여자에게 403 이고 참여하지 않은 회원에게 404 다`(
        method: String,
        suffix: String,
    ) {
        val gathering = create()
        join(gathering, member)
        val body = if (method == "PATCH") """{"name":"새 이름"}""" else null

        call(HttpMethod.valueOf(method), gathering.path + suffix, member, body).andExpect {
            status { isForbidden() }
            jsonPath("$.error.code") { value("FORBIDDEN") }
        }
        call(HttpMethod.valueOf(method), gathering.path + suffix, stranger, body).andExpect {
            status { isNotFound() }
        }
    }

    @Test
    fun `참여하지 않은 모임과 없는 모임의 응답이 같다`() {
        val existing = call(HttpMethod.GET, create().path, stranger).andExpect { status { isNotFound() } }
        val missing = call(HttpMethod.GET, "/api/gatherings/0", stranger).andExpect { status { isNotFound() } }

        assertThat(existing.andReturn().response.contentAsString)
            .isEqualTo(missing.andReturn().response.contentAsString)
    }

    @ParameterizedTest
    @CsvSource(
        "GET, /api/gatherings",
        "POST, /api/gatherings",
        "GET, /api/gatherings/1",
        "GET, /api/gathering-invites/code",
        "POST, /api/gathering-invites/code/join",
    )
    fun `토큰이 없으면 401 이다`(
        method: String,
        path: String,
    ) {
        mockMvc.request(HttpMethod.valueOf(method), path).andExpect { status { isUnauthorized() } }
    }

    @RepeatedTest(5)
    fun `한 자리에 두 명이 동시에 참여하면 한 명만 성공한다`() {
        val gathering = create()
        fillTo(gathering, 29)

        val statuses = concurrently({ join(gathering, member) }, { join(gathering, stranger) })

        assertThat(statuses).containsExactlyInAnyOrder(200, 409)
        assertThat(participantCount(gathering)).isEqualTo(30)
    }

    @RepeatedTest(5)
    fun `같은 회원이 동시에 참여해도 한 번만 등록된다`() {
        val gathering = create()

        val statuses = concurrently({ join(gathering, member) }, { join(gathering, member) })

        assertThat(statuses).containsExactly(200, 200)
        assertThat(participantCount(gathering)).isEqualTo(2)
    }

    @RepeatedTest(20)
    fun `참여와 재발급이 겹쳐도 교착 상태가 되지 않는다`() {
        val gathering = create()

        val statuses =
            concurrently(
                { join(gathering, member) },
                { call(HttpMethod.POST, "${gathering.path}/invite-code", owner) },
            )

        assertThat(statuses[0]).isIn(200, 404)
        assertThat(statuses[1]).isEqualTo(200)
    }

    @RepeatedTest(5)
    fun `참여와 삭제가 겹쳐도 참여자가 남지 않는다`() {
        val gathering = create()

        val statuses =
            concurrently({ join(gathering, member) }, { call(HttpMethod.DELETE, gathering.path, owner) })

        assertThat(statuses[0]).isIn(200, 404)
        assertThat(statuses[1]).isEqualTo(204)
        assertThat(participantCount(gathering)).isZero()
    }

    private data class Created(
        val id: Long,
        val inviteCode: String,
    ) {
        val path = "/api/gatherings/$id"
        val invitePath = "/api/gathering-invites/$inviteCode"
    }

    private fun create(): Created {
        val body =
            call(HttpMethod.POST, "/api/gatherings", owner, """{"name":"주말 등산","description":"북한산"}""")
                .andExpect { status { isCreated() } }
                .andReturn()
                .response
                .contentAsString
        return Created(
            id = JsonPath.read<Number>(body, "$.data.id").toLong(),
            inviteCode = JsonPath.read(body, "$.data.inviteCode"),
        )
    }

    private fun join(
        gathering: Created,
        memberId: Long,
    ): ResultActionsDsl = call(HttpMethod.POST, "${gathering.invitePath}/join", memberId)

    private fun fillTo(
        gathering: Created,
        count: Int,
    ) = repeat(count - 1) { join(gathering, newMemberId()).andExpect { status { isOk() } } }

    private fun participantCount(gathering: Created): Int? =
        jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM gathering_participants WHERE gathering_id = ?",
            Int::class.java,
            gathering.id,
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
        private val memberIds = AtomicLong(2_000_000)

        fun newMemberId(): Long = memberIds.incrementAndGet()
    }
}
