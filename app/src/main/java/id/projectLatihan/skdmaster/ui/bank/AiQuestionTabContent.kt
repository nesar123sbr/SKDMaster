package id.projectLatihan.skdmaster.ui.bank

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.projectLatihan.skdmaster.R
import id.projectLatihan.skdmaster.domain.model.SubCategory
import id.projectLatihan.skdmaster.domain.model.TestCategory
import id.projectLatihan.skdmaster.domain.pack.ImportIssueSeverity
import id.projectLatihan.skdmaster.domain.pack.ImportReportSummary
import id.projectLatihan.skdmaster.ui.theme.LocalSemanticColors

@Composable
internal fun AiQuestionTabContent(
    selectedSubCategory: SubCategory,
    selectedCount: Int,
    generatedPrompt: String,
    pastedJson: String,
    isImporting: Boolean,
    lastAiReport: ImportReportSummary?,
    unreviewedAiQuestions: List<UnreviewedAiQuestionItem>,
    onSelectSubCategory: (SubCategory) -> Unit,
    onSelectCount: (Int) -> Unit,
    onPastedJsonChange: (String) -> Unit,
    onImportPastedJson: () -> Unit,
    onConfirmReviewed: (String) -> Unit,
    onRejectQuestion: (String) -> Unit,
) {
    val context = LocalContext.current
    val semantic = LocalSemanticColors.current
    var selectedCat by remember(selectedSubCategory) { mutableStateOf(selectedSubCategory.category) }
    var copiedNotice by remember { mutableStateOf(false) }

    val subOptions = remember(selectedCat) {
        SubCategory.byCategory(selectedCat).filter { !it.isFigural }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Section 1: Compose & Copy Prompt
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.bank_ai_step1_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = stringResource(R.string.bank_ai_step1_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TestCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = selectedCat == cat,
                                onClick = {
                                    selectedCat = cat
                                    val firstNonFig = SubCategory.byCategory(cat).firstOrNull { !it.isFigural }
                                    if (firstNonFig != null) {
                                        copiedNotice = false
                                        onSelectSubCategory(firstNonFig)
                                    }
                                },
                                label = { Text(cat.name) },
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        subOptions.forEach { sub ->
                            FilterChip(
                                selected = selectedSubCategory == sub,
                                onClick = {
                                    copiedNotice = false
                                    onSelectSubCategory(sub)
                                },
                                label = { Text(sub.displayTitle) },
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(5, 10, 15, 20).forEach { cnt ->
                            FilterChip(
                                selected = selectedCount == cnt,
                                onClick = {
                                    copiedNotice = false
                                    onSelectCount(cnt)
                                },
                                label = { Text(stringResource(R.string.bank_ai_count_chip_fmt, cnt)) },
                            )
                        }
                    }
                    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = generatedPrompt.take(420) + if (generatedPrompt.length > 420) "\n…" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                    val clipLabel = stringResource(R.string.bank_ai_clipboard_label)
                    Button(
                        onClick = {
                            val cb = context.getSystemService(ClipboardManager::class.java)
                            cb?.setPrimaryClip(ClipData.newPlainText(clipLabel, generatedPrompt))
                            copiedNotice = true
                        },
                        enabled = generatedPrompt.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(imageVector = Icons.Outlined.ContentCopy, contentDescription = null)
                        Text(
                            text = stringResource(R.string.bank_ai_copy_prompt_button),
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                    if (copiedNotice) {
                        Text(
                            text = stringResource(R.string.bank_ai_copied_notice),
                            style = MaterialTheme.typography.bodySmall,
                            color = semantic.success,
                        )
                    }
                }
            }
        }

        // Section 2: Paste JSON from AI & Validate/Import
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.bank_ai_step2_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = stringResource(R.string.bank_ai_step2_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = pastedJson,
                        onValueChange = onPastedJsonChange,
                        label = { Text(stringResource(R.string.bank_ai_paste_hint)) },
                        minLines = 5,
                        maxLines = 10,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    FilledTonalButton(
                        onClick = onImportPastedJson,
                        enabled = !isImporting && pastedJson.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.bank_ai_import_button))
                    }

                    lastAiReport?.let { report ->
                        HorizontalDivider()
                        Text(
                            text = stringResource(
                                R.string.bank_report_counts_fmt,
                                report.totalRead,
                                report.insertedCount,
                                report.updatedCount,
                                report.skippedCount,
                                report.warningCount,
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        report.issues.take(12).forEach { issue ->
                            val color = if (issue.severity == ImportIssueSeverity.ERROR) {
                                MaterialTheme.colorScheme.error
                            } else {
                                semantic.warning
                            }
                            Text(
                                text = "• [${issue.questionId}] ${issue.message}",
                                style = MaterialTheme.typography.bodySmall,
                                color = color,
                            )
                        }
                    }
                }
            }
        }

        // Section 3: Review Gate ("Sudah kucek") before Live Test
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.bank_ai_review_title_fmt, unreviewedAiQuestions.size),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = stringResource(R.string.bank_ai_review_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (unreviewedAiQuestions.isEmpty()) {
            item {
                OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.bank_ai_review_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }
        } else {
            items(unreviewedAiQuestions, key = { it.id }) { item ->
                OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "${item.category.name} • ${item.subCategory.displayTitle} • ${item.id}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        item.passage?.takeIf { it.isNotBlank() }?.let { passage ->
                            Text(
                                text = passage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(text = item.stem, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        val maxOptScore = item.options.maxOfOrNull { it.score } ?: 0
                        item.options.forEachIndexed { idx, opt ->
                            val letter = ('A' + idx).toString()
                            val isBest = opt.score == maxOptScore
                            Text(
                                text = "$letter. ${opt.text} (${stringResource(R.string.session_option_score_fmt, opt.score)})",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isBest) semantic.success else MaterialTheme.colorScheme.onSurface,
                                fontWeight = if (isBest) FontWeight.SemiBold else FontWeight.Normal,
                            )
                        }
                        Text(
                            text = "${stringResource(R.string.session_explanation_title)}: ${item.explanation}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (item.category == id.projectLatihan.skdmaster.domain.model.TestCategory.TKP) {
                            Text(
                                text = stringResource(R.string.result_tkp_disclaimer),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onConfirmReviewed(item.id) },
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(imageVector = Icons.Outlined.CheckCircle, contentDescription = null)
                                Text(
                                    text = stringResource(R.string.bank_ai_confirm_checked_button),
                                    modifier = Modifier.padding(start = 6.dp),
                                )
                            }
                            OutlinedButton(onClick = { onRejectQuestion(item.id) }) {
                                Text(stringResource(R.string.bank_ai_reject_button))
                            }
                        }
                    }
                }
            }
        }
    }
}
