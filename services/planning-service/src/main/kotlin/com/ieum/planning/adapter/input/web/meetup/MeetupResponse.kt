package com.ieum.planning.adapter.input.web.meetup

import com.fasterxml.jackson.annotation.JsonFormat
import com.ieum.planning.application.port.input.MeetupSummary
import com.ieum.planning.domain.schedule.ScheduleSlot
import io.swagger.v3.oas.annotations.media.Schema
import java.time.LocalDate
import java.time.LocalTime

data class MeetupResponse(
    val id: Long,
    val name: String,
    val creatorId: Long,
    val confirmed: ConfirmedSlotResponse?,
    val candidateCount: Int,
    val confirmedPlaceName: String?,
) {
    companion object {
        fun from(summary: MeetupSummary): MeetupResponse =
            MeetupResponse(
                id = requireNotNull(summary.meetup.id) { "저장하지 않은 약속은 응답할 수 없습니다." },
                name = summary.meetup.name,
                creatorId = summary.meetup.creatorId,
                confirmed = summary.confirmedSlot?.let(ConfirmedSlotResponse::from),
                candidateCount = summary.candidateCount,
                confirmedPlaceName = summary.confirmedPlaceName,
            )
    }
}

data class ConfirmedSlotResponse(
    val date: LocalDate,
    @get:JsonFormat(pattern = "HH:mm")
    @get:Schema(type = "string", example = "19:00")
    val startTime: LocalTime?,
) {
    companion object {
        fun from(slot: ScheduleSlot): ConfirmedSlotResponse = ConfirmedSlotResponse(slot.date, slot.startTime)
    }
}
