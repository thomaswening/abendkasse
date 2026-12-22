package io.github.thomaswening.abendkasse.database

import androidx.room.TypeConverter
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.LocalTime

/** A list of texts as JSON, which keeps any character a text may hold. */
private val TEXT_LIST = ListSerializer(String.serializer())

/**
 * Dates and clock times as ISO text (`2026-09-19`, `23:00`), so that the database reads the same in any time zone
 * and a person can read it in an export ([REQ-025](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-025)).
 */
internal class Converters {
    @TypeConverter
    fun dateToText(date: LocalDate): String = date.toString()

    @TypeConverter
    fun textToDate(text: String): LocalDate = LocalDate.parse(text)

    @TypeConverter
    fun timeToText(time: LocalTime): String = time.toString()

    @TypeConverter
    fun textToTime(text: String): LocalTime = LocalTime.parse(text)

    @TypeConverter
    fun textsToJson(texts: List<String>): String = Json.encodeToString(TEXT_LIST, texts)

    @TypeConverter
    fun jsonToTexts(json: String): List<String> = Json.decodeFromString(TEXT_LIST, json)
}
