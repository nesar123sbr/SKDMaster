package id.projectLatihan.skdmaster.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.projectLatihan.skdmaster.R
import id.projectLatihan.skdmaster.domain.scoring.HomeDashboardMetrics
import id.projectLatihan.skdmaster.domain.scoring.ResumeKind
import id.projectLatihan.skdmaster.domain.scoring.ResumeTarget
import id.projectLatihan.skdmaster.ui.theme.LocalSemanticColors
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

@Composable
internal fun HomeStudyDashboardCard(
    dashboard: HomeDashboardMetrics,
    onOpenSettings: () -> Unit,
) {
    val semantic = LocalSemanticColors.current

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedCard(
                onClick = onOpenSettings,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.home_countdown_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val countdown = dashboard.examCountdown
                    if (countdown == null) {
                        Text(
                            text = stringResource(R.string.home_countdown_unset),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    } else {
                        val headline = when {
                            countdown.daysRemaining > 0 ->
                                stringResource(R.string.home_countdown_days_fmt, countdown.daysRemaining)
                            countdown.daysRemaining == 0L ->
                                stringResource(R.string.home_countdown_today)
                            else ->
                                stringResource(R.string.home_countdown_past_fmt, abs(countdown.daysRemaining))
                        }
                        Text(
                            text = headline,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (countdown.daysRemaining >= 0) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                        val dateText = LocalDate.ofEpochDay(countdown.examDateEpochDay)
                            .format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.forLanguageTag("id-ID")))
                        Text(
                            text = dateText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            OutlinedCard(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.home_streak_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = if (dashboard.currentStreakDays > 0) {
                            stringResource(R.string.home_streak_days_fmt, dashboard.currentStreakDays)
                        } else {
                            stringResource(R.string.home_streak_zero)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (dashboard.currentStreakDays > 0) {
                            semantic.success
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                    )
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.home_daily_target_title),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        text = stringResource(
                            R.string.home_daily_target_fmt,
                            dashboard.todayAnsweredCount,
                            dashboard.dailyTargetQuestions,
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (dashboard.dailyTargetReached) semantic.success else MaterialTheme.colorScheme.primary,
                    )
                }
                LinearProgressIndicator(
                    progress = { dashboard.dailyProgressFraction },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (dashboard.dailyTargetReached) {
                    Text(
                        text = stringResource(R.string.home_daily_target_reached),
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.success,
                    )
                }
            }
        }
    }
}

@Composable
internal fun HomeResumeCard(
    resumeTarget: ResumeTarget,
    onResume: () -> Unit,
) {
    val subtitle = when (resumeTarget.kind) {
        ResumeKind.LIVE_TEST -> stringResource(
            R.string.home_resume_livetest_sub_fmt,
            resumeTarget.currentQuestionNumber ?: 1,
        )
        ResumeKind.PRACTICE -> stringResource(
            R.string.home_resume_practice_sub_fmt,
            resumeTarget.currentQuestionNumber ?: 1,
        )
        ResumeKind.LESSON -> stringResource(R.string.home_resume_lesson_sub)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painter = painterResource(R.drawable.img_lanjutkan_sesi),
                contentDescription = stringResource(R.string.cd_img_lanjutkan_sesi),
                modifier = Modifier.size(56.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = stringResource(R.string.home_resume_card_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Text(
                    text = resumeTarget.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            Button(onClick = onResume) {
                Text(stringResource(R.string.home_resume_button))
            }
        }
    }
}
