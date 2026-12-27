# Flyway 로 서비스별 스키마 관리

## Context

JPA 는 `ddl-auto: validate` 라서 테이블을 만들지 않는다. 지금은 테이블을 만들 방법이 없으므로 첫 Entity 를 추가하기 전에 마이그레이션 도구가 필요하다. 두 서비스에 Flyway 를 넣고, 이후 기능 작업은 SQL 파일만 추가하면 되게 만든다.

확인한 내용:
- 로컬 `ieum_member`, `ieum_planning` 에 테이블이 없다. baseline 이나 데이터 이전이 필요 없다.
- Spring Boot 4.1.4 가 Flyway 12.4.0 을 관리한다. Boot 4 는 `spring-boot-starter-flyway` 가 필요하고, MySQL 은 `flyway-mysql` 도 필요하다.
- 서비스 DB 계정은 자기 DB 에만 모든 권한이 있어 마이그레이션을 실행할 수 있다. 초기화 스크립트와 Compose 는 바꾸지 않는다.

## 변경 내용

두 서비스에 똑같이 적용한다.

1. `build.gradle.kts`
   - `implementation("org.springframework.boot:spring-boot-starter-flyway")`
   - `runtimeOnly("org.flywaydb:flyway-mysql")`
   - 버전은 Spring BOM 을 따른다.
2. `src/main/resources/application.yml` 의 `spring.flyway`
   - `validate-migration-naming: true`: 이름이 틀린 SQL 파일을 무시하지 않고 기동을 실패시킨다.
   - `fail-on-missing-locations: true`: 마이그레이션 폴더가 빠지면 기동을 실패시킨다.
   - 나머지는 기본값을 쓴다. `clean` 금지와 순서가 뒤바뀐 마이그레이션 금지가 이미 기본값이다.
3. `src/main/resources/db/migration/.gitkeep`
   - 의미 없는 예시 테이블은 만들지 않는다. 첫 `V1` 은 첫 Entity 와 함께 추가한다.
4. `src/test/kotlin/.../FlywayMigrationTest.kt` (새 파일, 기존 `support/IntegrationTest` 사용)
   - 애플리케이션이 뜨면 `flyway_schema_history` 테이블이 있고, 대기 중이거나 실패한 마이그레이션이 없다.
   - `clean` 금지와 위 두 설정이 켜져 있다.
5. `README.md`
   - 기술 스택에 Flyway 를 추가하고 "다음 단계"에서 뺀다.
   - 규칙을 추가한다: 파일 이름은 `V<번호>__<설명>.sql`, 번호는 서비스별로 1씩 늘린다. 머지된 파일은 절대 수정해서는 안 되며 새 번호로 고쳐야 한다. 다른 서비스의 DB 를 참조하는 SQL 은 절대 쓰면 안 된다.

운영용 마이그레이션 계정 분리와 배포 단계 분리는 배포 환경을 정할 때 다룬다.

## 작업 순서

1. 이슈 "Flyway 로 서비스별 스키마 관리" 를 만들고, 최신 `origin/dev` 에서 `feat/<이슈번호>-flyway` 브랜치를 만든다. 이 계획을 `docs/plan-<이슈번호>-flyway.md` 로 저장한다.
2. 테스트를 먼저 쓰고 실패를 확인한 뒤 구현한다.
3. 커밋, 푸시, `dev` 대상 PR 까지 진행한다. CI 통과 후 **머지 전에 사용자 확인을 받는다.**

## 검증

- 두 서비스를 동시에 `./gradlew clean build` 로 검사한다.
- 스크래치 복사본에서 실제 동작을 확인한다.
  - `V1` SQL 과 그에 맞는 Entity 를 넣으면 테이블이 생기고 기동한다.
  - Entity 와 SQL 의 컬럼이 다르면 `validate` 가 기동을 막는다. Flyway 가 JPA 보다 먼저 실행되는 것도 이때 확인된다.
  - 이름이 틀린 SQL 파일을 넣으면 기동이 실패한다.
- 별도 프로젝트 이름과 포트로 Compose 를 띄워 bootJar 안에서도 마이그레이션 폴더를 찾는지, 두 DB 에 `flyway_schema_history` 가 각각 생기는지 확인한다. 실행 중인 IEUM 컨테이너는 건드리지 않는다.
- PR 의 `ci-result` 가 통과한다.
