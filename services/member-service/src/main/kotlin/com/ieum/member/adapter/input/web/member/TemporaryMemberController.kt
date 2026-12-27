package com.ieum.member.adapter.input.web.member

import com.ieum.member.adapter.input.web.common.ApiResponse
import com.ieum.member.application.port.input.ChangeNicknameUseCase
import com.ieum.member.application.port.input.RegisterMemberUseCase
import com.ieum.member.application.port.input.WithdrawMemberUseCase
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.context.annotation.Profile
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import java.net.URI

/** 요청자가 보낸 회원 ID 와 OAuth 식별자를 검증 없이 믿는다. 인증이 아니므로 개발 환경에서만 등록한다. */
@Tag(name = "Member (임시)", description = "인증이 아니다. local, test 프로필에서만 제공한다.")
@Profile("local", "test")
@RestController
@RequestMapping("/api/members")
class TemporaryMemberController(
    private val registerMemberUseCase: RegisterMemberUseCase,
    private val changeNicknameUseCase: ChangeNicknameUseCase,
    private val withdrawMemberUseCase: WithdrawMemberUseCase,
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

    @Operation(summary = "내 닉네임 변경", description = "헤더의 회원 ID 는 임시 식별 값이며 인증이 아니다.")
    @PatchMapping("/me")
    fun changeNickname(
        @RequestHeader(TEMPORARY_MEMBER_ID_HEADER) memberId: Long,
        @RequestBody request: ChangeNicknameRequest,
    ): ApiResponse<MyMemberResponse> =
        ApiResponse.success(MyMemberResponse.from(changeNicknameUseCase.changeNickname(memberId, request.nickname)))

    @Operation(summary = "회원 탈퇴", description = "헤더의 회원 ID 는 임시 식별 값이며 인증이 아니다.")
    @DeleteMapping("/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun withdraw(
        @RequestHeader(TEMPORARY_MEMBER_ID_HEADER) memberId: Long,
    ) = withdrawMemberUseCase.withdraw(memberId)

    private companion object {
        const val TEMPORARY_MEMBER_ID_HEADER = "X-Temporary-Member-Id"
    }
}
