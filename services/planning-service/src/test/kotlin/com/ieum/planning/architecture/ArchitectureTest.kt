package com.ieum.planning.architecture

import com.tngtech.archunit.core.domain.JavaClasses
import com.tngtech.archunit.core.importer.ClassFileImporter
import com.tngtech.archunit.core.importer.ImportOption
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses
import com.tngtech.archunit.library.Architectures.layeredArchitecture
import org.junit.jupiter.api.Test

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

    private companion object {
        const val ROOT = "com.ieum.planning"
    }
}
