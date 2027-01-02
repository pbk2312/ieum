package com.ieum.planning.application.service

import com.ieum.planning.application.port.output.MeetupRepository
import com.ieum.planning.domain.exception.BusinessException
import com.ieum.planning.domain.exception.ErrorCode
import com.ieum.planning.domain.meetup.Meetup

internal fun MeetupRepository.getOrThrow(
    gatheringId: Long,
    meetupId: Long,
): Meetup = find(gatheringId, meetupId) ?: throw BusinessException(ErrorCode.NOT_FOUND, "약속을 찾을 수 없습니다.")
