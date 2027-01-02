package com.ieum.planning.adapter.input.web.place

import com.ieum.planning.domain.place.PlaceCandidate
import com.ieum.planning.domain.place.PlaceVote

data class PlaceVoteResponse(
    val confirmedCandidateId: Long?,
    val candidates: List<PlaceCandidateResponse>,
) {
    companion object {
        fun from(placeVote: PlaceVote): PlaceVoteResponse =
            PlaceVoteResponse(
                confirmedCandidateId = placeVote.confirmed?.id,
                candidates = placeVote.candidates.map(PlaceCandidateResponse::from),
            )
    }
}

data class PlaceCandidateResponse(
    val id: Long,
    val name: String,
    val mapUrl: String?,
    val memo: String?,
    val proposerId: Long,
    val voterIds: List<Long>,
) {
    companion object {
        fun from(candidate: PlaceCandidate): PlaceCandidateResponse =
            PlaceCandidateResponse(
                id = requireNotNull(candidate.id) { "저장하지 않은 후보는 응답할 수 없습니다." },
                name = candidate.place.name,
                mapUrl = candidate.place.mapLink?.value,
                memo = candidate.place.memo,
                proposerId = candidate.proposerId,
                voterIds = candidate.voterIds,
            )
    }
}
