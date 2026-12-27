package com.ieum.planning

import com.ieum.planning.support.IntegrationTest
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.core.env.Environment
import javax.sql.DataSource

@IntegrationTest
class ApplicationConfigTest(
    @Autowired private val environment: Environment,
    @Autowired private val dataSource: DataSource,
) {
    @Test
    fun `서비스 이름과 포트가 고정돼 있다`() {
        assertThat(environment.getProperty("spring.application.name")).isEqualTo("planning-service")
        assertThat(environment.getProperty("server.port")).isEqualTo("8082")
    }

    @Test
    fun `JPA 는 스키마를 변경하지 않고 뷰까지 세션을 열어 두지 않는다`() {
        assertThat(environment.getProperty("spring.jpa.hibernate.ddl-auto")).isEqualTo("validate")
        assertThat(environment.getProperty("spring.jpa.open-in-view")).isEqualTo("false")
    }

    @Test
    fun `테스트는 MySQL 8_4 를 사용한다`() {
        dataSource.connection.use { connection ->
            assertThat(connection.metaData.databaseProductName).isEqualTo("MySQL")
            assertThat(connection.metaData.databaseProductVersion).startsWith("8.4")
        }
    }
}
