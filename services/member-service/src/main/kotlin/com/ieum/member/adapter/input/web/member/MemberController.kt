package com.ieum.member.adapter.input.web.member

import com.ieum.member.adapter.input.web.common.ApiResponse
import com.ieum.member.application.port.input.GetMemberUseCase
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@Tag(name = "Member", description = "회원")
@RestController
@RequestMapping("/api/members")
class MemberController(
    private val getMemberUseCase: GetMemberUseCase,
) {
    @Operation(summary = "회원 조회", description = "탈퇴한 회원은 비식별화된 정보로 조회된다.")
    @GetMapping("/{memberId}")
    fun getMember(
        @PathVariable memberId: Long,
    ): ApiResponse<MemberResponse> = ApiResponse.success(MemberResponse.from(getMemberUseCase.getById(memberId)))
}
