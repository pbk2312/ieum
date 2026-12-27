package com.ieum.planning.adapter.input.web

import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest
import org.springframework.test.json.JsonCompareMode
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get

@WebMvcTest(HealthController::class)
@AutoConfigureMockMvc(addFilters = false)
class HealthControllerTest(
    @Autowired private val mockMvc: MockMvc,
) {
    @Test
    fun `서비스 상태와 이름을 반환한다`() {
        mockMvc.get("/api/v1/health").andExpect {
            status { isOk() }
            content { json("""{"status":"OK","service":"planning-service"}""", JsonCompareMode.STRICT) }
        }
    }
}
