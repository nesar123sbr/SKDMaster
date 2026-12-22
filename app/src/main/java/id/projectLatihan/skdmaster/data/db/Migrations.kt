package id.projectLatihan.skdmaster.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object SkdMigrations {
    const val CREATE_IMPORT_REPORTS_SQL = """
        CREATE TABLE IF NOT EXISTS `import_reports` (
            `id` TEXT NOT NULL,
            `packId` TEXT NOT NULL,
            `packTitle` TEXT NOT NULL,
            `source` TEXT NOT NULL,
            `importedAt` INTEGER NOT NULL,
            `totalRead` INTEGER NOT NULL,
            `insertedCount` INTEGER NOT NULL,
            `updatedCount` INTEGER NOT NULL,
            `unchangedCount` INTEGER NOT NULL,
            `skippedCount` INTEGER NOT NULL,
            `warningCount` INTEGER NOT NULL,
            `issuesJson` TEXT NOT NULL,
            PRIMARY KEY(`id`)
        )
    """

    const val CREATE_IMPORT_REPORTS_INDEX_SQL =
        "CREATE INDEX IF NOT EXISTS `index_import_reports_importedAt` ON `import_reports` (`importedAt`)"

    const val ADD_ATTEMPTS_PACK_ID_SQL =
        "ALTER TABLE `attempts` ADD COLUMN `packId` TEXT DEFAULT NULL"

    const val CREATE_REPORTED_VARIATIONS_SQL = """
        CREATE TABLE IF NOT EXISTS `reported_variations` (
            `fingerprint` TEXT NOT NULL,
            `questionId` TEXT NOT NULL,
            `kind` TEXT NOT NULL,
            `subCategory` TEXT NOT NULL,
            `snapshotJson` TEXT NOT NULL,
            `reportedAt` INTEGER NOT NULL,
            PRIMARY KEY(`fingerprint`)
        )
    """

    const val CREATE_REPORTED_VARIATIONS_QID_INDEX_SQL =
        "CREATE INDEX IF NOT EXISTS `index_reported_variations_questionId` ON `reported_variations` (`questionId`)"

    const val CREATE_REPORTED_VARIATIONS_TIME_INDEX_SQL =
        "CREATE INDEX IF NOT EXISTS `index_reported_variations_reportedAt` ON `reported_variations` (`reportedAt`)"

    val MIGRATION_1_2: Migration = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(CREATE_IMPORT_REPORTS_SQL)
            db.execSQL(CREATE_IMPORT_REPORTS_INDEX_SQL)
        }
    }

    val MIGRATION_2_3: Migration = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(ADD_ATTEMPTS_PACK_ID_SQL)
        }
    }

    val MIGRATION_3_4: Migration = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(CREATE_REPORTED_VARIATIONS_SQL)
            db.execSQL(CREATE_REPORTED_VARIATIONS_QID_INDEX_SQL)
            db.execSQL(CREATE_REPORTED_VARIATIONS_TIME_INDEX_SQL)
        }
    }

    val ALL: Array<Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
}
