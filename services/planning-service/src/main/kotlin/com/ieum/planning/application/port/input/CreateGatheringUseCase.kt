package com.ieum.planning.application.port.input

interface CreateGatheringUseCase {
    fun create(
        memberId: Long,
        name: String,
        description: String?,
    ): GatheringDetail
}
