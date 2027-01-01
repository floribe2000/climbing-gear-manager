package com.floribe2000.climbinggear.client

import com.floribe2000.climbinggear.contract.account.UserInfo
import com.floribe2000.climbinggear.contract.account.UserSettings
import com.floribe2000.climbinggear.contract.gearconfig.ChecklistQuestion
import com.floribe2000.climbinggear.contract.gearconfig.LocalizedText
import com.floribe2000.climbinggear.contract.gearconfig.Material
import com.floribe2000.climbinggear.contract.gearconfig.QuestionType
import com.floribe2000.climbinggear.contract.inspections.Inspection
import com.floribe2000.climbinggear.contract.inspections.InspectionOutcome
import com.floribe2000.climbinggear.contract.inspections.InspectionSession
import com.floribe2000.climbinggear.contract.inventory.Category
import com.floribe2000.climbinggear.contract.inventory.Condition
import com.floribe2000.climbinggear.contract.inventory.GearItem
import com.floribe2000.climbinggear.contract.inventory.GearPart
import com.floribe2000.climbinggear.contract.inventory.Kit
import com.floribe2000.climbinggear.core.Ids
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import kotlinx.datetime.LocalDate
import kotlin.time.Clock
import kotlin.time.Instant

val testUser = UserInfo(id = "0b0e7a52-6d0a-4c39-8c5d-0f3f0c1b6a11", username = "anna")

val testTime = Instant.parse("2026-06-15T10:00:00Z")
val testDay = LocalDate(2026, 6, 15)

object TestClock : Clock {
    override fun now(): Instant = testTime
}

fun material(
    id: String = "4d9c1df6-55a0-4c37-9f16-b5b0d4e8a001",
    name: String = "Aluminium",
) = Material(id = id, name = name, updatedAt = testTime)

/** Ages after 10 years, unlike the one of [material]. */
fun textile() =
    material(id = "4d9c1df6-55a0-4c37-9f16-b5b0d4e8a002", name = "Polyamide")
        .copy(maxLifetimeFromManufactureDays = 3650)

fun gearPart(
    name: String = "Sling",
    manufactureDate: LocalDate? = testDay,
    id: String = Ids.new(),
) = GearPart(
    id = id,
    name = name,
    category = Category.SLING,
    materialId = textile().id,
    manufactureDate = manufactureDate,
)

fun question(
    id: String = "q1",
    text: String = "Does the gate close?",
    category: Category = Category.CARABINER,
) = ChecklistQuestion(
    id = id,
    category = category,
    text = LocalizedText(text, "$text (de)"),
    type = QuestionType.YES_NO,
    failAnswer = false,
    updatedAt = testTime,
)

fun gearItem(
    id: String,
    tagId: String = "A12",
    condition: Condition = Condition.GOOD,
    owner: OwnerRef = OwnerRef.user(testUser.id),
) = GearItem(
    id = id,
    owner = owner,
    tagId = tagId,
    category = Category.CARABINER,
    materialId = material().id,
    condition = condition,
    createdAt = testTime,
    updatedAt = testTime,
)

fun userSettings(dueSoonWindowDays: Int = 30) =
    UserSettings(
        id = testUser.id,
        owner = OwnerRef.user(testUser.id),
        dueSoonWindowDays = dueSoonWindowDays,
        timezone = "Europe/Berlin",
        locale = "de",
        createdAt = testTime,
        updatedAt = testTime,
    )

fun kit(
    id: String,
    name: String = "Rack",
    vararg itemIds: String,
) = Kit(
    id = id,
    owner = OwnerRef.user(testUser.id),
    name = name,
    itemIds = itemIds.toList(),
    createdAt = testTime,
    updatedAt = testTime,
)

fun session(
    id: String,
    vararg itemIds: String,
) = InspectionSession(
    id = id,
    owner = OwnerRef.user(testUser.id),
    title = "Annual check",
    startedAt = testTime,
    itemIds = itemIds.toList(),
    createdAt = testTime,
    updatedAt = testTime,
)

fun inspection(
    id: String,
    itemId: String,
    sessionId: String? = null,
    outcome: InspectionOutcome = InspectionOutcome.PASS,
) = Inspection(
    id = id,
    owner = OwnerRef.user(testUser.id),
    itemId = itemId,
    sessionId = sessionId,
    inspectedAt = testDay,
    inspectorId = testUser.id,
    outcome = outcome,
    resultingCondition = Condition.GOOD,
    createdAt = testTime,
    updatedAt = testTime,
)
