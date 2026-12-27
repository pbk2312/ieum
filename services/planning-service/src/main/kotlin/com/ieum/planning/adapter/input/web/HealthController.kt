package com.ieum.planning.adapter.input.web

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.beans.factory.annotation.Value
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

/** 프로세스 응답 여부만 확인한다. DB 연결 상태는 `/actuator/health` 가 확인한다. */
@Tag(name = "Health", description = "서비스 상태 확인")
@RestController
@RequestMapping("/api/v1/health")
class HealthController(
    @Value("\${spring.application.name}") private val serviceName: String,
) {
    @Operation(summary = "서비스 상태 조회")
    @GetMapping
    fun health(): HealthResponse = HealthResponse(status = "OK", service = serviceName)
}
