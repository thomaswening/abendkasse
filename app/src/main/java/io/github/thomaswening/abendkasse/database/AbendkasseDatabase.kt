package io.github.thomaswening.abendkasse.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration

/**
 * The file name of the database in the app's own storage, which Android's backup includes by this name
 * ([REQ-025](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-025), `res/xml/backup_rules.xml`).
 */
internal const val DATABASE_FILE = "abendkasse.db"

/**
 * The step from each older version of the database to the next. Every new version adds one, and
 * `AbendkasseDatabaseMigrationTest` opens a database of every older version through them
 * ([ADR-0002](https://github.com/thomaswening/abendkasse/blob/main/docs/adr/0002-native-android-app-structure-and-build.md), Consequences).
 * Version 1 is the first, so there is none yet.
 */
internal val MIGRATIONS: List<Migration> = emptyList()

/**
 * abendkasse's database: invoices, issued numbers, venues and clients
 * ([ADR-0002](https://github.com/thomaswening/abendkasse/blob/main/docs/adr/0002-native-android-app-structure-and-build.md), point 3).
 * Each version's tables are written to `app/schemas` and committed.
 */
@Database(
    entities = [ClientRow::class, VenueRow::class, IssuedNumberRow::class, InvoiceRow::class],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Converters::class)
internal abstract class AbendkasseDatabase : RoomDatabase() {
    abstract fun clients(): ClientDao

    abstract fun venues(): VenueDao

    abstract fun invoices(): InvoiceDao

    abstract fun storedData(): StoredDataDao

    companion object {
        /**
         * The database in the app's own storage, in [fileName]. A version Room has no migration for fails to open,
         * rather than losing the record of issued numbers
         * ([REQ-012](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-012)).
         */
        fun open(context: Context, fileName: String = DATABASE_FILE): AbendkasseDatabase =
            Room.databaseBuilder(context, AbendkasseDatabase::class.java, fileName)
                .addMigrations(*MIGRATIONS.toTypedArray())
                // Every change lands in the database file itself, not in a separate log file, so the one file the
                // backup keeps holds all of it ([REQ-025](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-025)).
                .setJournalMode(RoomDatabase.JournalMode.TRUNCATE)
                .build()
    }
}
