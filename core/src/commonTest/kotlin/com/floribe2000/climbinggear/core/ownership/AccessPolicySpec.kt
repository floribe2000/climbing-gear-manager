package com.floribe2000.climbinggear.core.ownership

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class AccessPolicySpec :
    FunSpec({
        val anna = Principal("anna")

        test("users read and write their own records") {
            AccessPolicy.canRead(anna, OwnerRef.user("anna")) shouldBe true
            AccessPolicy.canWrite(anna, OwnerRef.user("anna")) shouldBe true
        }

        test("records of other users are out of reach, also for admins") {
            listOf(anna, anna.copy(isAdmin = true)).forEach { principal ->
                AccessPolicy.canRead(principal, OwnerRef.user("ben")) shouldBe false
                AccessPolicy.canWrite(principal, OwnerRef.user("ben")) shouldBe false
            }
        }

        test("a group with the id of the user is not the user") {
            val group = OwnerRef(OwnerType.GROUP, "anna")

            AccessPolicy.canRead(anna, group) shouldBe false
            AccessPolicy.canWrite(anna, group) shouldBe false
        }

        test("only admins change the global configuration") {
            AccessPolicy.canWriteGlobalConfig(anna) shouldBe false
            AccessPolicy.canWriteGlobalConfig(anna.copy(isAdmin = true)) shouldBe true
        }
    })
