package com.ieum.planning.domain.schedule

import com.ieum.planning.domain.exception.BusinessException
import com.ieum.planning.domain.exception.ErrorCode
import java.time.LocalDate
import java.time.LocalTime

/** 한국 시간의 날짜와 시작 시간. 시간을 아직 정하지 않았으면 null 이다. */
data class ScheduleSlot(
    val date: LocalDate,
    val startTime: LocalTime?,
) {
    fun requireCanPropose(today: LocalDate) {
        if (date < today || date > today.plusYears(1)) {
            throw BusinessException(ErrorCode.INVALID_INPUT, "날짜는 오늘부터 1년 안이어야 합니다.")
        }
        if (startTime != null && (startTime.second != 0 || startTime.nano != 0)) {
            throw BusinessException(ErrorCode.INVALID_INPUT, "시간은 분 단위로 입력해야 합니다.")
        }
    }
}
