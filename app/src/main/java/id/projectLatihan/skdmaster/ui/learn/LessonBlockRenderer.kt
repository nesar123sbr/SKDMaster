package id.projectLatihan.skdmaster.ui.learn

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.projectLatihan.skdmaster.R
import id.projectLatihan.skdmaster.domain.model.CalloutKind
import id.projectLatihan.skdmaster.domain.model.LessonBlock
import id.projectLatihan.skdmaster.domain.model.TestCategory
import id.projectLatihan.skdmaster.ui.components.FiguralPromptView
import id.projectLatihan.skdmaster.ui.components.FigureFromJsonTile
import id.projectLatihan.skdmaster.ui.components.FigureTile
import id.projectLatihan.skdmaster.ui.components.VerificationBadgeRow
import id.projectLatihan.skdmaster.ui.theme.LocalSemanticColors

@Composable
internal fun LessonBlockView(
    block: LessonBlock,
    fontScale: Float,
    exampleState: DynamicExampleState?,
    isStartingQuiz: Boolean,
    onEnsureExampleLoaded: (String) -> Unit,
    onNextExample: (String) -> Unit,
    onToggleExplanation: (String) -> Unit,
    onStartQuiz: (LessonBlock.Quiz) -> Unit,
) {
    val semantic = LocalSemanticColors.current
    val baseBody = MaterialTheme.typography.bodyLarge
    val scaledBody = baseBody.copy(
        fontSize = baseBody.fontSize * fontScale,
        lineHeight = baseBody.lineHeight * fontScale,
    )

    when (block) {
        is LessonBlock.Heading -> {
            val style = if (block.level <= 2) {
                MaterialTheme.typography.titleLarge
            } else {
                MaterialTheme.typography.titleMedium
            }
            Text(
                text = block.text,
                style = style.copy(fontSize = style.fontSize * fontScale),
                color = MaterialTheme.colorScheme.primary,
            )
        }
        is LessonBlock.Paragraph -> {
            Text(text = block.text, style = scaledBody)
        }
        is LessonBlock.Bullets -> {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                block.items.forEach { item ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(text = "•", style = scaledBody, fontWeight = FontWeight.Bold)
                        Text(text = item, style = scaledBody, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
        is LessonBlock.Table -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(8.dp),
                ) {
                    block.headers.forEach { header ->
                        Text(
                            text = header,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                block.rows.forEach { row ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                            .padding(8.dp),
                    ) {
                        row.forEach { cell ->
                            Text(
                                text = cell,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
        is LessonBlock.FigureBlock -> {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FigureTile(figure = block.figure, modifier = Modifier.size(112.dp))
                    Text(
                        text = block.caption,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        is LessonBlock.Callout -> {
            val (bg, tag) = when (block.kind) {
                CalloutKind.RUMUS -> MaterialTheme.colorScheme.primaryContainer to stringResource(R.string.callout_rumus)
                CalloutKind.TIPS -> semantic.successContainer to stringResource(R.string.callout_tips)
                CalloutKind.JEBAKAN -> MaterialTheme.colorScheme.errorContainer to stringResource(R.string.callout_jebakan)
                CalloutKind.INGAT -> semantic.warningContainer to stringResource(R.string.callout_ingat)
            }
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = bg),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "$tag — ${block.title}",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(text = block.body, style = scaledBody)
                }
            }
        }
        is LessonBlock.Example -> {
            LaunchedEffect(block.templateId) {
                onEnsureExampleLoaded(block.templateId)
            }
            val q = exampleState?.question
            val isExhausted = exampleState?.isExhausted == true
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                ),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = block.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    when {
                        q != null -> {
                            VerificationBadgeRow(
                                reviewed = q.reviewed,
                                verificationLevel = q.verificationLevel,
                                sourceNote = q.sourceNote,
                                sourceRef = q.sourceRef,
                            )
                            Text(text = q.stem, style = scaledBody)
                            q.figurePromptJson?.let { FiguralPromptView(promptJson = it) }
                            if (exampleState.showExplanation) {
                                val bestOpt = q.options.maxByOrNull { it.score }
                                if (bestOpt != null) {
                                    Text(
                                        text = stringResource(R.string.result_best_answer_fmt, bestOpt.text),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = semantic.success,
                                    )
                                    bestOpt.figureJson?.let { FigureFromJsonTile(figureJson = it, size = 56.dp) }
                                }
                                Text(text = q.explanation, style = scaledBody)
                                if (q.category == TestCategory.TKP) {
                                    Text(
                                        text = stringResource(R.string.result_tkp_disclaimer),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        isExhausted -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Image(
                                    painter = painterResource(R.drawable.img_stok_habis),
                                    contentDescription = stringResource(R.string.cd_img_stok_habis),
                                    modifier = Modifier.size(56.dp),
                                )
                                Text(
                                    text = stringResource(R.string.learn_example_exhausted),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        else -> {
                            Text(
                                text = stringResource(R.string.learn_loading_example),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onToggleExplanation(block.templateId) },
                            enabled = q != null,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = if (exampleState?.showExplanation == true) {
                                    stringResource(R.string.learn_hide_solution)
                                } else {
                                    stringResource(R.string.learn_show_solution)
                                },
                            )
                        }
                        FilledTonalButton(
                            onClick = { onNextExample(block.templateId) },
                            enabled = !isExhausted,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(text = stringResource(R.string.learn_another_example))
                        }
                    }
                }
            }
        }
        is LessonBlock.Quiz -> {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                ),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = block.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Button(
                        onClick = { onStartQuiz(block) },
                        enabled = !isStartingQuiz,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(text = stringResource(R.string.learn_start_miniquiz_fmt, block.count))
                    }
                }
            }
        }
    }
}
