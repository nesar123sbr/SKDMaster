package id.projectLatihan.skdmaster.data.db

import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicInteger

@RunWith(AndroidJUnit4::class)
class AttemptFinishConcurrencyTest {

    private lateinit var db: SkdDatabase

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, SkdDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun completeAttemptIfInProgressIsAtomicAcrossConcurrentCallers() = runBlocking {
        val dao = db.attemptDao()
        val statDao = db.questionStatDao()
        dao.insertAttempt(
            AttemptEntity(
                id = "lt-race",
                mode = "LIVE_TEST",
                title = "Race Test",
                startedAt = 1000L,
                endsAtEpochMs = 2000L,
                finishedAt = null,
                status = "IN_PROGRESS",
                profile = "UMUM",
                thresholdsJson = """{"profile":"UMUM","minTwk":65,"minTiu":80,"minTkp":166}""",
                scoreTwk = 0,
                scoreTiu = 0,
                scoreTkp = 0,
                total = 0,
                passed = false,
                currentPosition = 0,
            ),
        )
        dao.insertItems(
            listOf(
                AttemptItemEntity(
                    id = "lt-race#0",
                    attemptId = "lt-race",
                    position = 0,
                    questionId = "q-race-1",
                    seed = 1L,
                    resolvedJson = "{}",
                    selectedOptionId = "a",
                    scoreEarned = 5,
                    flagged = false,
                    timeSpentMs = 5000L,
                    answeredAt = 1500L,
                    category = "TWK",
                    subCategory = "NASIONALISME",
                    maxScore = 5,
                ),
            ),
        )

        val winners = AtomicInteger(0)
        val jobs = (0 until 8).map { idx ->
            async {
                db.withTransaction {
                    val updated = dao.completeAttemptIfInProgress(
                        attemptId = "lt-race",
                        status = "COMPLETED",
                        finishedAt = 2000L + idx,
                        scoreTwk = 5,
                        scoreTiu = 0,
                        scoreTkp = 0,
                        total = 5,
                        passed = false,
                    )
                    if (updated == 1) {
                        winners.incrementAndGet()
                        val prev = statDao.getByQuestionId("q-race-1")
                        statDao.upsert(
                            QuestionStatEntity(
                                questionId = "q-race-1",
                                timesSeen = (prev?.timesSeen ?: 0) + 1,
                                timesBest = (prev?.timesBest ?: 0) + 1,
                                lastSeenAt = 2000L + idx,
                                lastWasWrong = false,
                                reviewStage = 0,
                            ),
                        )
                    }
                    updated
                }
            }
        }

        val results = jobs.awaitAll()
        assertEquals(1, results.count { it == 1 })
        assertEquals(7, results.count { it == 0 })
        assertEquals(1, winners.get())
        assertEquals(1, statDao.getByQuestionId("q-race-1")?.timesSeen)
        assertEquals("COMPLETED", dao.getAttempt("lt-race")?.status)
    }
}
