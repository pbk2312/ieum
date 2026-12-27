package com.ieum.member.adapter.input.web.member

import com.ieum.member.adapter.input.web.common.ApiResponse
import com.ieum.member.application.port.input.RegisterMemberUseCase
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.context.annotation.Profile
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.net.URI

/** 요청자가 보낸 OAuth 식별자를 검증 없이 믿으므로 개발 환경에서만 등록한다. */
@Tag(name = "Member (임시)", description = "local, test 프로필에서만 제공한다.")
@Profile("local", "test")
@RestController
@RequestMapping("/api/members")
class TemporaryMemberController(
    private val registerMemberUseCase: RegisterMemberUseCase,
) {
    @Operation(summary = "회원 생성", description = "OAuth 계정의 소유 여부를 확인하지 않는다.")
    @PostMapping
    fun register(
        @RequestBody request: RegisterMemberRequest,
    ): ResponseEntity<ApiResponse<MyMemberResponse>> {
        val response = MyMemberResponse.from(registerMemberUseCase.register(request.toCommand()))
        return ResponseEntity
            .created(URI.create("/api/members/${response.id}"))
            .body(ApiResponse.success(response))
    }
}
