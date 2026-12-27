package id.projectLatihan.skdmaster.data.backup

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import dagger.hilt.android.qualifiers.ApplicationContext
import id.projectLatihan.skdmaster.core.AppClock
import id.projectLatihan.skdmaster.core.AppDispatchers
import id.projectLatihan.skdmaster.domain.repo.ProgressBackupRepository
import id.projectLatihan.skdmaster.domain.repo.UserPreferencesRepository
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Automatic SAF backup writer (TUGAS V4 Section 11):
 * Writes `skd_master_auto_backup.json` into the user-picked Storage Access Framework folder
 * after every finished session — zero extra storage permissions required.
 * Records the last success/failure status visibly in UserPreferences (never fails silently).
 */
@Singleton
class AutoBackupTrigger @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val progressBackupRepository: ProgressBackupRepository,
    private val clock: AppClock,
    private val dispatchers: AppDispatchers,
) {
    private val timeFormatter = DateTimeFormatter.ofPattern("dd MMM HH:mm")

    suspend fun runIfConfigured() = withContext(dispatchers.io) {
        val treeUriStr = userPreferencesRepository.getPreferences().autoBackupTreeUri
            ?.takeIf { it.isNotBlank() } ?: return@withContext
        val stamp = Instant.ofEpochMilli(clock.nowEpochMs())
            .atZone(ZoneId.systemDefault())
            .format(timeFormatter)
        runCatching {
            val treeUri = Uri.parse(treeUriStr)
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
            val targetName = "skd_master_auto_backup.json"
            val existingUri = findChildDocument(treeUri, docId, targetName)
            val docUri = existingUri ?: DocumentsContract.createDocument(
                context.contentResolver,
                parentDocUri,
                "application/json",
                targetName,
            ) ?: error("Tidak dapat membuat berkas cadangan di folder SAF.")
            val payload = progressBackupRepository.exportProgressJson()
            val out = context.contentResolver.openOutputStream(docUri, "wt")
                ?: error("Folder SAF tidak dapat ditulis (izin dicabut atau penyimpanan penuh).")
            out.bufferedWriter(Charsets.UTF_8).use { it.write(payload) }
        }.onSuccess {
            userPreferencesRepository.setLastAutoBackupStatus("Berhasil • $stamp")
        }.onFailure { err ->
            val reason = err.message?.take(80)?.ifBlank { err.javaClass.simpleName }
                ?: err.javaClass.simpleName
            userPreferencesRepository.setLastAutoBackupStatus("Gagal ($stamp): $reason")
        }
    }

    private fun findChildDocument(treeUri: Uri, parentDocId: String, displayName: String): Uri? {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
        )
        context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            while (cursor.moveToNext()) {
                val id = cursor.getString(0)
                val name = cursor.getString(1)
                if (name == displayName) {
                    return DocumentsContract.buildDocumentUriUsingTree(treeUri, id)
                }
            }
        }
        return null
    }
}
