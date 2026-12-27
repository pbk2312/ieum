# 0002. 헥사고날 아키텍처와 ArchUnit 검사

- 상태: 채택
- 날짜: 2026-12-27

## 배경

비즈니스 규칙을 웹·영속성 기술과 분리해야 한다. 규칙을 문서로만 두면 지켜지는지 확인할 수 없다.

## 결정

- 패키지를 `domain`, `application`, `adapter`, `config` 로 나눈다. 의존 방향은 `adapter → application → domain` 이다.
- `domain` 은 Spring 과 JPA 에 의존해서는 안 된다. JPA Entity 는 `adapter/output/persistence` 에 두고 도메인 모델과 매핑한다.
- 서비스별 `ArchitectureTest` 가 빌드할 때마다 규칙을 검사한다.

## 대안

기록 없음.

## 결과

- 도메인 모델과 JPA Entity 를 따로 만들고 매핑하는 코드가 필요하다.
- 아직 코드가 없는 패키지가 있어 검사는 빈 대상을 허용한다.

## 코드 위치

- `services/*/src/main/kotlin/com/ieum/**`
- `services/*/src/test/kotlin/com/ieum/*/architecture/ArchitectureTest.kt`
