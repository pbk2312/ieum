package com.ieum.planning.adapter.output.persistence.meetup

import com.ieum.planning.application.port.output.MeetupRepository
import com.ieum.planning.domain.meetup.Meetup
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Repository

@Repository
class MeetupPersistenceAdapter(
    private val jpaRepository: MeetupJpaRepository,
) : MeetupRepository {
    override fun save(meetup: Meetup): Meetup {
        val entity = meetup.id?.let { updatedEntity(it, meetup) } ?: MeetupJpaEntity.from(meetup)
        return jpaRepository.saveAndFlush(entity).toDomain()
    }

    override fun find(
        gatheringId: Long,
        meetupId: Long,
    ): Meetup? = jpaRepository.findByIdAndGatheringId(meetupId, gatheringId)?.toDomain()

    override fun findAll(gatheringId: Long): List<Meetup> =
        jpaRepository.findAllByGatheringIdOrderByIdDesc(gatheringId).map { it.toDomain() }

    override fun count(gatheringId: Long): Int = jpaRepository.countByGatheringId(gatheringId)

    override fun delete(meetupId: Long) = jpaRepository.deleteMeetup(meetupId)

    override fun removeAll(gatheringId: Long) = jpaRepository.deleteMeetups(gatheringId)

    private fun updatedEntity(
        id: Long,
        meetup: Meetup,
    ): MeetupJpaEntity {
        val entity = checkNotNull(jpaRepository.findByIdOrNull(id)) { "저장된 적 없는 약속 ID 입니다: $id" }
        entity.update(meetup)
        return entity
    }
}
