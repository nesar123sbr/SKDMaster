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

    const val ADD_QUESTIONS_FAMILY_ID_SQL =
        "ALTER TABLE `questions` ADD COLUMN `familyId` TEXT NOT NULL DEFAULT ''"
    const val ADD_QUESTIONS_CONCEPT_ID_SQL =
        "ALTER TABLE `questions` ADD COLUMN `conceptId` TEXT NOT NULL DEFAULT ''"
    const val ADD_QUESTIONS_SEALED_SQL =
        "ALTER TABLE `questions` ADD COLUMN `sealedForTryOut` INTEGER NOT NULL DEFAULT 0"
    const val ADD_QUESTIONS_VERIFICATION_SQL =
        "ALTER TABLE `questions` ADD COLUMN `verificationLevel` TEXT NOT NULL DEFAULT 'UNVERIFIED'"
    const val CREATE_QUESTIONS_FAMILY_INDEX_SQL =
        "CREATE INDEX IF NOT EXISTS `index_questions_familyId` ON `questions` (`familyId`)"
    const val CREATE_QUESTIONS_CONCEPT_INDEX_SQL =
        "CREATE INDEX IF NOT EXISTS `index_questions_conceptId` ON `questions` (`conceptId`)"

    const val ADD_ATTEMPT_ITEMS_CONFIDENCE_SQL =
        "ALTER TABLE `attempt_items` ADD COLUMN `confidence` TEXT NOT NULL DEFAULT ''"
    const val ADD_ATTEMPT_ITEMS_ANSWER_ORDER_SQL =
        "ALTER TABLE `attempt_items` ADD COLUMN `answerOrderIndex` INTEGER NOT NULL DEFAULT -1"
    const val ADD_REPORTED_VARIATIONS_REASON_SQL =
        "ALTER TABLE `reported_variations` ADD COLUMN `reason` TEXT NOT NULL DEFAULT ''"

    const val CREATE_EXPOSURE_LEDGER_SQL = """
        CREATE TABLE IF NOT EXISTS `exposure_ledger` (
            `exposureKey` TEXT NOT NULL,
            `questionId` TEXT NOT NULL,
            `familyId` TEXT NOT NULL,
            `conceptId` TEXT NOT NULL,
            `kind` TEXT NOT NULL,
            `subCategory` TEXT NOT NULL,
            `displayedAt` INTEGER NOT NULL,
            `attemptId` TEXT NOT NULL,
            `mode` TEXT NOT NULL,
            PRIMARY KEY(`exposureKey`)
        )
    """
    const val CREATE_EXPOSURE_SUB_INDEX_SQL =
        "CREATE INDEX IF NOT EXISTS `index_exposure_ledger_subCategory` ON `exposure_ledger` (`subCategory`)"
    const val CREATE_EXPOSURE_FAMILY_INDEX_SQL =
        "CREATE INDEX IF NOT EXISTS `index_exposure_ledger_familyId` ON `exposure_ledger` (`familyId`)"
    const val CREATE_EXPOSURE_CONCEPT_INDEX_SQL =
        "CREATE INDEX IF NOT EXISTS `index_exposure_ledger_conceptId` ON `exposure_ledger` (`conceptId`)"

    const val CREATE_MISTAKE_ENTRIES_SQL = """
        CREATE TABLE IF NOT EXISTS `mistake_entries` (
            `attemptItemId` TEXT NOT NULL,
            `questionId` TEXT NOT NULL,
            `subCategory` TEXT NOT NULL,
            `conceptId` TEXT NOT NULL,
            `cause` TEXT NOT NULL,
            `createdAt` INTEGER NOT NULL,
            `resolved` INTEGER NOT NULL DEFAULT 0,
            PRIMARY KEY(`attemptItemId`)
        )
    """
    const val CREATE_MISTAKE_SUB_INDEX_SQL =
        "CREATE INDEX IF NOT EXISTS `index_mistake_entries_subCategory` ON `mistake_entries` (`subCategory`)"
    const val CREATE_MISTAKE_CONCEPT_INDEX_SQL =
        "CREATE INDEX IF NOT EXISTS `index_mistake_entries_conceptId` ON `mistake_entries` (`conceptId`)"
    const val CREATE_MISTAKE_RESOLVED_INDEX_SQL =
        "CREATE INDEX IF NOT EXISTS `index_mistake_entries_resolved` ON `mistake_entries` (`resolved`)"

    val MIGRATION_6_7: Migration = object : Migration(6, 7) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(ADD_QUESTIONS_FAMILY_ID_SQL)
            db.execSQL(ADD_QUESTIONS_CONCEPT_ID_SQL)
            db.execSQL(ADD_QUESTIONS_SEALED_SQL)
            db.execSQL(ADD_QUESTIONS_VERIFICATION_SQL)
            db.execSQL(CREATE_QUESTIONS_FAMILY_INDEX_SQL)
            db.execSQL(CREATE_QUESTIONS_CONCEPT_INDEX_SQL)

            db.execSQL(ADD_ATTEMPT_ITEMS_CONFIDENCE_SQL)
            db.execSQL(ADD_ATTEMPT_ITEMS_ANSWER_ORDER_SQL)
            db.execSQL(ADD_REPORTED_VARIATIONS_REASON_SQL)

            db.execSQL(CREATE_EXPOSURE_LEDGER_SQL)
            db.execSQL(CREATE_EXPOSURE_SUB_INDEX_SQL)
            db.execSQL(CREATE_EXPOSURE_FAMILY_INDEX_SQL)
            db.execSQL(CREATE_EXPOSURE_CONCEPT_INDEX_SQL)

            db.execSQL(CREATE_MISTAKE_ENTRIES_SQL)
            db.execSQL(CREATE_MISTAKE_SUB_INDEX_SQL)
            db.execSQL(CREATE_MISTAKE_CONCEPT_INDEX_SQL)
            db.execSQL(CREATE_MISTAKE_RESOLVED_INDEX_SQL)

            // Backfill exposure_ledger from question_deck_seen (static questions previously shown)
            db.execSQL(
                "INSERT OR IGNORE INTO `exposure_ledger` " +
                    "(`exposureKey`, `questionId`, `familyId`, `conceptId`, `kind`, `subCategory`, `displayedAt`, `attemptId`, `mode`) " +
                    "SELECT 'STATIC:' || `questionId`, `questionId`, `questionId`, `subCategory`, 'STATIC', `subCategory`, `seenAt`, 'legacy-deck', 'LEGACY' " +
                    "FROM `question_deck_seen`",
            )
            // Backfill exposure_ledger from seen_variations (dynamic variations previously shown)
            db.execSQL(
                "INSERT OR IGNORE INTO `exposure_ledger` " +
                    "(`exposureKey`, `questionId`, `familyId`, `conceptId`, `kind`, `subCategory`, `displayedAt`, `attemptId`, `mode`) " +
                    "SELECT 'VAR:' || `fingerprint`, `questionId`, `questionId`, `subCategory`, 'GENERATOR', `subCategory`, `lastSeenAt`, 'legacy-var', 'LEGACY' " +
                    "FROM `seen_variations`",
            )
            // Backfill exposure_ledger from answered STATIC attempt_items (never block whole GENERATOR/TEMPLATE IDs!)
            db.execSQL(
                "INSERT OR IGNORE INTO `exposure_ledger` " +
                    "(`exposureKey`, `questionId`, `familyId`, `conceptId`, `kind`, `subCategory`, `displayedAt`, `attemptId`, `mode`) " +
                    "SELECT 'STATIC:' || ai.`questionId`, ai.`questionId`, ai.`questionId`, ai.`subCategory`, 'STATIC', ai.`subCategory`, " +
                    "COALESCE(ai.`answeredAt`, a.`startedAt`), ai.`attemptId`, a.`mode` " +
                    "FROM `attempt_items` ai " +
                    "INNER JOIN `attempts` a ON a.`id` = ai.`attemptId` " +
                    "INNER JOIN `questions` q ON q.`id` = ai.`questionId` " +
                    "WHERE q.`kind` = 'STATIC' AND (ai.`selectedOptionId` IS NOT NULL OR a.`status` = 'COMPLETED')",
            )
        }
    }

    val ALL: Array<Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)
}
