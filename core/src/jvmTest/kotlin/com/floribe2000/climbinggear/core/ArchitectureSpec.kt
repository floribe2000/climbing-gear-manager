package com.floribe2000.climbinggear.core

import com.tngtech.archunit.core.importer.ClassFileImporter
import com.tngtech.archunit.core.importer.ImportOption
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses
import io.kotest.core.spec.style.FunSpec

private const val ROOT = "com.floribe2000.climbinggear"

/** ArchUnit's own filter for tests does not know the directories of multiplatform projects. */
private val productionCode = ImportOption { !it.contains("/jvm/test/") }

class ArchitectureSpec :
    FunSpec({
        val classes = ClassFileImporter().withImportOption(productionCode).importPackages(ROOT)

        test("core knows neither a slice nor a framework") {
            noClasses()
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage(
                    "$ROOT.contract..",
                    "$ROOT.client..",
                    "$ROOT.server..",
                    "androidx..",
                    "io.ktor..",
                ).check(classes)
        }
    })
