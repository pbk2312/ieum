---
paths:
  - "**/*.kt"
  - "**/*.kts"
---

# Kotlin + Spring Boot 규칙

프로젝트의 기존 관례가 이 문서와 다르면 프로젝트를 따른다.

## Kotlin
- `!!` 를 쓰지 않는다. `?:` 로 의미 있는 예외를 던지거나 `requireNotNull(x) { "이유" }` 를 쓴다
- `val` 과 읽기 전용 컬렉션이 기본이다
- Java 라이브러리에서 온 값은 null 일 수 있다고 보고 경계에서 타입을 확정한다
- `sealed` 타입과 `enum` 을 `when` 으로 나눌 때 `else` 를 쓰지 않는다. 새 값이 생기면 컴파일러가 알려준다
- 스코프 함수를 겹쳐 쓰지 않는다

## Spring
- 생성자 주입만 쓴다. `@Autowired lateinit var` 는 테스트에서만 허용한다
- 요청 DTO 는 `data class` 로 만들고 검증 애너테이션은 `@field:NotBlank` 처럼 대상을 적는다
- 설정값은 `@ConfigurationProperties` 를 붙인 `data class` 로 받는다
- 엔티티를 API 응답으로 내보내지 않는다. 응답 DTO 로 바꾼다
- 같은 클래스 안에서 호출한 `@Transactional`, `@Async`, `@Cacheable` 메서드는 프록시를 거치지 않아 동작하지 않는다
- 조회 서비스는 `@Transactional(readOnly = true)` 를 쓴다. 트랜잭션 안에서 외부 API 를 호출하지 않는다
- 로그는 로거로 남긴다. `println` 은 훅이 막는다

## JPA
- 엔티티에 `data class` 를 쓰지 않는다. `equals`/`hashCode`/`toString` 이 지연 로딩 연관을 건드린다
- `kotlin("plugin.jpa")` 와 `kotlin("plugin.spring")` 을 적용한다. 지연 로딩 프록시를 만들려면 `allOpen` 에 `Entity`, `MappedSuperclass`, `Embeddable` 을 넣는다
- 연관은 `FetchType.LAZY` 로 둔다. `@ManyToOne` 과 `@OneToOne` 의 기본값은 EAGER 다
- 변경이 필요한 필드는 `protected set` 으로 두고 의미 있는 메서드로 바꾼다
- 목록 조회는 N+1 을 확인한다. 컬렉션 fetch join 과 페이징을 함께 쓰지 않는다

## 코루틴
- `suspend` 함수에서 JDBC 같은 블로킹 호출은 `withContext(Dispatchers.IO)` 로 감싼다
- `runCatching` 과 `catch (e: Exception)` 은 `CancellationException` 까지 잡는다. 취소 예외는 다시 던진다
- `GlobalScope` 와 요청 스레드의 `runBlocking` 을 쓰지 않는다
- `@Transactional` 은 스레드에 묶인다. JPA 트랜잭션 안에서 디스패처를 바꾸지 않는다

## 테스트
- Kotest 또는 JUnit 5 와 MockK 를 쓴다. 한 프로젝트 안에서 섞지 않는다
- 테스트 이름은 한국어 문장으로 쓴다. 조건과 기대 결과가 드러나야 한다
- 레포지토리는 `@DataJpaTest`, 컨트롤러는 `@WebMvcTest` 처럼 필요한 범위만 띄운다
- 실행: `./gradlew test --tests "패키지.클래스명"`
