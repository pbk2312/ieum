package com.ieum.member.adapter.output.persistence.member

import com.ieum.member.application.port.output.MemberRepository
import com.ieum.member.domain.exception.BusinessException
import com.ieum.member.domain.exception.ErrorCode
import com.ieum.member.domain.member.Member
import org.springframework.dao.OptimisticLockingFailureException
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Repository

@Repository
class MemberPersistenceAdapter(
    private val jpaRepository: MemberJpaRepository,
) : MemberRepository {
    override fun save(member: Member): Member {
        val entity = member.id?.let { updatedEntity(it, member) } ?: MemberJpaEntity.from(member)
        return try {
            // 커밋까지 미루면 버전 충돌이 이 메서드 밖에서 발생해 변환할 수 없다
            jpaRepository.saveAndFlush(entity).toDomain()
        } catch (_: OptimisticLockingFailureException) {
            throw BusinessException(ErrorCode.CONFLICT, "다른 요청이 회원 정보를 먼저 변경했습니다. 다시 시도해 주세요.")
        }
    }

    override fun findById(id: Long): Member? = jpaRepository.findByIdOrNull(id)?.toDomain()

    // 같은 트랜잭션이면 처음 조회한 Entity 가 반환되므로 그 시점의 버전으로 충돌을 검사한다
    private fun updatedEntity(
        id: Long,
        member: Member,
    ): MemberJpaEntity {
        val entity = checkNotNull(jpaRepository.findByIdOrNull(id)) { "저장된 적 없는 회원 ID 입니다: $id" }
        entity.update(member)
        return entity
    }
}
