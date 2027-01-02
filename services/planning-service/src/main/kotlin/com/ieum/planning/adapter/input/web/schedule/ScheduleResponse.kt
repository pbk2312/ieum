package com.ieum.planning.adapter.input.web.schedule

import com.fasterxml.jackson.annotation.JsonFormat
import com.ieum.planning.domain.schedule.Schedule
import com.ieum.planning.domain.schedule.ScheduleCandidate
import io.swagger.v3.oas.annotations.media.Schema
import java.time.LocalDate
import java.time.LocalTime

data class ScheduleResponse(
    val confirmedCandidateId: Long?,
    val candidates: List<ScheduleCandidateResponse>,
) {
    companion object {
        fun from(schedule: Schedule): ScheduleResponse =
            ScheduleResponse(
                confirmedCandidateId = schedule.confirmed?.id,
                candidates = schedule.candidates.map(ScheduleCandidateResponse::from),
            )
    }
}

data class ScheduleCandidateResponse(
    val id: Long,
    val date: LocalDate,
    @get:JsonFormat(pattern = "HH:mm")
    @get:Schema(type = "string", example = "19:00")
    val startTime: LocalTime?,
    val proposerId: Long,
    val voterIds: List<Long>,
) {
    companion object {
        fun from(candidate: ScheduleCandidate): ScheduleCandidateResponse =
            ScheduleCandidateResponse(
                id = requireNotNull(candidate.id) { "저장하지 않은 후보는 응답할 수 없습니다." },
                date = candidate.slot.date,
                startTime = candidate.slot.startTime,
                proposerId = candidate.proposerId,
                voterIds = candidate.voterIds,
            )
    }
}
