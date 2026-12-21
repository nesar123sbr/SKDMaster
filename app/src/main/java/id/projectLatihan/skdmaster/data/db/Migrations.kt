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

    val MIGRATION_1_2: Migration = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(CREATE_IMPORT_REPORTS_SQL)
            db.execSQL(CREATE_IMPORT_REPORTS_INDEX_SQL)
        }
    }

    val ALL: Array<Migration> = arrayOf(MIGRATION_1_2)
}
