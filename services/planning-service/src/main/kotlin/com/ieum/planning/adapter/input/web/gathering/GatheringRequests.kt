package com.ieum.planning.adapter.input.web.gathering

data class CreateGatheringRequest(
    val name: String,
    val description: String?,
)

data class ChangeGatheringRequest(
    val name: String?,
    val description: String?,
)
