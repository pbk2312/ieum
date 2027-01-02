package com.ieum.planning.application.service

import com.ieum.planning.application.port.input.PlaceUseCase
import com.ieum.planning.application.port.output.MeetupRepository
import com.ieum.planning.application.port.output.PlaceRepository
import com.ieum.planning.domain.place.Place
import com.ieum.planning.domain.place.PlaceVote
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.Instant
import java.time.temporal.ChronoUnit

@Service
class PlaceService(
    private val gatheringAccess: GatheringAccess,
    private val meetupRepository: MeetupRepository,
    private val placeRepository: PlaceRepository,
    private val clock: Clock,
) : PlaceUseCase {
    @Transactional(readOnly = true)
    override fun get(
        gatheringId: Long,
        meetupId: Long,
        memberId: Long,
    ): PlaceVote {
        gatheringAccess.requireParticipant(gatheringId, memberId)
        meetupRepository.getOrThrow(gatheringId, meetupId)
        return placeRepository.find(meetupId)
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    override fun propose(
        gatheringId: Long,
        meetupId: Long,
        memberId: Long,
        place: Place,
    ): PlaceVote {
        gatheringAccess.lockAsParticipant(gatheringId, memberId)
        meetupRepository.getOrThrow(gatheringId, meetupId)
        val candidate = placeRepository.find(meetupId).propose(meetupId, place, memberId, now())
        placeRepository.addCandidate(candidate)
        return placeRepository.find(meetupId)
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    override fun removeCandidate(
        gatheringId: Long,
        meetupId: Long,
        memberId: Long,
        candidateId: Long,
    ): PlaceVote {
        val gathering = gatheringAccess.lockAsParticipant(gatheringId, memberId)
        meetupRepository.getOrThrow(gatheringId, meetupId)
        placeRepository.find(meetupId).requireCanRemove(candidateId, memberId, gathering.isOwner(memberId))
        placeRepository.removeCandidate(candidateId)
        return placeRepository.find(meetupId)
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    override fun vote(
        gatheringId: Long,
        meetupId: Long,
        memberId: Long,
        candidateId: Long,
    ): PlaceVote {
        gatheringAccess.lockAsParticipant(gatheringId, memberId)
        meetupRepository.getOrThrow(gatheringId, meetupId)
        placeRepository.find(meetupId).requireCanVote(candidateId)
        placeRepository.addVote(candidateId, memberId, now())
        return placeRepository.find(meetupId)
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    override fun cancelVote(
        gatheringId: Long,
        meetupId: Long,
        memberId: Long,
        candidateId: Long,
    ): PlaceVote {
        gatheringAccess.lockAsParticipant(gatheringId, memberId)
        meetupRepository.getOrThrow(gatheringId, meetupId)
        placeRepository.find(meetupId).requireCanVote(candidateId)
        placeRepository.removeVote(candidateId, memberId)
        return placeRepository.find(meetupId)
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    override fun confirm(
        gatheringId: Long,
        meetupId: Long,
        memberId: Long,
        candidateId: Long,
    ): PlaceVote {
        gatheringAccess.lockAsOwner(gatheringId, memberId)
        meetupRepository.getOrThrow(gatheringId, meetupId)
        val placeVote = placeRepository.find(meetupId)
        placeVote.requireCanConfirm(candidateId)
        if (placeVote.confirmed != null) return placeVote
        placeRepository.changeConfirmation(candidateId, now())
        return placeRepository.find(meetupId)
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    override fun cancelConfirmation(
        gatheringId: Long,
        meetupId: Long,
        memberId: Long,
    ): PlaceVote {
        gatheringAccess.lockAsOwner(gatheringId, memberId)
        meetupRepository.getOrThrow(gatheringId, meetupId)
        val placeVote = placeRepository.find(meetupId)
        val confirmedId = placeVote.confirmed?.id ?: return placeVote
        placeRepository.changeConfirmation(confirmedId, null)
        return placeRepository.find(meetupId)
    }

    // DB 의 DATETIME(6) 과 정밀도를 맞춘다
    private fun now(): Instant = clock.instant().truncatedTo(ChronoUnit.MICROS)
}
