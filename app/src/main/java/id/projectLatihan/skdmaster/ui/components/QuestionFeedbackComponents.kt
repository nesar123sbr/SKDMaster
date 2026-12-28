package id.projectLatihan.skdmaster.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import id.projectLatihan.skdmaster.R

@Composable
fun VerificationBadgeRow(
    reviewed: Boolean,
    verificationLevel: String,
    sourceNote: String? = null,
    sourceRef: String? = null,
    modifier: Modifier = Modifier,
) {
    val label = when {
        reviewed -> stringResource(R.string.verify_label_human)
        verificationLevel == "OFFICIAL_SOURCE" -> stringResource(R.string.verify_label_official)
        verificationLevel == "AI_DUAL_CHECKED" -> stringResource(R.string.verify_label_ai_dual)
        else -> stringResource(R.string.verify_label_unverified)
    }
    val refText = sourceRef?.takeIf { it.isNotBlank() } ?: sourceNote?.takeIf { it.isNotBlank() }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (refText != null) {
                Text(
                    text = "• $refText",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
fun ReportWrongReasonDialog(
    onSelectReason: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val reasons = listOf(
        stringResource(R.string.report_reason_wrong_key),
        stringResource(R.string.report_reason_wrong_explanation),
        stringResource(R.string.report_reason_inaccurate_fact),
        stringResource(R.string.report_reason_ambiguous),
        stringResource(R.string.report_reason_duplicate),
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Image(
                painter = painterResource(R.drawable.img_lapor_soal),
                contentDescription = stringResource(R.string.cd_img_lapor_soal),
                modifier = Modifier.size(48.dp),
            )
        },
        title = { Text(stringResource(R.string.result_report_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.result_report_dialog_desc),
                    style = MaterialTheme.typography.bodySmall,
                )
                reasons.forEach { reason ->
                    TextButton(
                        onClick = { onSelectReason(reason) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(text = reason)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
