package io.github.thomaswening.abendkasse.database

import androidx.room.TypeConverter
import java.time.LocalDate
import java.time.LocalTime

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
}
