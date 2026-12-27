package id.projectLatihan.skdmaster.data.backup

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import dagger.hilt.android.qualifiers.ApplicationContext
import id.projectLatihan.skdmaster.core.AppDispatchers
import id.projectLatihan.skdmaster.domain.repo.ProgressBackupRepository
import id.projectLatihan.skdmaster.domain.repo.UserPreferencesRepository
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Automatic SAF backup writer (TUGAS V4 Section 11):
 * Writes `skd_master_auto_backup.json` into the user-picked Storage Access Framework folder
 * after every finished session — zero extra storage permissions required.
 */
@Singleton
class AutoBackupTrigger @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val progressBackupRepository: ProgressBackupRepository,
    private val dispatchers: AppDispatchers,
) {
    suspend fun runIfConfigured() = withContext(dispatchers.io) {
        val treeUriStr = userPreferencesRepository.getPreferences().autoBackupTreeUri
            ?.takeIf { it.isNotBlank() } ?: return@withContext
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
            ) ?: return@runCatching
            val payload = progressBackupRepository.exportProgressJson()
            context.contentResolver.openOutputStream(docUri, "wt")?.bufferedWriter(Charsets.UTF_8)?.use {
                it.write(payload)
            }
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
