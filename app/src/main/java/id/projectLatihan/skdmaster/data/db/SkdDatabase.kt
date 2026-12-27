package id.projectLatihan.skdmaster.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        QuestionEntity::class,
        PackEntity::class,
        LessonEntity::class,
        LessonProgressEntity::class,
        AttemptEntity::class,
        AttemptItemEntity::class,
        BookmarkEntity::class,
        QuestionStatEntity::class,
        ImportReportEntity::class,
        ReportedVariationEntity::class,
        QuestionDeckSeenEntity::class,
        SeenVariationEntity::class,
        ExposureLedgerEntity::class,
        MistakeEntryEntity::class,
    ],
    version = 7,
    exportSchema = true,
)
abstract class SkdDatabase : RoomDatabase() {
    abstract fun questionDao(): QuestionDao
    abstract fun packDao(): PackDao
    abstract fun attemptDao(): AttemptDao
    abstract fun questionStatDao(): QuestionStatDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun lessonDao(): LessonDao
    abstract fun importReportDao(): ImportReportDao
    abstract fun reportedVariationDao(): ReportedVariationDao
    abstract fun statsDao(): StatsDao
    abstract fun questionMemoryDao(): QuestionMemoryDao
    abstract fun exposureLedgerDao(): ExposureLedgerDao
    abstract fun mistakeEntryDao(): MistakeEntryDao

    companion object {
        const val DB_NAME = "skd_master.db"
    }
}
