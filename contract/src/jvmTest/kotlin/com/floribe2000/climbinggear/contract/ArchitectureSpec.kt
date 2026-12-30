package com.floribe2000.climbinggear.contract

import com.tngtech.archunit.core.importer.ClassFileImporter
import com.tngtech.archunit.core.importer.ImportOption
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

private const val ROOT = "com.floribe2000.climbinggear"

/** ArchUnit's own filter for tests does not know the directories of multiplatform projects. */
private val productionCode = ImportOption { !it.contains("/jvm/test/") }

/**
 * Which other slices the contract of a slice may use. A contract is the public part of its slice, so using another one
 * is allowed, but every new connection between slices has to be added here on purpose.
 */
private val allowedDependencies =
    mapOf(
        "account" to emptySet(),
        "clubs" to emptySet(),
        "export" to setOf("inventory", "gearconfig", "inspections"),
        "gearconfig" to setOf("inventory"),
        "inspections" to setOf("inventory", "gearconfig"),
        "inventory" to setOf("gearconfig"),
    )

class ArchitectureSpec :
    FunSpec({
        val imported =
            ClassFileImporter()
                .withImportOption(productionCode)
                .importPackages("$ROOT.contract")

        test("the contract is free of frameworks and of client and server code") {
            noClasses()
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage("$ROOT.client..", "$ROOT.server..", "androidx..", "io.ktor..")
                .check(imported)
        }

        test("every slice is listed with its dependencies") {
            val slices = imported.map { it.packageName.removePrefix("$ROOT.contract.").substringBefore('.') }.toSet()

            slices shouldBe allowedDependencies.keys
        }

        allowedDependencies.forEach { (slice, others) ->
            test("$slice uses only the slices it may use") {
                val forbidden = allowedDependencies.keys - others - slice

                noClasses()
                    .that()
                    .resideInAPackage("$ROOT.contract.$slice..")
                    .should()
                    .dependOnClassesThat()
                    .resideInAnyPackage(*forbidden.map { "$ROOT.contract.$it.." }.toTypedArray())
                    .check(imported)
            }
        }
    })
