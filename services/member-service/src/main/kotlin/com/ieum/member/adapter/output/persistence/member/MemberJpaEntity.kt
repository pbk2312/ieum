package com.ieum.member.adapter.output.persistence.member

import com.ieum.member.domain.member.Member
import com.ieum.member.domain.member.MemberStatus
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.Version
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import java.time.Instant

@Entity
@Table(name = "members")
class MemberJpaEntity(
    nickname: String,
    profileImage: String?,
    status: MemberStatus,
    @Column(nullable = false, updatable = false)
    val createdAt: Instant,
    updatedAt: Instant,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null
        protected set

    @Column(nullable = false, length = 20)
    var nickname: String = nickname
        protected set

    @Column(length = 2048)
    var profileImage: String? = profileImage
        protected set

    // 지정하지 않으면 Hibernate 가 MySQL 의 ENUM 컬럼을 기대해 스키마 검사가 실패한다
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    var status: MemberStatus = status
        protected set

    @Column(nullable = false)
    var updatedAt: Instant = updatedAt
        protected set

    /** 탈퇴와 닉네임 변경이 겹칠 때 늦은 쪽이 탈퇴 상태를 덮어쓰지 못하게 한다. */
    @Version
    @Column(nullable = false)
    var version: Long? = null
        protected set

    fun update(member: Member) {
        nickname = member.nickname
        profileImage = member.profileImage
        status = member.status
        updatedAt = member.updatedAt
    }

    fun toDomain(): Member =
        Member.restore(
            id = requireNotNull(id) { "저장하지 않은 회원 Entity 입니다." },
            nickname = nickname,
            profileImage = profileImage,
            status = status,
            createdAt = createdAt,
            updatedAt = updatedAt,
        )

    companion object {
        fun from(member: Member): MemberJpaEntity =
            MemberJpaEntity(
                nickname = member.nickname,
                profileImage = member.profileImage,
                status = member.status,
                createdAt = member.createdAt,
                updatedAt = member.updatedAt,
            )
    }
}
