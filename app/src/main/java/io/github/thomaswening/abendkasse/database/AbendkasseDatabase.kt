package io.github.thomaswening.abendkasse.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * The file name of the database in the app's own storage, which Android's backup includes by this name
 * ([REQ-025](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-025), `res/xml/backup_rules.xml`).
 */
internal const val DATABASE_FILE = "abendkasse.db"

/**
 * Version 2 adds the invoice drafts ([REQ-051](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-051));
 * nothing stored before changes.
 */
private val ADD_DRAFTS = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS `drafts` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
               `editedAtMillis` INTEGER NOT NULL, `venueId` INTEGER, `venueName` TEXT NOT NULL, `venueCity` TEXT NOT NULL,
               `clientId` INTEGER, `eventName` TEXT NOT NULL, `gigDate` TEXT NOT NULL, `isGigDatePicked` INTEGER NOT NULL,
               `start` TEXT, `end` TEXT, `editedItemLine` TEXT, `editedItemLineBasis` TEXT, `pickedInvoiceDate` TEXT,
               `typedNumber` TEXT, `client_name` TEXT NOT NULL, `client_street` TEXT NOT NULL,
               `client_postalCode` TEXT NOT NULL, `client_city` TEXT NOT NULL, `fee_kind` TEXT NOT NULL,
               `fee_flatText` TEXT NOT NULL, `fee_rateText` TEXT NOT NULL, `fee_isKeepingRate` INTEGER NOT NULL,
               `fee_prefilledRateCents` INTEGER,
               FOREIGN KEY(`venueId`) REFERENCES `venues`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL,
               FOREIGN KEY(`clientId`) REFERENCES `clients`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL)""",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_drafts_venueId` ON `drafts` (`venueId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_drafts_clientId` ON `drafts` (`clientId`)")
    }
}

/**
 * Version 3 adds the part of the form a draft was left in and the notes confirmed in it
 * ([REQ-052](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-052), [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016)).
 * A draft of version 2, whose form had one screen, opens at part 1 with no note confirmed.
 */
private val ADD_FORM_PART = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `drafts` ADD COLUMN `part` TEXT NOT NULL DEFAULT 'GIG'")
        db.execSQL("ALTER TABLE `drafts` ADD COLUMN `confirmedNotes` TEXT NOT NULL DEFAULT '[]'")
    }
}

/**
 * Version 4 adds the client's email address to a draft ([REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023))
 * and what the venue's last invoice pre-filled in it ([REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015)).
 * Everything entered in a draft of version 3 counts as typed, except a venue's own rate, which version 2 already kept.
 */
private val ADD_EMAIL_AND_PREFILLED_VALUES = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `drafts` ADD COLUMN `clientEmail` TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE `drafts` ADD COLUMN `prefilledEventName` TEXT")
        db.execSQL("ALTER TABLE `drafts` ADD COLUMN `prefilledStart` TEXT")
        db.execSQL("ALTER TABLE `drafts` ADD COLUMN `prefilledEnd` TEXT")
        db.execSQL("ALTER TABLE `drafts` ADD COLUMN `fee_prefilledFlatCents` INTEGER")
        db.execSQL("ALTER TABLE `drafts` ADD COLUMN `fee_isTypedBeforeVenue` INTEGER NOT NULL DEFAULT 0")
    }
}

/**
 * Version 5 adds to a draft whether its email address was entered for this invoice alone and whether the client keeps it
 * ([REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023)). In a draft of version 4, the
 * email goes to the client's own address.
 */
private val ADD_OWN_RECIPIENT = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `drafts` ADD COLUMN `isOwnRecipient` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `drafts` ADD COLUMN `isKeepingRecipient` INTEGER NOT NULL DEFAULT 0")
    }
}

/**
 * Version 6 takes the recipient of its own and its tick from a draft again: an invoice never changes a stored client
 * ([REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011)). A draft that had one goes to the client's stored address
 * ([REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023)). The table is copied, because Android 10 to 13 cannot drop a column.
 */
private val DROP_OWN_RECIPIENT = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS `drafts_new` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
               `editedAtMillis` INTEGER NOT NULL, `venueId` INTEGER, `venueName` TEXT NOT NULL,
               `venueCity` TEXT NOT NULL, `clientId` INTEGER, `eventName` TEXT NOT NULL, `gigDate` TEXT
               NOT NULL, `isGigDatePicked` INTEGER NOT NULL, `start` TEXT, `end` TEXT, `editedItemLine`
               TEXT, `editedItemLineBasis` TEXT, `pickedInvoiceDate` TEXT, `typedNumber` TEXT, `part`
               TEXT NOT NULL DEFAULT 'GIG', `confirmedNotes` TEXT NOT NULL DEFAULT '[]', `clientEmail`
               TEXT NOT NULL DEFAULT '', `prefilledEventName` TEXT, `prefilledStart` TEXT, `prefilledEnd`
               TEXT, `client_name` TEXT NOT NULL, `client_street` TEXT NOT NULL, `client_postalCode` TEXT
               NOT NULL, `client_city` TEXT NOT NULL, `fee_kind` TEXT NOT NULL, `fee_flatText` TEXT NOT
               NULL, `fee_rateText` TEXT NOT NULL, `fee_isKeepingRate` INTEGER NOT NULL,
               `fee_prefilledRateCents` INTEGER, `fee_prefilledFlatCents` INTEGER,
               `fee_isTypedBeforeVenue` INTEGER NOT NULL DEFAULT 0, FOREIGN KEY(`venueId`) REFERENCES
               `venues`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL , FOREIGN KEY(`clientId`) REFERENCES
               `clients`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )""",
        )
        db.execSQL(
            """INSERT INTO `drafts_new` (`id`, `editedAtMillis`, `venueId`, `venueName`, `venueCity`, `clientId`, `eventName`,
               `gigDate`, `isGigDatePicked`, `start`, `end`, `editedItemLine`, `editedItemLineBasis`,
               `pickedInvoiceDate`, `typedNumber`, `part`, `confirmedNotes`, `prefilledEventName`,
               `prefilledStart`, `prefilledEnd`, `client_name`, `client_street`, `client_postalCode`,
               `client_city`, `fee_kind`, `fee_flatText`, `fee_rateText`, `fee_isKeepingRate`,
               `fee_prefilledRateCents`, `fee_prefilledFlatCents`, `fee_isTypedBeforeVenue`, `clientEmail`)
               SELECT `id`, `editedAtMillis`, `venueId`, `venueName`, `venueCity`, `clientId`, `eventName`,
               `gigDate`, `isGigDatePicked`, `start`, `end`, `editedItemLine`, `editedItemLineBasis`,
               `pickedInvoiceDate`, `typedNumber`, `part`, `confirmedNotes`, `prefilledEventName`,
               `prefilledStart`, `prefilledEnd`, `client_name`, `client_street`, `client_postalCode`,
               `client_city`, `fee_kind`, `fee_flatText`, `fee_rateText`, `fee_isKeepingRate`,
               `fee_prefilledRateCents`, `fee_prefilledFlatCents`, `fee_isTypedBeforeVenue`,
               CASE WHEN `isOwnRecipient` = 1
                 THEN COALESCE((SELECT `email` FROM `clients` WHERE `clients`.`id` = `drafts`.`clientId`), `clientEmail`)
                 ELSE `clientEmail` END
               FROM `drafts`""",
        )
        db.execSQL("DROP TABLE `drafts`")
        db.execSQL("ALTER TABLE `drafts_new` RENAME TO `drafts`")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_drafts_venueId` ON `drafts` (`venueId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_drafts_clientId` ON `drafts` (`clientId`)")
    }
}

/**
 * Version 7 takes the client and the hourly rate from the venues: both are facts of an invoice
 * ([REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011), [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015)).
 * Each invoice is linked to its client instead: the stored one with the name and address on the invoice, the venue's
 * own if several have them. If none has, it is the venue's client, so that no venue loses its client. Nothing an invoice
 * shows changes. The client of a draft for a known venue counts as pre-filled, because the form filled it in.
 */
private val LINK_CLIENT_TO_INVOICES = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """ALTER TABLE `invoices` ADD COLUMN `clientId` INTEGER
               REFERENCES `clients`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL""",
        )
        db.execSQL(
            """UPDATE `invoices` SET `clientId` = COALESCE(
                 (SELECT `clients`.`id` FROM `clients`
                  LEFT JOIN `venues` ON `venues`.`clientId` = `clients`.`id` AND `venues`.`id` = `invoices`.`venueId`
                  WHERE `clients`.`name` = `client_name` AND `clients`.`street` = `client_street`
                    AND `clients`.`postalCode` = `client_postalCode` AND `clients`.`city` = `client_city`
                  ORDER BY `venues`.`id` IS NULL, `clients`.`id`
                  LIMIT 1),
                 (SELECT `venues`.`clientId` FROM `venues` WHERE `venues`.`id` = `invoices`.`venueId`))""",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_invoices_clientId` ON `invoices` (`clientId`)")
        dropClientAndRateOfVenues(db)
        dropKeptRateOfDrafts(db)
    }

    /** Copies the table, because Android 10 to 13 cannot drop a column. */
    private fun dropClientAndRateOfVenues(db: SupportSQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS `venues_new` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
               `name` TEXT NOT NULL, `city` TEXT NOT NULL)""",
        )
        db.execSQL("INSERT INTO `venues_new` (`id`, `name`, `city`) SELECT `id`, `name`, `city` FROM `venues`")
        db.execSQL("DROP TABLE `venues`")
        db.execSQL("ALTER TABLE `venues_new` RENAME TO `venues`")
    }

    private fun dropKeptRateOfDrafts(db: SupportSQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS `drafts_new` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
               `editedAtMillis` INTEGER NOT NULL, `venueId` INTEGER, `venueName` TEXT NOT NULL, `venueCity` TEXT
               NOT NULL, `clientId` INTEGER, `eventName` TEXT NOT NULL, `gigDate` TEXT NOT NULL, `isGigDatePicked`
               INTEGER NOT NULL, `start` TEXT, `end` TEXT, `editedItemLine` TEXT, `editedItemLineBasis` TEXT,
               `pickedInvoiceDate` TEXT, `typedNumber` TEXT, `part` TEXT NOT NULL DEFAULT 'GIG', `confirmedNotes`
               TEXT NOT NULL DEFAULT '[]', `clientEmail` TEXT NOT NULL DEFAULT '', `prefilledEventName` TEXT,
               `prefilledStart` TEXT, `prefilledEnd` TEXT, `prefilledClientId` INTEGER, `client_name` TEXT NOT
               NULL, `client_street` TEXT NOT NULL, `client_postalCode` TEXT NOT NULL, `client_city` TEXT NOT NULL,
               `fee_kind` TEXT NOT NULL, `fee_flatText` TEXT NOT NULL, `fee_rateText` TEXT NOT NULL,
               `fee_prefilledRateCents` INTEGER, `fee_prefilledFlatCents` INTEGER, `fee_prefilledGigDate` TEXT,
               `fee_prefilledEventName` TEXT, `fee_prefilledVenueName` TEXT, `fee_isTypedBeforeVenue` INTEGER NOT
               NULL DEFAULT 0, FOREIGN KEY(`venueId`) REFERENCES `venues`(`id`) ON UPDATE NO ACTION ON DELETE SET
               NULL , FOREIGN KEY(`clientId`) REFERENCES `clients`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )""",
        )
        db.execSQL(
            """INSERT INTO `drafts_new` (`id`, `editedAtMillis`, `venueId`, `venueName`, `venueCity`, `clientId`, `eventName`, `gigDate`,
               `isGigDatePicked`, `start`, `end`, `editedItemLine`, `editedItemLineBasis`, `pickedInvoiceDate`,
               `typedNumber`, `part`, `confirmedNotes`, `clientEmail`, `prefilledEventName`, `prefilledStart`,
               `prefilledEnd`, `client_name`, `client_street`, `client_postalCode`, `client_city`, `fee_kind`,
               `fee_flatText`, `fee_rateText`, `fee_prefilledRateCents`, `fee_prefilledFlatCents`,
               `fee_isTypedBeforeVenue`, `prefilledClientId`)
               SELECT `id`, `editedAtMillis`, `venueId`, `venueName`, `venueCity`, `clientId`, `eventName`, `gigDate`,
               `isGigDatePicked`, `start`, `end`, `editedItemLine`, `editedItemLineBasis`, `pickedInvoiceDate`,
               `typedNumber`, `part`, `confirmedNotes`, `clientEmail`, `prefilledEventName`, `prefilledStart`,
               `prefilledEnd`, `client_name`, `client_street`, `client_postalCode`, `client_city`, `fee_kind`,
               `fee_flatText`, `fee_rateText`, `fee_prefilledRateCents`, `fee_prefilledFlatCents`,
               `fee_isTypedBeforeVenue`,
               CASE WHEN `venueId` IS NOT NULL THEN `clientId` END
               FROM `drafts`""",
        )
        db.execSQL("DROP TABLE `drafts`")
        db.execSQL("ALTER TABLE `drafts_new` RENAME TO `drafts`")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_drafts_venueId` ON `drafts` (`venueId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_drafts_clientId` ON `drafts` (`clientId`)")
    }
}

/**
 * Version 8 adds the corrections: which invoice an invoice replaces and by which number it was replaced, and which one a
 * draft corrects ([REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039)). Nothing stored before was
 * a correction, so every new column stays empty.
 */
private val ADD_CORRECTIONS = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `invoices` ADD COLUMN `replaces_year` INTEGER")
        db.execSQL("ALTER TABLE `invoices` ADD COLUMN `replaces_sequence` INTEGER")
        db.execSQL("ALTER TABLE `invoices` ADD COLUMN `replaces_invoiceDate` TEXT")
        db.execSQL("ALTER TABLE `invoices` ADD COLUMN `replacedBy_year` INTEGER")
        db.execSQL("ALTER TABLE `invoices` ADD COLUMN `replacedBy_sequence` INTEGER")
        db.execSQL("ALTER TABLE `drafts` ADD COLUMN `correction_year` INTEGER")
        db.execSQL("ALTER TABLE `drafts` ADD COLUMN `correction_sequence` INTEGER")
        db.execSQL("ALTER TABLE `drafts` ADD COLUMN `correction_keepsNumber` INTEGER")
        db.execSQL("ALTER TABLE `drafts` ADD COLUMN `correction_isAlreadySent` INTEGER")
    }
}

/**
 * The step from each older version of the database to the next. Every new version adds one, and
 * `AbendkasseDatabaseTest` opens a database of every older version through them
 * ([ADR-0002](https://github.com/thomaswening/abendkasse/blob/main/docs/adr/0002-native-android-app-structure-and-build.md), Consequences).
 */
internal val MIGRATIONS: List<Migration> = listOf(
    ADD_DRAFTS,
    ADD_FORM_PART,
    ADD_EMAIL_AND_PREFILLED_VALUES,
    ADD_OWN_RECIPIENT,
    DROP_OWN_RECIPIENT,
    LINK_CLIENT_TO_INVOICES,
    ADD_CORRECTIONS,
)

/**
 * abendkasse's database: invoices, issued numbers, venues, clients and invoice drafts
 * ([ADR-0002](https://github.com/thomaswening/abendkasse/blob/main/docs/adr/0002-native-android-app-structure-and-build.md), point 3).
 * Each version's tables are written to `app/schemas` and committed.
 */
@Database(
    entities = [ClientRow::class, VenueRow::class, IssuedNumberRow::class, InvoiceRow::class, DraftRow::class],
    version = 8,
    exportSchema = true,
)
@TypeConverters(Converters::class)
internal abstract class AbendkasseDatabase : RoomDatabase() {
    abstract fun clients(): ClientDao

    abstract fun venues(): VenueDao

    abstract fun invoices(): InvoiceDao

    abstract fun drafts(): DraftDao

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
