package com.ieum.planning.adapter.input.web.gathering

import com.ieum.planning.adapter.input.web.auth.memberId
import com.ieum.planning.adapter.input.web.common.ApiResponse
import com.ieum.planning.application.port.input.CreateGatheringUseCase
import com.ieum.planning.application.port.input.GetGatheringUseCase
import com.ieum.planning.application.port.input.JoinGatheringUseCase
import com.ieum.planning.application.port.input.ManageGatheringUseCase
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.security.SecurityRequirement
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import java.net.URI

@Tag(name = "Gathering", description = "모임")
@SecurityRequirement(name = "accessToken")
@RestController
@RequestMapping("/api/gatherings")
class GatheringController(
    private val createGatheringUseCase: CreateGatheringUseCase,
    private val getGatheringUseCase: GetGatheringUseCase,
    private val manageGatheringUseCase: ManageGatheringUseCase,
    private val joinGatheringUseCase: JoinGatheringUseCase,
) {
    @Operation(summary = "모임 생성", description = "만든 회원이 모임장이 된다.")
    @PostMapping
    fun create(
        @Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt,
        @RequestBody request: CreateGatheringRequest,
    ): ResponseEntity<ApiResponse<GatheringDetailResponse>> {
        val detail = createGatheringUseCase.create(jwt.memberId(), request.name, request.description)
        val response = GatheringDetailResponse.from(detail)
        return ResponseEntity
            .created(URI.create("/api/gatherings/${response.id}"))
            .body(ApiResponse.success(response))
    }

    @Operation(summary = "내 모임 목록", description = "참여한 모임을 최신순으로 반환한다.")
    @GetMapping
    fun getMine(
        @Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt,
    ): ApiResponse<List<GatheringSummaryResponse>> =
        ApiResponse.success(getGatheringUseCase.getMine(jwt.memberId()).map(GatheringSummaryResponse::from))

    @Operation(summary = "모임 상세", description = "참여자만 볼 수 있다. 참여하지 않은 모임은 404 다.")
    @GetMapping("/{gatheringId}")
    fun getDetail(
        @Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt,
        @PathVariable gatheringId: Long,
    ): ApiResponse<GatheringDetailResponse> =
        ApiResponse.success(GatheringDetailResponse.from(getGatheringUseCase.getDetail(gatheringId, jwt.memberId())))

    @Operation(summary = "모임 수정", description = "모임장만 할 수 있다. 빠진 값은 그대로 두고, 설명은 빈 문자열로 지운다.")
    @PatchMapping("/{gatheringId}")
    fun change(
        @Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt,
        @PathVariable gatheringId: Long,
        @RequestBody request: ChangeGatheringRequest,
    ): ApiResponse<GatheringDetailResponse> {
        val detail =
            manageGatheringUseCase.changeDetails(gatheringId, jwt.memberId(), request.name, request.description)
        return ApiResponse.success(GatheringDetailResponse.from(detail))
    }

    @Operation(summary = "모임 삭제", description = "모임장만 할 수 있다. 되돌릴 수 없다.")
    @DeleteMapping("/{gatheringId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun delete(
        @Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt,
        @PathVariable gatheringId: Long,
    ) = manageGatheringUseCase.delete(gatheringId, jwt.memberId())

    @Operation(summary = "초대 코드 재발급", description = "모임장만 할 수 있다. 이전 코드는 바로 쓸 수 없다.")
    @PostMapping("/{gatheringId}/invite-code")
    fun reissueInviteCode(
        @Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt,
        @PathVariable gatheringId: Long,
    ): ApiResponse<InviteCodeResponse> =
        ApiResponse.success(
            InviteCodeResponse.from(manageGatheringUseCase.reissueInviteCode(gatheringId, jwt.memberId())),
        )

    @Operation(summary = "모임 나가기", description = "모임장은 나갈 수 없다.")
    @DeleteMapping("/{gatheringId}/participants/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun leave(
        @Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt,
        @PathVariable gatheringId: Long,
    ) = joinGatheringUseCase.leave(gatheringId, jwt.memberId())

    @Operation(summary = "참여자 내보내기", description = "모임장만 할 수 있다. 초대 코드도 재발급된다.")
    @DeleteMapping("/{gatheringId}/participants/{memberId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun removeParticipant(
        @Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt,
        @PathVariable gatheringId: Long,
        @PathVariable memberId: Long,
    ) = manageGatheringUseCase.removeParticipant(gatheringId, jwt.memberId(), memberId)
}
