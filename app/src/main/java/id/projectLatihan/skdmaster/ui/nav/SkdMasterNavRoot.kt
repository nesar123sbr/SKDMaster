package id.projectLatihan.skdmaster.ui.nav

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import id.projectLatihan.skdmaster.R
import id.projectLatihan.skdmaster.ui.bank.QuestionBankScreen
import id.projectLatihan.skdmaster.ui.components.FiguralGalleryScreen
import id.projectLatihan.skdmaster.ui.home.HomeScreen
import id.projectLatihan.skdmaster.ui.learn.LearnScreen
import id.projectLatihan.skdmaster.ui.learn.LessonDetailScreen
import id.projectLatihan.skdmaster.ui.livetest.LiveTestScreen
import id.projectLatihan.skdmaster.ui.livetest.LiveTestSessionScreen
import id.projectLatihan.skdmaster.ui.mistakes.MistakeBookScreen
import id.projectLatihan.skdmaster.ui.practice.PracticeScreen
import id.projectLatihan.skdmaster.ui.practice.PracticeSessionScreen
import id.projectLatihan.skdmaster.ui.result.ResultScreen
import id.projectLatihan.skdmaster.ui.settings.SettingsScreen
import id.projectLatihan.skdmaster.ui.stats.StatsScreen

private data class TopLevelTab(
    val route: AppRoute,
    @param:StringRes val labelRes: Int,
    val icon: ImageVector,
)

private val topLevelTabs = listOf(
    TopLevelTab(AppRoute.Home, R.string.nav_home, Icons.Outlined.Home),
    TopLevelTab(AppRoute.Learn, R.string.nav_learn, Icons.AutoMirrored.Outlined.MenuBook),
    TopLevelTab(AppRoute.Practice, R.string.nav_practice, Icons.Outlined.EditNote),
    TopLevelTab(AppRoute.LiveTest, R.string.nav_livetest, Icons.Outlined.Timer),
    TopLevelTab(AppRoute.Stats, R.string.nav_stats, Icons.Outlined.BarChart),
)

@Composable
fun SkdMasterNavRoot(modifier: Modifier = Modifier) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    val showBottomBar = topLevelTabs.any { tab ->
        currentDestination?.hasRoute(tab.route::class) == true
    } || currentDestination == null

    fun navigateTopLevel(route: AppRoute) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    topLevelTabs.forEach { tab ->
                        val selected = currentDestination?.hasRoute(tab.route::class) == true
                        val label = stringResource(tab.labelRes)
                        NavigationBarItem(
                            selected = selected,
                            onClick = { navigateTopLevel(tab.route) },
                            icon = { Icon(imageVector = tab.icon, contentDescription = label) },
                            label = {
                                Text(
                                    text = label,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = AppRoute.Home,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding),
        ) {
            composable<AppRoute.Home> {
                HomeScreen(
                    onOpenLearn = { navigateTopLevel(AppRoute.Learn) },
                    onOpenPractice = { navigateTopLevel(AppRoute.Practice) },
                    onOpenLiveTest = { navigateTopLevel(AppRoute.LiveTest) },
                    onOpenResult = { attemptId ->
                        navController.navigate(AppRoute.AttemptResult(attemptId))
                    },
                    onResumeLiveTest = { attemptId ->
                        navController.navigate(AppRoute.LiveTestSession(attemptId))
                    },
                    onResumePractice = { attemptId ->
                        navController.navigate(AppRoute.PracticeSession(attemptId))
                    },
                    onResumeLesson = { lessonId ->
                        navController.navigate(AppRoute.LessonDetail(lessonId))
                    },
                    onOpenSettings = { navController.navigate(AppRoute.Settings) },
                    onOpenMistakeBook = { navController.navigate(AppRoute.MistakeBook) },
                    onOpenPracticeSession = { attemptId ->
                        navController.navigate(AppRoute.PracticeSession(attemptId))
                    },
                )
            }
            composable<AppRoute.Learn> {
                LearnScreen(
                    onOpenLesson = { lessonId ->
                        navController.navigate(AppRoute.LessonDetail(lessonId))
                    },
                )
            }
            composable<AppRoute.LessonDetail> {
                LessonDetailScreen(
                    onBack = { navController.popBackStack() },
                    onOpenQuizAttempt = { attemptId ->
                        navController.navigate(AppRoute.PracticeSession(attemptId))
                    },
                )
            }
            composable<AppRoute.Practice> {
                PracticeScreen(
                    onStartAttempt = { attemptId ->
                        navController.navigate(AppRoute.PracticeSession(attemptId))
                    },
                )
            }
            composable<AppRoute.PracticeSession> {
                PracticeSessionScreen(
                    onBack = { navController.popBackStack() },
                    onFinished = { attemptId ->
                        navController.navigate(AppRoute.AttemptResult(attemptId)) {
                            popUpTo<AppRoute.PracticeSession> { inclusive = true }
                        }
                    },
                )
            }
            composable<AppRoute.AttemptResult> {
                ResultScreen(
                    onDone = { navController.popBackStack() },
                    onStartRetryAttempt = { retryAttemptId ->
                        navController.navigate(AppRoute.PracticeSession(retryAttemptId))
                    },
                )
            }
            composable<AppRoute.LiveTest> {
                LiveTestScreen(
                    onOpenLiveSession = { attemptId ->
                        navController.navigate(AppRoute.LiveTestSession(attemptId))
                    },
                    onOpenResult = { attemptId ->
                        navController.navigate(AppRoute.AttemptResult(attemptId))
                    },
                )
            }
            composable<AppRoute.LiveTestSession> {
                LiveTestSessionScreen(
                    onExitTemporarily = { navController.popBackStack() },
                    onSubmitted = { attemptId ->
                        navController.navigate(AppRoute.AttemptResult(attemptId)) {
                            popUpTo<AppRoute.LiveTestSession> { inclusive = true }
                        }
                    },
                )
            }
            composable<AppRoute.Stats> {
                StatsScreen(
                    onOpenResult = { attemptId ->
                        navController.navigate(AppRoute.AttemptResult(attemptId))
                    },
                )
            }
            composable<AppRoute.Settings> {
                SettingsScreen(
                    onBack = { navController.popBackStack() },
                    onOpenQuestionBank = { navController.navigate(AppRoute.QuestionBank) },
                    onOpenFiguralGallery = { navController.navigate(AppRoute.FiguralGallery) },
                )
            }
            composable<AppRoute.QuestionBank> {
                QuestionBankScreen(
                    onBack = { navController.popBackStack() },
                )
            }
            composable<AppRoute.FiguralGallery> {
                FiguralGalleryScreen(
                    onBack = { navController.popBackStack() },
                )
            }
            composable<AppRoute.MistakeBook> {
                MistakeBookScreen(
                    onBack = { navController.popBackStack() },
                    onOpenLesson = { lessonId ->
                        navController.navigate(AppRoute.LessonDetail(lessonId))
                    },
                    onOpenPracticeSession = { attemptId ->
                        navController.navigate(AppRoute.PracticeSession(attemptId))
                    },
                )
            }
        }
    }
}
