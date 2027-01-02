package com.ieum.planning.adapter.input.web.place

data class ProposePlaceRequest(
    val name: String,
    val mapUrl: String?,
    val memo: String?,
)

data class ConfirmPlaceRequest(
    val candidateId: Long,
)
