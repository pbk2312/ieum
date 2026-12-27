# 0001. 서비스 2개 분리와 서비스별 DB 소유

- 상태: 채택
- 날짜: 2026-12-27

## 배경

회원·인증과 모임·투표는 책임이 다르다. 각 서비스를 독립적으로 빌드하고 배포할 수 있어야 한다.

## 결정

- `member-service`(회원, 인증)와 `planning-service`(모임, 장소, 코스, 일정, 투표)를 독립 Gradle 프로젝트로 둔다. 루트 빌드는 두지 않는다.
- MySQL 컨테이너는 하나를 쓰되 DB 와 계정을 서비스별로 나눈다. 각 계정은 자기 DB 권한만 가진다.
- 서비스는 다른 서비스의 Entity, Repository, DB 를 절대 직접 사용해서는 안 된다.
- 다른 서비스의 데이터는 ID 로만 참조하고 `application/port/output` 뒤의 HTTP 어댑터로 조회한다.

## 대안

기록 없음.

## 결과

- 서비스 간 조인과 단일 트랜잭션을 쓸 수 없다.
- 메시징을 도입할 때는 같은 출력 포트에 새 어댑터를 추가할 수 있다.
- 서비스 간 인증 방식은 아직 정하지 않았다.

## 코드 위치

- `services/*/settings.gradle.kts`
- `services/*/src/main/resources/application.yml`
- `infrastructure/docker/mysql/init/01-create-databases.sh`
- `docker-compose.yml`
