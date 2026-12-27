package com.ieum.member.config

import com.ieum.member.adapter.input.web.auth.AuthWebProperties
import com.ieum.member.adapter.output.external.naver.NaverOAuthProperties
import com.ieum.member.adapter.output.token.JwtProperties
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType
import io.swagger.v3.oas.annotations.security.SecurityScheme
import jakarta.servlet.DispatcherType
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.core.annotation.Order
import org.springframework.http.HttpMethod
import org.springframework.security.config.annotation.web.HttpSecurityDsl
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.annotation.web.invoke
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.security.oauth2.jwt.JwtEncoder
import org.springframework.security.oauth2.jwt.JwtValidators
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder
import org.springframework.security.web.AuthenticationEntryPoint
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.util.matcher.DispatcherTypeRequestMatcher
import org.springframework.web.cors.CorsConfiguration
import org.springframework.web.cors.CorsConfigurationSource
import org.springframework.web.cors.UrlBasedCorsConfigurationSource
import org.springframework.web.servlet.HandlerExceptionResolver

@Configuration
@EnableConfigurationProperties(JwtProperties::class, AuthWebProperties::class, NaverOAuthProperties::class)
@SecurityScheme(name = "accessToken", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
class SecurityConfig {
    /** 만료된 Access Token 이 헤더에 남아 있어도 재발급과 로그아웃은 할 수 있어야 하므로 JWT 를 읽지 않는다. */
    @Bean
    @Order(1)
    fun authFilterChain(http: HttpSecurity): SecurityFilterChain {
        http {
            securityMatcher("/api/auth/**")
            stateless()
            authorizeHttpRequests { authorize(anyRequest, permitAll) }
        }
        return http.build()
    }

    @Bean
    @Order(2)
    fun apiFilterChain(
        http: HttpSecurity,
        entryPoint: AuthenticationEntryPoint,
    ): SecurityFilterChain {
        http {
            stateless()
            authorizeHttpRequests {
                authorize(DispatcherTypeRequestMatcher(DispatcherType.ERROR), permitAll)
                authorize(HttpMethod.GET, "/api/v1/health", permitAll)
                authorize(HttpMethod.GET, "/actuator/**", permitAll)
                authorize(HttpMethod.GET, "/v3/api-docs/**", permitAll)
                authorize(HttpMethod.GET, "/swagger-ui.html", permitAll)
                authorize(HttpMethod.GET, "/swagger-ui/**", permitAll)
                // 서비스 간 인증 방식을 정하기 전까지 회원 조회는 공개한다 (ADR 0007)
                authorize(HttpMethod.GET, "/api/members/{memberId}", permitAll)
                // 컨트롤러가 local, test 프로필에서만 등록된다
                authorize(HttpMethod.POST, "/api/members", permitAll)
                authorize(anyRequest, authenticated)
            }
            exceptionHandling { authenticationEntryPoint = entryPoint }
            oauth2ResourceServer {
                authenticationEntryPoint = entryPoint
                jwt { }
            }
        }
        return http.build()
    }

    /** 필터의 인증 실패도 컨트롤러와 같은 예외 처리기로 보내 응답 형식을 맞춘다. */
    @Bean
    fun authenticationEntryPoint(
        @Qualifier("handlerExceptionResolver") resolver: HandlerExceptionResolver,
    ): AuthenticationEntryPoint =
        AuthenticationEntryPoint { request, response, exception ->
            resolver.resolveException(request, response, null, exception)
        }

    /** 허용하지 않은 Origin 의 요청은 실행 전에 거부되므로 쿠키를 쓰는 API 의 CSRF 방어를 겸한다. */
    @Bean
    fun corsConfigurationSource(properties: AuthWebProperties): CorsConfigurationSource {
        val configuration =
            CorsConfiguration().apply {
                allowedOrigins = listOf(properties.frontendOrigin)
                allowedMethods = listOf("GET", "POST", "PATCH", "DELETE")
                allowedHeaders = listOf("Authorization", "Content-Type")
                allowCredentials = true
            }
        return UrlBasedCorsConfigurationSource().apply { registerCorsConfiguration("/**", configuration) }
    }

    @Bean
    fun jwtEncoder(properties: JwtProperties): JwtEncoder =
        NimbusJwtEncoder.withKeyPair(properties.rsaPublicKey, properties.rsaPrivateKey).build()

    @Bean
    fun jwtDecoder(properties: JwtProperties): JwtDecoder =
        NimbusJwtDecoder.withPublicKey(properties.rsaPublicKey).build().apply {
            setJwtValidator(JwtValidators.createDefaultWithIssuer(properties.issuer))
        }

    private fun HttpSecurityDsl.stateless() {
        cors { }
        csrf { disable() }
        formLogin { disable() }
        httpBasic { disable() }
        logout { disable() }
        sessionManagement { sessionCreationPolicy = SessionCreationPolicy.STATELESS }
    }
}
