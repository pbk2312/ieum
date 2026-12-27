package com.ieum.planning

import com.ieum.planning.support.IntegrationTest
import org.assertj.core.api.Assertions.assertThat
import org.flywaydb.core.Flyway
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.core.env.Environment
import javax.sql.DataSource

@IntegrationTest
class FlywayMigrationTest(
    @Autowired private val flyway: Flyway,
    @Autowired private val dataSource: DataSource,
    @Autowired private val environment: Environment,
) {
    @Test
    fun `기동하면 마이그레이션 이력 테이블이 생긴다`() {
        dataSource.connection.use { connection ->
            connection.metaData.getTables(connection.catalog, null, "flyway_schema_history", null).use { tables ->
                assertThat(tables.next()).isTrue()
            }
        }
    }

    @Test
    fun `적용되지 않았거나 실패한 마이그레이션이 없다`() {
        val migrations = flyway.info()

        assertThat(migrations.pending()).isEmpty()
        assertThat(migrations.all().filter { it.state.isFailed }).isEmpty()
    }

    @Test
    fun `잘못된 마이그레이션 구성은 기동을 막고 clean 은 금지한다`() {
        assertThat(flyway.configuration.isValidateMigrationNaming).isTrue()
        assertThat(flyway.configuration.isCleanDisabled).isTrue()
        assertThat(environment.getProperty("spring.flyway.fail-on-missing-locations")).isEqualTo("true")
    }
}
