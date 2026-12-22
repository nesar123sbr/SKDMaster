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
            close()
        }

        val migrated = helper.runMigrationsAndValidate(
            TEST_DB,
            4,
            true,
            SkdMigrations.MIGRATION_1_2,
            SkdMigrations.MIGRATION_2_3,
            SkdMigrations.MIGRATION_3_4,
        )
        migrated.query("SELECT packId FROM packs WHERE packId = 'p1'").use { cursor ->
            assert(cursor.moveToFirst())
            assert(cursor.getString(0) == "p1")
        }
        migrated.close()
    }

    companion object {
        private const val TEST_DB = "skd_migration_test.db"
    }
}
