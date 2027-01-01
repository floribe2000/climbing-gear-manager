package com.floribe2000.climbinggear.client.shell

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.waitUntilAtLeastOneExists
import com.floribe2000.climbinggear.client.FakeServer
import com.floribe2000.climbinggear.client.core.ui.formatDate
import com.floribe2000.climbinggear.client.gearItem
import com.floribe2000.climbinggear.client.gearPart
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.inventory_at_latest
import com.floribe2000.climbinggear.client.resources.inventory_parts_title
import com.floribe2000.climbinggear.client.resources.inventory_replace_part
import com.floribe2000.climbinggear.client.resources.inventory_replace_part_row
import com.floribe2000.climbinggear.client.resources.inventory_tag_duplicate
import com.floribe2000.climbinggear.client.textile
import com.floribe2000.climbinggear.contract.gearconfig.Material
import io.kotest.core.spec.style.FunSpec
import kotlinx.datetime.LocalDate

/** Gear that is made of several parts. */
@OptIn(ExperimentalTestApi::class)
class PartsSpec :
    FunSpec({
        fun server() = FakeServer().apply { put(Material.ENTITY, Material.serializer(), textile()) }

        test("the list and the details name the part that has to be replaced first") {
            val server = server()
            val (sling, loop) = gearPart("Sling", LocalDate(2016, 6, 1)) to gearPart("Loop", LocalDate(2020, 6, 1))
            val item = gearItem("i1", tagId = "A1").copy(parts = listOf(loop, sling))
            server.put(
                item.copy(manufactureDate = LocalDate(2020, 1, 1), maxLifetimeFromManufactureDaysOverride = 3652),
            )
            val date = formatDate(LocalDate(2026, 5, 30))
            appTest(server) {
                val row = text(Res.string.inventory_replace_part_row, "Sling", date)
                waitUntilAtLeastOneExists(hasText(row, substring = true), TIMEOUT)

                click(hasText("A1"))
                waitUntilAtLeastOneExists(hasText(text(Res.string.inventory_parts_title)), TIMEOUT)
                onNodeWithText(text(Res.string.inventory_replace_part, "Sling")).assertExists()
                onNodeWithText("Loop").assertExists()
                onNodeWithText(formatDate(LocalDate(2030, 5, 30))).assertExists()
                // The item itself has a limit as well.
                onNodeWithText(formatDate(LocalDate(2029, 12, 31))).assertExists()
            }
        }

        test("a tag that a part of another item carries is pointed out") {
            val server = server()
            server.put(gearItem("i1", tagId = "A1").copy(parts = listOf(gearPart("Loop").copy(tagId = "K7"))))
            server.put(gearItem("i2", tagId = "K7"))
            appTest(server) {
                click(hasText("A1"))
                waitUntilAtLeastOneExists(hasText(text(Res.string.inventory_tag_duplicate)), TIMEOUT)
                onNodeWithText("Loop").assertExists()
            }
        }

        test("a date is not certain while the age of another part is unknown") {
            val server = server()
            val parts = listOf(gearPart("Sling", LocalDate(2016, 6, 1)), gearPart("Loop", manufactureDate = null))
            server.put(gearItem("i1", tagId = "A1").copy(parts = parts))
            appTest(server) {
                val date = text(Res.string.inventory_at_latest, formatDate(LocalDate(2026, 5, 30)))
                val row = text(Res.string.inventory_replace_part_row, "Sling", date)
                waitUntilAtLeastOneExists(hasText(row, substring = true), TIMEOUT)

                click(hasText("A1"))
                waitUntilAtLeastOneExists(hasText(date), TIMEOUT)
            }
        }
    })
