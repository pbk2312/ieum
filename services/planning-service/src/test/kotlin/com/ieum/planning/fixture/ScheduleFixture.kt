package com.ieum.planning.fixture

import com.ieum.planning.domain.schedule.ScheduleCandidate
import com.ieum.planning.domain.schedule.ScheduleSlot
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

object ScheduleFixture {
    const val PROPOSER_ID = 2L
    val DATE: LocalDate = LocalDate.parse("2027-01-16")
    val CREATED_AT: Instant = Instant.parse("2027-01-02T00:00:00Z")

    fun slot(
        date: LocalDate = DATE,
        startTime: String? = "19:00",
    ): ScheduleSlot = ScheduleSlot(date, startTime?.let(LocalTime::parse))

    /** 이미 저장된 후보처럼 만든다. 생성 규칙은 검사하지 않는다. */
    fun candidate(
        id: Long? = 1,
        gatheringId: Long = 1,
        slot: ScheduleSlot = slot(),
        proposerId: Long = PROPOSER_ID,
        confirmedAt: Instant? = null,
    ): ScheduleCandidate =
        ScheduleCandidate(
            id = id,
            gatheringId = gatheringId,
            slot = slot,
            proposerId = proposerId,
            createdAt = CREATED_AT,
            confirmedAt = confirmedAt,
        )
}
