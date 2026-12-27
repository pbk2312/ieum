package com.ieum.planning.config

import io.swagger.v3.oas.models.OpenAPI
import io.swagger.v3.oas.models.info.Info
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class OpenApiConfig {
    @Bean
    fun openApi(): OpenAPI =
        OpenAPI().info(
            Info()
                .title("IEUM Planning Service API")
                .description("모임, 장소, 코스, 일정, 투표")
                .version("v1"),
        )
}
