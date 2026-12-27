# 0004. Flyway 로 서비스별 스키마 관리

- 상태: 채택
- 날짜: 2026-12-27

## 배경

JPA 는 `ddl-auto: validate` 라서 테이블을 만들지 않는다. 첫 Entity 를 추가하기 전에 스키마를 만들 방법이 필요했다.

## 결정

- 서비스는 기동할 때 `db/migration` 의 SQL 을 Flyway 로 자기 DB 에 적용한다. JPA 는 검사만 한다.
- 잘못된 파일 이름과 빠진 마이그레이션 폴더는 기동을 실패시킨다.
- 머지된 마이그레이션은 절대 수정하거나 삭제해서는 안 된다.

## 대안

기록 없음.

## 결과

- Entity 를 바꾸는 PR 은 마이그레이션을 함께 포함해야 한다.
- 운영용 마이그레이션 계정 분리와 배포 단계 분리는 배포 환경을 정할 때 다시 결정한다.

## 코드 위치

- `services/*/build.gradle.kts`
- `services/*/src/main/resources/application.yml`
- `services/*/src/main/resources/db/migration/**`
