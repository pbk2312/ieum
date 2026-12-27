package com.ieum.planning.architecture

import com.tngtech.archunit.core.domain.JavaClasses
import com.tngtech.archunit.core.importer.ClassFileImporter
import com.tngtech.archunit.core.importer.ImportOption
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noFields
import com.tngtech.archunit.library.Architectures.layeredArchitecture
import com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices
import jakarta.persistence.Entity
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Value
import org.springframework.web.bind.annotation.RestController

class ArchitectureTest {
    private val productionClasses: JavaClasses =
        ClassFileImporter()
            .withImportOption(ImportOption.DoNotIncludeTests())
            .importPackages(ROOT)

    @Test
    fun `Domain 은 외부 프레임워크와 다른 계층에 의존하지 않는다`() {
        classes()
            .that()
            .resideInAPackage("$ROOT.domain..")
            .should()
            .onlyDependOnClassesThat()
            .resideInAnyPackage("$ROOT.domain..", "java..", "kotlin..", "org.jetbrains.annotations..")
            .check(productionClasses)
    }

    @Test
    fun `의존성은 Adapter 에서 Application 을 거쳐 Domain 으로 향한다`() {
        layeredArchitecture()
            .consideringOnlyDependenciesInLayers()
            .withOptionalLayers(true)
            .layer("Domain")
            .definedBy("$ROOT.domain..")
            .layer("Application")
            .definedBy("$ROOT.application..")
            .layer("Adapter")
            .definedBy("$ROOT.adapter..")
            .layer("Config")
            .definedBy("$ROOT.config..")
            .whereLayer("Application")
            .mayOnlyBeAccessedByLayers("Adapter", "Config")
            .whereLayer("Adapter")
            .mayOnlyBeAccessedByLayers("Config")
            .whereLayer("Config")
            .mayNotBeAccessedByAnyLayer()
            .check(productionClasses)
    }

    @Test
    fun `Application 은 웹과 영속성 기술에 의존하지 않는다`() {
        noClasses()
            .that()
            .resideInAPackage("$ROOT.application..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage(
                "jakarta.persistence..",
                "jakarta.servlet..",
                "org.hibernate..",
                "org.springframework.data..",
                "org.springframework.web..",
            ).allowEmptyShould(true)
            .check(productionClasses)
    }

    @Test
    fun `Input Adapter 는 Output Adapter 에 의존하지 않는다`() {
        noClasses()
            .that()
            .resideInAPackage("$ROOT.adapter.input..")
            .should()
            .dependOnClassesThat()
            .resideInAPackage("$ROOT.adapter.output..")
            .allowEmptyShould(true)
            .check(productionClasses)
    }

    @Test
    fun `Output Adapter 는 Input Adapter 에 의존하지 않는다`() {
        noClasses()
            .that()
            .resideInAPackage("$ROOT.adapter.output..")
            .should()
            .dependOnClassesThat()
            .resideInAPackage("$ROOT.adapter.input..")
            .allowEmptyShould(true)
            .check(productionClasses)
    }

    @Test
    fun `Adapter 는 유스케이스 구현이 아니라 Port 에 의존한다`() {
        noClasses()
            .that()
            .resideInAPackage("$ROOT.adapter..")
            .should()
            .dependOnClassesThat()
            .resideInAPackage("$ROOT.application.service..")
            .allowEmptyShould(true)
            .check(productionClasses)
    }

    @Test
    fun `Port 는 유스케이스 구현에 의존하지 않는다`() {
        noClasses()
            .that()
            .resideInAPackage("$ROOT.application.port..")
            .should()
            .dependOnClassesThat()
            .resideInAPackage("$ROOT.application.service..")
            .allowEmptyShould(true)
            .check(productionClasses)
    }

    @Test
    fun `RestController 는 웹 Adapter 에만 둔다`() {
        classes()
            .that()
            .areAnnotatedWith(RestController::class.java)
            .should()
            .resideInAPackage("$ROOT.adapter.input.web..")
            .allowEmptyShould(true)
            .check(productionClasses)
    }

    @Test
    fun `JPA Entity 는 영속성 Adapter 에만 둔다`() {
        classes()
            .that()
            .areAnnotatedWith(Entity::class.java)
            .should()
            .resideInAPackage("$ROOT.adapter.output.persistence..")
            .allowEmptyShould(true)
            .check(productionClasses)
    }

    @Test
    fun `도메인 패키지는 서로 순환 의존하지 않는다`() {
        slices()
            .matching("$ROOT.domain.(*)..")
            .should()
            .beFreeOfCycles()
            .allowEmptyShould(true)
            .check(productionClasses)
    }

    @Test
    fun `필드 주입을 사용하지 않는다`() {
        // 생성자 파라미터의 애너테이션은 Kotlin 컴파일러가 final 필드에도 복사하므로 제외한다
        noFields()
            .that()
            .areNotFinal()
            .should()
            .beAnnotatedWith(Autowired::class.java)
            .orShould()
            .beAnnotatedWith(Value::class.java)
            .allowEmptyShould(true)
            .check(productionClasses)
    }

    private companion object {
        const val ROOT = "com.ieum.planning"
    }
}
