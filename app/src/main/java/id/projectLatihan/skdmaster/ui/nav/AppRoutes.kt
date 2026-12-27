package id.projectLatihan.skdmaster.ui.nav

import kotlinx.serialization.Serializable

@Serializable
sealed interface AppRoute {
    @Serializable
    data object Home : AppRoute

    @Serializable
    data object Learn : AppRoute

    @Serializable
    data object Practice : AppRoute

    @Serializable
    data object LiveTest : AppRoute

    @Serializable
    data object Stats : AppRoute

    @Serializable
    data object Settings : AppRoute

    @Serializable
    data class PracticeSession(val attemptId: String) : AppRoute

    @Serializable
    data class AttemptResult(val attemptId: String) : AppRoute

    @Serializable
    data object QuestionBank : AppRoute

    @Serializable
    data object FiguralGallery : AppRoute

    @Serializable
    data class LessonDetail(val lessonId: String) : AppRoute

    @Serializable
    data class LiveTestSession(val attemptId: String) : AppRoute

    @Serializable
    data object MistakeBook : AppRoute
}
