package com.ieum.planning.adapter.input.web.meetup

import com.ieum.planning.adapter.input.web.auth.memberId
import com.ieum.planning.adapter.input.web.common.ApiResponse
import com.ieum.planning.application.port.input.MeetupUseCase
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
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@Tag(name = "Meetup", description = "모임의 약속")
@SecurityRequirement(name = "accessToken")
@RestController
@RequestMapping("/api/gatherings/{gatheringId}/meetups")
class MeetupController(
    private val meetupUseCase: MeetupUseCase,
) {
    @Operation(summary = "약속 목록", description = "최신순으로 반환한다. 확정하지 않은 일정과 장소는 null 이다. candidateCount 는 일정 후보의 수다.")
    @GetMapping
    fun getAll(
        @Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt,
        @PathVariable gatheringId: Long,
    ): ApiResponse<List<MeetupResponse>> =
        ApiResponse.success(meetupUseCase.getAll(gatheringId, jwt.memberId()).map(MeetupResponse::from))

    @Operation(summary = "약속 만들기", description = "참여자 누구나 할 수 있다.")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun create(
        @Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt,
        @PathVariable gatheringId: Long,
        @RequestBody request: CreateMeetupRequest,
    ): ApiResponse<MeetupResponse> =
        ApiResponse.success(MeetupResponse.from(meetupUseCase.create(gatheringId, jwt.memberId(), request.name)))

    @Operation(summary = "약속 이름 변경", description = "만든 사람과 모임장만 할 수 있다.")
    @PatchMapping("/{meetupId}")
    fun rename(
        @Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt,
        @PathVariable gatheringId: Long,
        @PathVariable meetupId: Long,
        @RequestBody request: RenameMeetupRequest,
    ): ApiResponse<MeetupResponse> {
        val summary = meetupUseCase.rename(gatheringId, meetupId, jwt.memberId(), request.name)
        return ApiResponse.success(MeetupResponse.from(summary))
    }

    @Operation(
        summary = "약속 삭제",
        description = "만든 사람과 모임장만 할 수 있다. 후보와 표도 지워진다. 일정이나 장소가 확정됐으면 409 다.",
    )
    @DeleteMapping("/{meetupId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun delete(
        @Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt,
        @PathVariable gatheringId: Long,
        @PathVariable meetupId: Long,
    ) = meetupUseCase.delete(gatheringId, meetupId, jwt.memberId())
}
