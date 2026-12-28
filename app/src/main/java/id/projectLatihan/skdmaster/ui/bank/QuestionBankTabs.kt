package id.projectLatihan.skdmaster.ui.bank

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.paging.compose.LazyPagingItems
import id.projectLatihan.skdmaster.R
import id.projectLatihan.skdmaster.data.db.QuestionBrowseRow
import id.projectLatihan.skdmaster.domain.model.PackSummary
import id.projectLatihan.skdmaster.domain.model.SubCategory
import id.projectLatihan.skdmaster.domain.model.TestCategory
import id.projectLatihan.skdmaster.domain.pack.ImportIssueSeverity
import id.projectLatihan.skdmaster.domain.pack.ImportReportSummary
import id.projectLatihan.skdmaster.ui.theme.LocalSemanticColors

@Composable
internal fun PacksTabContent(
    packs: List<PackSummary>,
    onToggleActive: (String, Boolean) -> Unit,
    onDeletePack: (String) -> Unit,
) {
    if (packs.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Image(
                painter = painterResource(R.drawable.img_kosong),
                contentDescription = null,
                modifier = Modifier.size(108.dp),
            )
            Text(
                text = stringResource(R.string.bank_empty_packs),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(packs, key = { it.packId }) { pack ->
            val isBundled = pack.source.startsWith("ASSET:")
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = pack.title, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = stringResource(
                                    R.string.bank_pack_meta_fmt,
                                    pack.packId,
                                    pack.version,
                                    pack.questionCount,
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = pack.active,
                            onCheckedChange = { onToggleActive(pack.packId, it) },
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (isBundled) {
                                stringResource(R.string.bank_source_asset)
                            } else {
                                stringResource(R.string.bank_source_imported)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        if (!isBundled) {
                            TextButton(onClick = { onDeletePack(pack.packId) }) {
                                Text(
                                    text = stringResource(R.string.bank_delete_pack),
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun QuestionsBrowserTabContent(
    selectedCategory: TestCategory?,
    searchQuery: String,
    pagedItems: LazyPagingItems<QuestionBrowseRow>,
    onSelectCategory: (TestCategory?) -> Unit,
    onSearchChange: (String) -> Unit,
    onRestoreReported: (String) -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                singleLine = true,
                label = { Text(stringResource(R.string.bank_search_hint)) },
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { onSelectCategory(null) },
                    label = { Text(stringResource(R.string.result_filter_all)) },
                )
                TestCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { onSelectCategory(cat) },
                        label = { Text(cat.name) },
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(
                count = pagedItems.itemCount,
                key = { index -> pagedItems.peek(index)?.id ?: "slot-$index" },
            ) { index ->
                val row = pagedItems[index] ?: return@items
                val subTitle = SubCategory.fromCodeOrNull(row.subCategory)?.displayTitle ?: row.subCategory
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "${row.id} • ${row.kind}",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "${row.category} • $subTitle • ${stringResource(R.string.bank_difficulty_fmt, row.difficulty)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val statusText = when {
                                row.reportedWrong -> stringResource(R.string.bank_status_reported)
                                !row.active -> stringResource(R.string.bank_status_inactive)
                                row.reviewed -> stringResource(R.string.bank_status_reviewed)
                                else -> stringResource(R.string.bank_status_unreviewed)
                            }
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (row.reportedWrong) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                            )
                            if (row.reportedWrong) {
                                TextButton(onClick = { onRestoreReported(row.id) }) {
                                    Text(stringResource(R.string.bank_restore_question))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ImportReportsTabContent(
    reports: List<ImportReportSummary>,
) {
    val semantic = LocalSemanticColors.current
    if (reports.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Image(
                painter = painterResource(R.drawable.img_kosong),
                contentDescription = null,
                modifier = Modifier.size(108.dp),
            )
            Text(
                text = stringResource(R.string.bank_empty_reports),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(reports, key = { it.id }) { report ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(text = report.packTitle, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = report.source,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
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
                    )
                    if (report.issues.isNotEmpty()) {
                        report.issues.take(25).forEach { issue ->
                            val bg = if (issue.severity == ImportIssueSeverity.ERROR) {
                                MaterialTheme.colorScheme.errorContainer
                            } else {
                                semantic.warningContainer
                            }
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = bg),
                            ) {
                                Text(
                                    text = "[${issue.severity.name}] ${issue.questionId}: ${issue.message}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(10.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
