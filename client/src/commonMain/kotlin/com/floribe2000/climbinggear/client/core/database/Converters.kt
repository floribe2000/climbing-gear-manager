package com.floribe2000.climbinggear.client.core.database

import androidx.room3.ColumnTypeConverter
import com.floribe2000.climbinggear.core.GearJson
import kotlinx.datetime.LocalDate
import kotlin.time.Instant

/** Column types that several slices need. Dates and times are ISO text, which also sorts correctly. */
object Converters {
    @ColumnTypeConverter
    fun dateToText(date: LocalDate?): String? = date?.toString()

    @ColumnTypeConverter
    fun textToDate(text: String?): LocalDate? = text?.let(LocalDate::parse)

    @ColumnTypeConverter
    fun instantToText(instant: Instant?): String? = instant?.toString()

    @ColumnTypeConverter
    fun textToInstant(text: String?): Instant? = text?.let(Instant::parse)

    @ColumnTypeConverter
    fun mapToJson(map: Map<String, String>): String = GearJson.encodeToString(map)

    @ColumnTypeConverter
    fun jsonToMap(json: String): Map<String, String> = GearJson.decodeFromString(json)

    @ColumnTypeConverter
    fun listToJson(list: List<String>): String = GearJson.encodeToString(list)

    @ColumnTypeConverter
    fun jsonToList(json: String): List<String> = GearJson.decodeFromString(json)
}
