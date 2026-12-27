package com.ieum.planning

import com.ieum.planning.support.IntegrationTest
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get

@IntegrationTest
class PlanningServiceApplicationTests(
    @Autowired private val mockMvc: MockMvc,
) {
    @Test
    fun `MySQL 에 연결된 상태로 애플리케이션이 실행된다`() {
        mockMvc.get("/actuator/health").andExpect {
            status { isOk() }
            jsonPath("$.status") { value("UP") }
        }
    }

    @Test
    fun `OpenAPI 문서에 Health API 가 포함된다`() {
        mockMvc.get("/v3/api-docs").andExpect {
            status { isOk() }
            jsonPath("$.info.title") { value("IEUM Planning Service API") }
            jsonPath("$.paths['/api/v1/health'].get") { exists() }
        }
    }

    @Test
    fun `Swagger UI 에 접근할 수 있다`() {
        mockMvc.get("/swagger-ui/index.html").andExpect {
            status { isOk() }
        }
    }
}
