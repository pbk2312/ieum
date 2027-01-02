package com.ieum.planning.adapter.input.web.schedule

import com.fasterxml.jackson.annotation.JsonFormat
import com.fasterxml.jackson.annotation.OptBoolean
import java.time.LocalDate
import java.time.LocalTime

data class ProposeScheduleRequest(
    // 기본 형식은 UTC 시각도 받아 날짜만 남기므로 한국 날짜와 하루 어긋날 수 있다
    @field:JsonFormat(pattern = "uuuu-MM-dd", lenient = OptBoolean.FALSE)
    val date: LocalDate,
    val startTime: LocalTime?,
)

data class ConfirmScheduleRequest(
    val candidateId: Long,
)
