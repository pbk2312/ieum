package com.ieum.planning.adapter.input.web.common

import com.ieum.planning.domain.exception.BusinessException
import com.ieum.planning.domain.exception.ErrorCode
import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.test.json.JsonCompareMode
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController

@WebMvcTest(GlobalExceptionHandlerTest.StubController::class)
@Import(GlobalExceptionHandlerTest.StubController::class)
@AutoConfigureMockMvc(addFilters = false)
class GlobalExceptionHandlerTest(
    @Autowired private val mockMvc: MockMvc,
) {
    @Test
    fun `성공 응답은 data 에 결과를 담는다`() {
        mockMvc.get("/stub/success").andExpect {
            status { isOk() }
            content { json("""{"success":true,"data":"결과","error":null}""", JsonCompareMode.STRICT) }
        }
    }

    @ParameterizedTest
    @CsvSource("INVALID_INPUT, 400", "FORBIDDEN, 403", "NOT_FOUND, 404", "CONFLICT, 409")
    fun `비즈니스 예외는 오류 코드에 맞는 HTTP 상태로 변환된다`(
        code: ErrorCode,
        expectedStatus: Int,
    ) {
        mockMvc.get("/stub/business/$code").andExpect {
            status { isEqualTo(expectedStatus) }
            content {
                json(
                    """{"success":false,"data":null,"error":{"code":"$code","message":"비즈니스 오류"}}""",
                    JsonCompareMode.STRICT,
                )
            }
        }
    }

    @Test
    fun `검증에 실패하면 문제가 된 필드를 알려 준다`() {
        mockMvc
            .post("/stub/validation") {
                contentType = MediaType.APPLICATION_JSON
                content = """{"name":""}"""
            }.andExpect {
                status { isBadRequest() }
                jsonPath("$.error.code") { value("BAD_REQUEST") }
                jsonPath("$.error.message") { value("name: 이름은 필수입니다.") }
            }
    }

    @Test
    fun `해석할 수 없는 본문은 400 으로 응답한다`() {
        mockMvc
            .post("/stub/validation") {
                contentType = MediaType.APPLICATION_JSON
                content = "{"
            }.andExpect {
                status { isBadRequest() }
                jsonPath("$.success") { value(false) }
                jsonPath("$.error.code") { value("BAD_REQUEST") }
            }
    }

    @Test
    fun `없는 경로는 공통 형식의 404 로 응답한다`() {
        mockMvc.get("/unknown").andExpect {
            status { isNotFound() }
            jsonPath("$.success") { value(false) }
            jsonPath("$.error.code") { value("NOT_FOUND") }
        }
    }

    @Test
    fun `예상하지 못한 예외의 내부 메시지는 노출하지 않는다`() {
        mockMvc.get("/stub/unexpected").andExpect {
            status { isInternalServerError() }
            content {
                json(
                    """
                    {
                      "success": false,
                      "data": null,
                      "error": {"code": "INTERNAL_SERVER_ERROR", "message": "서버에서 요청을 처리하지 못했습니다."}
                    }
                    """,
                    JsonCompareMode.STRICT,
                )
            }
        }
    }

    @RestController
    class StubController {
        @GetMapping("/stub/success")
        fun success(): ApiResponse<String> = ApiResponse.success("결과")

        @GetMapping("/stub/business/{code}")
        fun business(
            @PathVariable code: ErrorCode,
        ): Nothing = throw BusinessException(code, "비즈니스 오류")

        @PostMapping("/stub/validation")
        fun validation(
            @Valid @RequestBody request: StubRequest,
        ): ApiResponse<String> = ApiResponse.success(request.name)

        @GetMapping("/stub/unexpected")
        fun unexpected(): Nothing = error("내부 정보")
    }

    data class StubRequest(
        @field:NotBlank(message = "이름은 필수입니다.")
        val name: String,
    )
}
