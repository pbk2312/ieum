plugins {
    kotlin("jvm") version "2.3.21"
    kotlin("plugin.spring") version "2.3.21"
    kotlin("plugin.jpa") version "2.3.21"
    id("org.springframework.boot") version "4.1.4"
    id("io.spring.dependency-management") version "1.1.7"
}

group = "com.ieum"
version = "0.0.1-SNAPSHOT"

val springdocVersion = "3.1.1"
val archunitVersion = "1.5.1"
val ktlintVersion = "2.0.0"

kotlin {
    jvmToolchain(21)
    compilerOptions {
        freeCompilerArgs.addAll("-Xjsr305=strict", "-Xannotation-default-target=param-property")
    }
}

// Hibernate 지연 로딩 프록시는 상속 가능한 엔티티 클래스를 요구한다
allOpen {
    annotation("jakarta.persistence.Entity")
    annotation("jakarta.persistence.MappedSuperclass")
    annotation("jakarta.persistence.Embeddable")
}

repositories {
    mavenCentral()
}

val ktlint by configurations.creating

dependencies {
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    implementation("org.springframework.boot:spring-boot-starter-flyway")
    // member-service 전용 시작
    implementation("org.springframework.boot:spring-boot-starter-security-oauth2-resource-server")
    implementation("org.springframework.boot:spring-boot-starter-restclient")
    // member-service 전용 끝
    implementation("org.jetbrains.kotlin:kotlin-reflect")
    implementation("tools.jackson.module:jackson-module-kotlin")
    implementation("org.springdoc:springdoc-openapi-starter-webmvc-ui:$springdocVersion")
    runtimeOnly("com.mysql:mysql-connector-j")
    runtimeOnly("org.flywaydb:flyway-mysql")

    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
    testImplementation("org.springframework.boot:spring-boot-starter-data-jpa-test")
    // member-service 전용 시작
    testImplementation("org.springframework.boot:spring-boot-starter-security-oauth2-resource-server-test")
    // member-service 전용 끝
    testImplementation("org.springframework.boot:spring-boot-testcontainers")
    testImplementation("org.testcontainers:testcontainers-mysql")
    testImplementation("com.tngtech.archunit:archunit:$archunitVersion")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")

    // 의존성을 포함한 jar 를 써야 Spring BOM 이 ktlint 의 Kotlin 버전을 낮추지 않는다
    ktlint("io.github.ktlint.core:ktlint-cli:$ktlintVersion") {
        attributes {
            attribute(Bundling.BUNDLING_ATTRIBUTE, objects.named(Bundling.SHADOWED))
        }
    }
}

tasks.bootJar {
    archiveFileName = "application.jar"
}

tasks.test {
    useJUnitPlatform()
}

val ktlintPatterns = listOf("src/**/*.kt", "*.kts")

val ktlintCheck by tasks.registering(JavaExec::class) {
    group = LifecycleBasePlugin.VERIFICATION_GROUP
    description = "Kotlin 코드 형식을 검사한다"
    classpath = ktlint
    mainClass = "io.github.ktlint.core.Main"
    args(ktlintPatterns)
}

tasks.register<JavaExec>("ktlintFormat") {
    group = LifecycleBasePlugin.VERIFICATION_GROUP
    description = "Kotlin 코드 형식을 고친다"
    classpath = ktlint
    mainClass = "io.github.ktlint.core.Main"
    args(listOf("-F") + ktlintPatterns)
}

tasks.check {
    dependsOn(ktlintCheck)
}
