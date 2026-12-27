package id.projectLatihan.skdmaster.data.db

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RoomMigrationInstrumentedTest {

    @get:Rule
    val helper: MigrationTestHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        SkdDatabase::class.java,
    )

    @Test
    fun migrate1To2PreservesExistingDataAndCreatesImportReports() {
        helper.createDatabase(TEST_DB, 1).apply {
            execSQL(
                "INSERT INTO packs (packId, title, version, source, questionCount, importedAt, active) " +
                    "VALUES ('p1', 'Test Pack', 1, 'ASSET', 10, 1000, 1)",
            )
            execSQL(
                "INSERT INTO questions (id, packId, kind, category, subCategory, tagsJson, difficulty, payloadJson, contentHash, reviewed, active, reportedWrong) " +
                    "VALUES ('q1', 'p1', 'STATIC', 'TWK', 'NASIONALISME', '[]', 2, '{}', 'h1', 0, 1, 0)",
            )
            execSQL(
                "INSERT INTO questions (id, packId, kind, category, subCategory, tagsJson, difficulty, payloadJson, contentHash, reviewed, active, reportedWrong) " +
                    "VALUES ('g1', 'p1', 'GENERATOR', 'TIU', 'BERHITUNG', '[]', 2, '{}', 'h2', 0, 1, 0)",
            )
            execSQL(
                "INSERT INTO attempts (id, mode, title, startedAt, endsAtEpochMs, finishedAt, status, profile, thresholdsJson, scoreTwk, scoreTiu, scoreTkp, total, passed, currentPosition) " +
                    "VALUES ('a1', 'PRACTICE_TOPIC', 'Tes', 1000, NULL, 2000, 'COMPLETED', 'UMUM', '{}', 5, 0, 0, 5, 0, 0)",
            )
            execSQL(
                "INSERT INTO attempt_items (id, attemptId, position, questionId, seed, resolvedJson, selectedOptionId, scoreEarned, flagged, timeSpentMs, answeredAt) " +
                    "VALUES ('a1#0', 'a1', 0, 'q1', 1, '{\"questionId\":\"q1\",\"kind\":\"STATIC\",\"category\":\"TWK\",\"subCategory\":\"NASIONALISME\",\"difficulty\":2,\"stem\":\"S\",\"options\":[{\"id\":\"a\",\"text\":\"A\",\"score\":5}],\"explanation\":\"E\"}', 'a', 5, 0, 5000, 2000)",
            )
            execSQL(
                "INSERT INTO attempt_items (id, attemptId, position, questionId, seed, resolvedJson, selectedOptionId, scoreEarned, flagged, timeSpentMs, answeredAt) " +
                    "VALUES ('a1#1', 'a1', 1, 'g1', 99, '{\"questionId\":\"g1\",\"kind\":\"GENERATOR\",\"category\":\"TIU\",\"subCategory\":\"BERHITUNG\",\"difficulty\":2,\"stem\":\"G\",\"options\":[{\"id\":\"a\",\"text\":\"A\",\"score\":5}],\"explanation\":\"E\"}', 'a', 5, 0, 3000, 2000)",
            )
            close()
        }

        val migrated = helper.runMigrationsAndValidate(
            TEST_DB,
            7,
            true,
            SkdMigrations.MIGRATION_1_2,
            SkdMigrations.MIGRATION_2_3,
            SkdMigrations.MIGRATION_3_4,
            SkdMigrations.MIGRATION_4_5,
            SkdMigrations.MIGRATION_5_6,
            SkdMigrations.MIGRATION_6_7,
        )
        migrated.query("SELECT packId FROM packs WHERE packId = 'p1'").use { cursor ->
            assert(cursor.moveToFirst())
            assert(cursor.getString(0) == "p1")
        }
        migrated.query("SELECT category, subCategory, maxScore FROM attempt_items WHERE id = 'a1#0'").use { cursor ->
            assert(cursor.moveToFirst())
            assert(cursor.getString(0) == "TWK")
            assert(cursor.getString(1) == "NASIONALISME")
            assert(cursor.getInt(2) == 5)
        }
        val ledgerKeys = mutableSetOf<String>()
        migrated.query("SELECT exposureKey FROM exposure_ledger").use { cursor ->
            while (cursor.moveToNext()) ledgerKeys.add(cursor.getString(0))
        }
        assert("STATIC:q1" in ledgerKeys) { "STATIC q1 must be backfilled into exposure_ledger, got $ledgerKeys" }
        assert("STATIC:g1" !in ledgerKeys) { "GENERATOR g1 must NOT be backfilled as STATIC:g1, got $ledgerKeys" }
        migrated.close()
    }

    companion object {
        private const val TEST_DB = "skd_migration_test.db"
    }
}
