package com.ieum.member.adapter.input.web.member

import com.ieum.member.adapter.input.web.common.ApiResponse
import com.ieum.member.application.port.input.ChangeNicknameUseCase
import com.ieum.member.application.port.input.GetMemberUseCase
import com.ieum.member.application.port.input.WithdrawMemberUseCase
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.security.SecurityRequirement
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.http.HttpStatus
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@Tag(name = "Member", description = "회원")
@RestController
@RequestMapping("/api/members")
class MemberController(
    private val getMemberUseCase: GetMemberUseCase,
    private val changeNicknameUseCase: ChangeNicknameUseCase,
    private val withdrawMemberUseCase: WithdrawMemberUseCase,
) {
    @Operation(summary = "회원 조회", description = "탈퇴한 회원은 비식별화된 정보로 조회된다.")
    @GetMapping("/{memberId}")
    fun getMember(
        @PathVariable memberId: Long,
    ): ApiResponse<MemberResponse> = ApiResponse.success(MemberResponse.from(getMemberUseCase.getById(memberId)))

    @Operation(summary = "내 닉네임 변경")
    @SecurityRequirement(name = "accessToken")
    @PatchMapping("/me")
    fun changeNickname(
        @Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt,
        @RequestBody request: ChangeNicknameRequest,
    ): ApiResponse<MyMemberResponse> =
        ApiResponse.success(
            MyMemberResponse.from(changeNicknameUseCase.changeNickname(jwt.memberId(), request.nickname)),
        )

    @Operation(summary = "회원 탈퇴", description = "모든 기기의 Refresh Token 도 폐기한다.")
    @SecurityRequirement(name = "accessToken")
    @DeleteMapping("/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun withdraw(
        @Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt,
    ) = withdrawMemberUseCase.withdraw(jwt.memberId())

    private fun Jwt.memberId(): Long = requireNotNull(subject) { "Access Token 에 sub 가 없습니다." }.toLong()
}
