package com.ieum.planning.adapter.input.web.gathering

import com.ieum.planning.adapter.input.web.auth.memberId
import com.ieum.planning.adapter.input.web.common.ApiResponse
import com.ieum.planning.application.port.input.JoinGatheringUseCase
import com.ieum.planning.domain.gathering.InviteCode
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.security.SecurityRequirement
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@Tag(name = "Gathering Invite", description = "모임 초대")
@SecurityRequirement(name = "accessToken")
@RestController
@RequestMapping("/api/gathering-invites/{code}")
class GatheringInviteController(
    private val joinGatheringUseCase: JoinGatheringUseCase,
) {
    @Operation(summary = "초대 미리보기")
    @GetMapping
    fun preview(
        @Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt,
        @PathVariable code: String,
    ): ApiResponse<GatheringInviteResponse> =
        ApiResponse.success(
            GatheringInviteResponse.from(joinGatheringUseCase.preview(InviteCode(code), jwt.memberId())),
        )

    @Operation(summary = "모임 참여", description = "이미 참여했으면 현재 상태를 반환한다.")
    @PostMapping("/join")
    fun join(
        @Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt,
        @PathVariable code: String,
    ): ApiResponse<GatheringDetailResponse> =
        ApiResponse.success(GatheringDetailResponse.from(joinGatheringUseCase.join(InviteCode(code), jwt.memberId())))
}
