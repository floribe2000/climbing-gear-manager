package com.floribe2000.climbinggear.client

import androidx.navigation3.runtime.NavKey
import com.floribe2000.climbinggear.client.shell.allRoutes
import com.tngtech.archunit.base.DescribedPredicate.alwaysTrue
import com.tngtech.archunit.base.DescribedPredicate.not
import com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage
import com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAnyPackage
import com.tngtech.archunit.core.importer.ClassFileImporter
import com.tngtech.archunit.core.importer.ImportOption
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses
import com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.collections.shouldNotBeEmpty
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationStrategy
import kotlinx.serialization.modules.SerializersModuleCollector
import kotlin.reflect.KClass

private const val ROOT = "com.floribe2000.climbinggear.client"
private val productionCode = ImportOption { !it.contains("/jvm/test/") }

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
                .ignoreDependency(alwaysTrue(), resideInAPackage("$ROOT.resources.."))
                .ignoreDependency(alwaysTrue(), resideInAPackage("$ROOT.*.api.."))
                .check(classes)
        }

        test("every route is registered, so that its page can be saved and has an address") {
            val registered = mutableSetOf<String>()
            allRoutes.dumpTo(
                object : SerializersModuleCollector {
                    override fun <T : Any> contextual(
                        kClass: KClass<T>,
                        provider: (List<KSerializer<*>>) -> KSerializer<*>,
                    ) = Unit

                    override fun <Base : Any, Sub : Base> polymorphic(
                        baseClass: KClass<Base>,
                        actualClass: KClass<Sub>,
                        actualSerializer: KSerializer<Sub>,
                    ) {
                        registered += actualClass.java.name
                    }

                    override fun <Base : Any> polymorphicDefaultSerializer(
                        baseClass: KClass<Base>,
                        defaultSerializerProvider: (Base) -> SerializationStrategy<Base>?,
                    ) = Unit

                    override fun <Base : Any> polymorphicDefaultDeserializer(
                        baseClass: KClass<Base>,
                        defaultDeserializerProvider: (String?) -> DeserializationStrategy<Base>?,
                    ) = Unit
                },
            )
            val routes = classes.filter { it.isAssignableTo(NavKey::class.java) && !it.isInterface }.map { it.name }
            registered shouldContainExactlyInAnyOrder routes
        }

        test("core does not know any slice") {
            val slice =
                resideInAPackage("$ROOT..")
                    .and(not(resideInAnyPackage("$ROOT.core..", "$ROOT.resources..")))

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
