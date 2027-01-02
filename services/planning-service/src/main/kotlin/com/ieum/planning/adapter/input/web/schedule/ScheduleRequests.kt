package com.ieum.planning.adapter.input.web.schedule

import com.fasterxml.jackson.annotation.JsonFormat
import com.fasterxml.jackson.annotation.OptBoolean
import java.time.LocalDate
import java.time.LocalTime

data class ProposeScheduleRequest(
    // 기본 형식은 날짜와 시각이 함께 온 값도 받아 필요 없는 쪽을 버린다
    @field:JsonFormat(pattern = "uuuu-MM-dd", lenient = OptBoolean.FALSE)
    val date: LocalDate,
    @field:JsonFormat(pattern = "HH:mm", lenient = OptBoolean.FALSE)
    val startTime: LocalTime?,
)

data class ConfirmScheduleRequest(
    val candidateId: Long,
)
