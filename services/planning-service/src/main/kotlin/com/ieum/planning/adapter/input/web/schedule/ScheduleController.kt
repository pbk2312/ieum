package com.ieum.planning.adapter.input.web.schedule

import com.ieum.planning.adapter.input.web.auth.memberId
import com.ieum.planning.adapter.input.web.common.ApiResponse
import com.ieum.planning.application.port.input.ScheduleUseCase
import com.ieum.planning.domain.schedule.Schedule
import com.ieum.planning.domain.schedule.ScheduleSlot
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.security.SecurityRequirement
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.http.HttpStatus
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@Tag(name = "Schedule", description = "약속의 일정 투표. 바꾸는 요청은 바뀐 일정 전체를 반환한다.")
@SecurityRequirement(name = "accessToken")
@RestController
@RequestMapping("/api/gatherings/{gatheringId}/meetups/{meetupId}/schedule")
class ScheduleController(
    private val scheduleUseCase: ScheduleUseCase,
) {
    @Operation(summary = "일정 조회", description = "후보를 날짜순으로 반환한다.")
    @GetMapping
    fun get(
        @Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt,
        @PathVariable gatheringId: Long,
        @PathVariable meetupId: Long,
    ): ApiResponse<ScheduleResponse> = respond(scheduleUseCase.get(gatheringId, meetupId, jwt.memberId()))

    @Operation(summary = "후보 추가", description = "날짜와 시간은 한국 시간이다. 시간은 비워도 된다.")
    @PostMapping("/candidates")
    @ResponseStatus(HttpStatus.CREATED)
    fun propose(
        @Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt,
        @PathVariable gatheringId: Long,
        @PathVariable meetupId: Long,
        @RequestBody request: ProposeScheduleRequest,
    ): ApiResponse<ScheduleResponse> =
        respond(
            scheduleUseCase.propose(
                gatheringId,
                meetupId,
                jwt.memberId(),
                ScheduleSlot(request.date, request.startTime),
            ),
        )

    @Operation(summary = "후보 삭제", description = "올린 사람과 모임장만 할 수 있다. 후보의 표도 지워진다.")
    @DeleteMapping("/candidates/{candidateId}")
    fun removeCandidate(
        @Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt,
        @PathVariable gatheringId: Long,
        @PathVariable meetupId: Long,
        @PathVariable candidateId: Long,
    ): ApiResponse<ScheduleResponse> =
        respond(scheduleUseCase.removeCandidate(gatheringId, meetupId, jwt.memberId(), candidateId))

    @Operation(summary = "투표", description = "되는 후보마다 투표한다. 이미 투표했으면 그대로 둔다.")
    @PutMapping("/candidates/{candidateId}/votes/me")
    fun vote(
        @Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt,
        @PathVariable gatheringId: Long,
        @PathVariable meetupId: Long,
        @PathVariable candidateId: Long,
    ): ApiResponse<ScheduleResponse> = respond(scheduleUseCase.vote(gatheringId, meetupId, jwt.memberId(), candidateId))

    @Operation(summary = "투표 취소")
    @DeleteMapping("/candidates/{candidateId}/votes/me")
    fun cancelVote(
        @Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt,
        @PathVariable gatheringId: Long,
        @PathVariable meetupId: Long,
        @PathVariable candidateId: Long,
    ): ApiResponse<ScheduleResponse> =
        respond(scheduleUseCase.cancelVote(gatheringId, meetupId, jwt.memberId(), candidateId))

    @Operation(summary = "일정 확정", description = "모임장만 할 수 있다. 지난 날짜는 확정할 수 없다. 취소할 때까지 후보와 투표를 바꿀 수 없다.")
    @PutMapping("/confirmation")
    fun confirm(
        @Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt,
        @PathVariable gatheringId: Long,
        @PathVariable meetupId: Long,
        @RequestBody request: ConfirmScheduleRequest,
    ): ApiResponse<ScheduleResponse> =
        respond(scheduleUseCase.confirm(gatheringId, meetupId, jwt.memberId(), request.candidateId))

    @Operation(summary = "확정 취소", description = "모임장만 할 수 있다. 투표가 다시 열린다.")
    @DeleteMapping("/confirmation")
    fun cancelConfirmation(
        @Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt,
        @PathVariable gatheringId: Long,
        @PathVariable meetupId: Long,
    ): ApiResponse<ScheduleResponse> =
        respond(scheduleUseCase.cancelConfirmation(gatheringId, meetupId, jwt.memberId()))

    private fun respond(schedule: Schedule): ApiResponse<ScheduleResponse> =
        ApiResponse.success(ScheduleResponse.from(schedule))
}
