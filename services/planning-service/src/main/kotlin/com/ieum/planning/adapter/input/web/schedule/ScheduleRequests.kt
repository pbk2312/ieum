package com.ieum.planning.adapter.input.web.schedule

import java.time.LocalDate
import java.time.LocalTime

data class ProposeScheduleRequest(
    val date: LocalDate,
    val startTime: LocalTime?,
)

data class ConfirmScheduleRequest(
    val candidateId: Long,
)
