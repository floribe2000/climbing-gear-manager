package com.floribe2000.climbinggear.server

import com.tngtech.archunit.base.DescribedPredicate.alwaysTrue
import com.tngtech.archunit.base.DescribedPredicate.not
import com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage
import com.tngtech.archunit.core.importer.ClassFileImporter
import com.tngtech.archunit.core.importer.ImportOption
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses
import com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldNotBeEmpty

private const val ROOT = "com.floribe2000.climbinggear.server"
private val productionCode = ImportOption.DoNotIncludeTests()

class ArchitectureSpec :
    FunSpec({
        val classes = ClassFileImporter().withImportOption(productionCode).importPackages(ROOT)
        val shell = resideInAPackage("$ROOT.shell..")

        test("the rules look at something") {
            classes.toList().shouldNotBeEmpty()
        }

        test("slices use each other only through their api package") {
            slices()
                .matching("$ROOT.(*)..")
                .should()
                .notDependOnEachOther()
                .ignoreDependency(shell, alwaysTrue())
                .ignoreDependency(alwaysTrue(), resideInAPackage("$ROOT.core.."))
                .ignoreDependency(alwaysTrue(), resideInAPackage("$ROOT.*.api.."))
                .check(classes)
        }

        test("core does not know any slice") {
            val slice =
                resideInAPackage("$ROOT..")
                    .and(not(resideInAPackage("$ROOT.core..")))

            noClasses()
                .that()
                .resideInAPackage("$ROOT.core..")
                .should()
                .dependOnClassesThat(slice)
                .check(classes)
        }

        test("only the entry points use the shell") {
            noClasses()
                .that()
                .resideOutsideOfPackage("$ROOT.shell..")
                .should()
                .dependOnClassesThat()
                .resideInAPackage("$ROOT.shell..")
                .check(classes)
        }
    })
