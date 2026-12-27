package com.ieum.member.adapter.output.token

import com.ieum.member.application.port.output.AccessToken
import com.ieum.member.application.port.output.TokenProvider
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm
import org.springframework.security.oauth2.jwt.JwsHeader
import org.springframework.security.oauth2.jwt.JwtClaimsSet
import org.springframework.security.oauth2.jwt.JwtEncoder
import org.springframework.security.oauth2.jwt.JwtEncoderParameters
import org.springframework.stereotype.Component
import java.time.Clock
import java.time.Duration
import java.util.UUID

@Component
class JwtTokenProvider(
    private val encoder: JwtEncoder,
    private val properties: JwtProperties,
    private val clock: Clock,
) : TokenProvider {
    override fun issueAccessToken(memberId: Long): AccessToken {
        val now = clock.instant()
        val claims =
            JwtClaimsSet
                .builder()
                .issuer(properties.issuer)
                .subject(memberId.toString())
                .issuedAt(now)
                .expiresAt(now.plus(VALIDITY))
                .id(UUID.randomUUID().toString())
                .build()
        val header = JwsHeader.with(SignatureAlgorithm.RS256).build()
        return AccessToken(encoder.encode(JwtEncoderParameters.from(header, claims)).tokenValue, VALIDITY)
    }

    private companion object {
        // 발급한 Access Token 은 취소할 수 없어 수명을 짧게 둔다 (ADR 0007)
        val VALIDITY: Duration = Duration.ofMinutes(15)
    }
}
