# IEUM CI 구축과 ArchUnit 규칙 보강

## Context

기능 구현 전에 모든 PR 을 자동 검증하는 CI 를 만든다. 지금은 `.github/` 가 없고, 빌드와 린트를 로컬에서만 확인한다.

- **ArchUnit 은 이미 있다.** 두 서비스의 `ArchitectureTest.kt` 에 규칙이 3개씩 있고 `./gradlew build` 때 실행된다. 이번에는 빠진 규칙을 추가한다.
- ktlint 는 로컬 CLI(2.0.0)로만 돌렸고 Gradle 에 연결돼 있지 않다.
- `gh` 토큰에 `workflow` 권한이 없다. 워크플로 파일 푸시가 거부될 수 있다.

## 1. 준비

1. `MemberServiceApplication.kt` 의 미커밋 오타(`@SprinngBootApplication`, import 누락)를 `git restore` 로 되돌린다. **이 계획을 승인하면 되돌리는 것에도 동의한 것으로 본다.**
2. `gh` 로 이슈를 만든다: "CI 구축과 아키텍처 규칙 보강"
3. `dev` 에서 `chore/<이슈번호>-ci` 브랜치를 만들고, 이 계획을 `docs/plan-<이슈번호>-ci.md` 로 저장한다.

## 2. CI: `.github/workflows/ci.yml`

실행 조건은 `main`, `dev` 대상 PR 과 두 브랜치의 푸시다. 권한은 `contents: read` 만 주고, 같은 PR 에 새 푸시가 오면 이전 실행을 취소한다. 잡마다 제한 시간을 둔다.

| 잡 | 내용 |
|---|---|
| `build` (서비스별 매트릭스) | JDK 21, `./gradlew build`: 컴파일, ktlint, ArchUnit, Testcontainers 통합 테스트. 실패하면 테스트 리포트를 업로드한다 |
| `compose` | `.env.example` 로 `docker compose up -d --build --wait` 를 실행하고 두 서비스의 `/api/v1/health` 와 `/actuator/health` 를 호출한다. 실패하면 컨테이너 로그를 출력한다 |
| `ci-result` | 앞의 잡이 모두 성공했는지 확인한다. 머지 필수 검사는 이것 하나로 고정한다 |

- 액션은 커밋 SHA 로 고정하고 버전을 주석으로 적는다: checkout v7.0.1, setup-java v6.3.0, gradle/actions v6.5.0, upload-artifact v7.0.2
- Gradle 캐시는 오픈소스인 `cache-provider: basic` 을 쓴다. 기본값은 별도 약관이 붙는 상용 구성 요소다. PR 은 캐시를 읽기만 한다.
- 서비스가 2개뿐이므로 변경 경로와 관계없이 항상 둘 다 빌드한다.
- GitHub Secrets 는 쓰지 않는다. Compose 검사는 `.env.example` 의 예시 값만 쓴다.

## 3. ArchUnit 규칙 추가

대상: `services/{member,planning}-service/src/test/kotlin/com/ieum/*/architecture/ArchitectureTest.kt`. 기존 3개는 유지하고 두 서비스에 같은 규칙을 추가한다.

- input 어댑터와 output 어댑터는 서로 의존하지 않는다.
- 어댑터는 `application.service` 구현이 아니라 `application.port` 에 의존한다.
- `application.port` 는 `application.service` 에 의존하지 않는다.
- `@RestController` 는 `adapter.input.web` 에만, `@Entity` 는 `adapter.output.persistence` 에만 둔다.
- 도메인 하위 패키지(예: gathering, place) 사이에 순환 의존이 없다.
- 필드 주입을 쓰지 않는다. 컴파일러가 생성자 파라미터의 애너테이션을 `final` 필드에도 복사하므로 `final` 이 아닌 필드만 검사한다.

아직 대상 클래스가 없는 규칙에는 `allowEmptyShould(true)` 를 붙인다.

## 4. 그 밖에 추가할 것

- **ktlint**: 두 `build.gradle.kts` 에 ktlint 2.0.0 을 실행하는 `ktlintCheck`, `ktlintFormat` 작업을 추가하고 `check` 에 연결한다. `ktlint-gradle` 15.0.1 플러그인은 Gradle 8.14.5 의 내장 Kotlin 과 충돌해 쓰지 않고, ktlint 공식 문서의 JavaExec 방식을 따른다.
- **`.github/dependabot.yml`**: GitHub Actions, 두 서비스의 Gradle 과 Dockerfile 을 주 1회 확인하고 묶어서 `dev` 로 PR 을 보낸다. Java 메이저 업그레이드는 제외한다. MySQL 이미지는 테스트 코드의 버전과 함께 바꿔야 하므로 대상에 넣지 않는다.
- **PR 템플릿과 이슈 템플릿(기능, 버그)**: 이슈 → PR 흐름에 맞춘 짧은 한국어 양식
- **`main`, `dev` 브랜치 보호(GitHub ruleset)**: PR 필수, `ci-result` 통과 필수, 강제 푸시와 삭제 금지. 1인 작업이므로 승인 수는 0 으로 둔다.
- **README**: CI 배지와 검사 항목, 린트 명령을 추가하고 "다음 단계"에서 CI 를 뺀다.

배포(CD), 커버리지 기준, Flyway 는 넣지 않는다. 배포 대상과 비즈니스 코드가 아직 없다.

## 5. 푸시, PR, 머지

1. 커밋을 린트, ArchUnit, CI, 문서로 나누고 `dev` 로 PR 을 만든다.
2. `workflow` 권한 때문에 푸시가 거부되면 사용자에게 `! gh auth refresh -s workflow` 실행을 요청한다.
3. CI 가 통과하면 **머지 전에 사용자 확인을 받는다.**
4. `dev` 머지 후 ruleset 을 적용한다. `ci-result` 가 실제로 실행된 뒤에 걸어야 머지가 막히지 않는다.
5. Dependabot 과 이슈 템플릿은 기본 브랜치인 `main` 에 있어야 동작한다. `dev` → `main` PR 까지 만들고, 이 머지도 확인을 받는다.

## 검증

- 두 서비스에서 `./gradlew clean build` 가 통과한다.
- 스크래치 복사본에 규칙별 위반 코드를 넣어 새 ArchUnit 규칙이 각각 실패하는지 확인한다. 형식 위반을 넣어 `ktlintCheck` 실패도 확인한다.
- `actionlint` 컨테이너로 워크플로 문법을 검사한다.
- PR 에서 `build` 2개, `compose`, `ci-result` 가 모두 성공한다.
- ruleset 적용 후 API 로 `main` 과 `dev` 에 걸린 규칙을 조회한다. 시험용 직접 푸시는 하지 않는다.
