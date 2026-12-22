package id.projectLatihan.skdmaster.data.db

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class RoomSchemaAndMigrationTest {

    private fun schemaFile(version: Int): File {
        val candidates = listOf(
            File("schemas/id.projectLatihan.skdmaster.data.db.SkdDatabase/$version.json"),
            File("app/schemas/id.projectLatihan.skdmaster.data.db.SkdDatabase/$version.json"),
        )
        return candidates.firstOrNull { it.exists() }
            ?: error("Room schema $version.json not found from ${File(".").absolutePath}")
    }

    @Test
    fun exportedSchemasV1ToV5MatchMigrations() {
        val v1Json = Json.parseToJsonElement(schemaFile(1).readText()).jsonObject
        val v2Json = Json.parseToJsonElement(schemaFile(2).readText()).jsonObject
        val v3Json = Json.parseToJsonElement(schemaFile(3).readText()).jsonObject
        val v4Json = Json.parseToJsonElement(schemaFile(4).readText()).jsonObject
        val v5Json = Json.parseToJsonElement(schemaFile(5).readText()).jsonObject

        val v1Tables = v1Json["database"]!!.jsonObject["entities"]!!.jsonArray
            .map { it.jsonObject["tableName"]!!.jsonPrimitive.content }
            .toSet()
        val v2Entities = v2Json["database"]!!.jsonObject["entities"]!!.jsonArray
        val v2Tables = v2Entities
            .map { it.jsonObject["tableName"]!!.jsonPrimitive.content }
            .toSet()
        val v3Entities = v3Json["database"]!!.jsonObject["entities"]!!.jsonArray
        val v3Tables = v3Entities
            .map { it.jsonObject["tableName"]!!.jsonPrimitive.content }
            .toSet()
        val v4Entities = v4Json["database"]!!.jsonObject["entities"]!!.jsonArray
        val v4Tables = v4Entities
            .map { it.jsonObject["tableName"]!!.jsonPrimitive.content }
            .toSet()
        val v5Entities = v5Json["database"]!!.jsonObject["entities"]!!.jsonArray

        assertEquals(setOf("import_reports"), v2Tables - v1Tables)
        assertEquals(setOf("reported_variations"), v4Tables - v3Tables)
        assertTrue(SkdMigrations.MIGRATION_1_2.startVersion == 1 && SkdMigrations.MIGRATION_1_2.endVersion == 2)
        assertTrue(SkdMigrations.MIGRATION_2_3.startVersion == 2 && SkdMigrations.MIGRATION_2_3.endVersion == 3)
        assertTrue(SkdMigrations.MIGRATION_3_4.startVersion == 3 && SkdMigrations.MIGRATION_3_4.endVersion == 4)
        assertTrue(SkdMigrations.MIGRATION_4_5.startVersion == 4 && SkdMigrations.MIGRATION_4_5.endVersion == 5)

        val importReportsEntity = v2Entities.first {
            it.jsonObject["tableName"]!!.jsonPrimitive.content == "import_reports"
        }.jsonObject
        val columns = importReportsEntity["fields"]!!.jsonArray
            .map { it.jsonObject["columnName"]!!.jsonPrimitive.content }
        for (col in columns) {
            assertTrue(
                "MIGRATION_1_2 SQL missing column `$col`",
                SkdMigrations.CREATE_IMPORT_REPORTS_SQL.contains("`$col`"),
            )
        }

        // Verify v2 -> v3 added `packId` column on `attempts`
        val v2AttemptCols = v2Entities.first {
            it.jsonObject["tableName"]!!.jsonPrimitive.content == "attempts"
        }.jsonObject["fields"]!!.jsonArray.map { it.jsonObject["columnName"]!!.jsonPrimitive.content }.toSet()
        val v3AttemptCols = v3Entities.first {
            it.jsonObject["tableName"]!!.jsonPrimitive.content == "attempts"
        }.jsonObject["fields"]!!.jsonArray.map { it.jsonObject["columnName"]!!.jsonPrimitive.content }.toSet()

        assertEquals(setOf("packId"), v3AttemptCols - v2AttemptCols)
        assertTrue(SkdMigrations.ADD_ATTEMPTS_PACK_ID_SQL.contains("`packId`"))

        // Verify v3 -> v4 created `reported_variations` with all schema columns
        val reportedVarEntity = v4Entities.first {
            it.jsonObject["tableName"]!!.jsonPrimitive.content == "reported_variations"
        }.jsonObject
        val rvCols = reportedVarEntity["fields"]!!.jsonArray
            .map { it.jsonObject["columnName"]!!.jsonPrimitive.content }
        for (col in rvCols) {
            assertTrue(
                "MIGRATION_3_4 SQL missing column `$col`",
                SkdMigrations.CREATE_REPORTED_VARIATIONS_SQL.contains("`$col`"),
            )
        }

        // Verify v4 -> v5 added category, subCategory, maxScore on attempt_items
        val v4ItemCols = v4Entities.first {
            it.jsonObject["tableName"]!!.jsonPrimitive.content == "attempt_items"
        }.jsonObject["fields"]!!.jsonArray.map { it.jsonObject["columnName"]!!.jsonPrimitive.content }.toSet()
        val v5ItemCols = v5Entities.first {
            it.jsonObject["tableName"]!!.jsonPrimitive.content == "attempt_items"
        }.jsonObject["fields"]!!.jsonArray.map { it.jsonObject["columnName"]!!.jsonPrimitive.content }.toSet()
        assertEquals(setOf("category", "subCategory", "maxScore"), v5ItemCols - v4ItemCols)
        assertTrue(SkdMigrations.ADD_ATTEMPT_ITEMS_CATEGORY_SQL.contains("`category`"))
        assertTrue(SkdMigrations.ADD_ATTEMPT_ITEMS_SUBCATEGORY_SQL.contains("`subCategory`"))
        assertTrue(SkdMigrations.ADD_ATTEMPT_ITEMS_MAXSCORE_SQL.contains("`maxScore`"))
    }
}
