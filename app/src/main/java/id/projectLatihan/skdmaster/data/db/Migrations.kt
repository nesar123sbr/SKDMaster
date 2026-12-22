package id.projectLatihan.skdmaster.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import id.projectLatihan.skdmaster.domain.scoring.StatsAggregator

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

    const val ADD_ATTEMPT_ITEMS_CATEGORY_SQL =
        "ALTER TABLE `attempt_items` ADD COLUMN `category` TEXT NOT NULL DEFAULT ''"

    const val ADD_ATTEMPT_ITEMS_SUBCATEGORY_SQL =
        "ALTER TABLE `attempt_items` ADD COLUMN `subCategory` TEXT NOT NULL DEFAULT ''"

    const val ADD_ATTEMPT_ITEMS_MAXSCORE_SQL =
        "ALTER TABLE `attempt_items` ADD COLUMN `maxScore` INTEGER NOT NULL DEFAULT 5"

    const val CREATE_ATTEMPT_ITEMS_CAT_INDEX_SQL =
        "CREATE INDEX IF NOT EXISTS `index_attempt_items_category_subCategory` ON `attempt_items` (`category`, `subCategory`)"

    const val ADD_QUESTION_STATS_REVIEW_STAGE_SQL =
        "ALTER TABLE `question_stats` ADD COLUMN `reviewStage` INTEGER NOT NULL DEFAULT -1"

    const val CREATE_QUESTION_DECK_SEEN_SQL = """
        CREATE TABLE IF NOT EXISTS `question_deck_seen` (
            `subCategory` TEXT NOT NULL,
            `questionId` TEXT NOT NULL,
            `seenAt` INTEGER NOT NULL,
            PRIMARY KEY(`subCategory`, `questionId`)
        )
    """

    const val CREATE_QUESTION_DECK_SEEN_INDEX_SQL =
        "CREATE INDEX IF NOT EXISTS `index_question_deck_seen_subCategory` ON `question_deck_seen` (`subCategory`)"

    const val CREATE_SEEN_VARIATIONS_SQL = """
        CREATE TABLE IF NOT EXISTS `seen_variations` (
            `fingerprint` TEXT NOT NULL,
            `questionId` TEXT NOT NULL,
            `subCategory` TEXT NOT NULL,
            `lastSessionSeq` INTEGER NOT NULL,
            `lastSeenAt` INTEGER NOT NULL,
            PRIMARY KEY(`fingerprint`)
        )
    """

    const val CREATE_SEEN_VARIATIONS_SUB_INDEX_SQL =
        "CREATE INDEX IF NOT EXISTS `index_seen_variations_subCategory` ON `seen_variations` (`subCategory`)"

    const val CREATE_SEEN_VARIATIONS_SEQ_INDEX_SQL =
        "CREATE INDEX IF NOT EXISTS `index_seen_variations_lastSessionSeq` ON `seen_variations` (`lastSessionSeq`)"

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

    val MIGRATION_4_5: Migration = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(ADD_ATTEMPT_ITEMS_CATEGORY_SQL)
            db.execSQL(ADD_ATTEMPT_ITEMS_SUBCATEGORY_SQL)
            db.execSQL(ADD_ATTEMPT_ITEMS_MAXSCORE_SQL)
            db.execSQL(CREATE_ATTEMPT_ITEMS_CAT_INDEX_SQL)
            // Backfill category, subCategory, and maxScore for any pre-existing attempt items
            val updates = mutableListOf<Array<Any>>()
            db.query("SELECT `id`, `resolvedJson` FROM `attempt_items`").use { cursor ->
                while (cursor.moveToNext()) {
                    val id = cursor.getString(0)
                    val resolvedJson = cursor.getString(1)
                    val meta = StatsAggregator.extractItemMetadataFromResolvedJson(resolvedJson)
                    if (meta != null) {
                        updates.add(arrayOf(meta.category, meta.subCategory, meta.maxScore, id))
                    }
                }
            }
            for (args in updates) {
                db.execSQL(
                    "UPDATE `attempt_items` SET `category` = ?, `subCategory` = ?, `maxScore` = ? WHERE `id` = ?",
                    args,
                )
            }
        }
    }

    val MIGRATION_5_6: Migration = object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(ADD_QUESTION_STATS_REVIEW_STAGE_SQL)
            db.execSQL(CREATE_QUESTION_DECK_SEEN_SQL)
            db.execSQL(CREATE_QUESTION_DECK_SEEN_INDEX_SQL)
            db.execSQL(CREATE_SEEN_VARIATIONS_SQL)
            db.execSQL(CREATE_SEEN_VARIATIONS_SUB_INDEX_SQL)
            db.execSQL(CREATE_SEEN_VARIATIONS_SEQ_INDEX_SQL)
        }
    }

    val ALL: Array<Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
}
