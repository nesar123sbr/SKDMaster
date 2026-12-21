package id.projectLatihan.skdmaster.domain.pack

import id.projectLatihan.skdmaster.domain.model.QuestionKind
import id.projectLatihan.skdmaster.domain.model.RawQuestionJson
import id.projectLatihan.skdmaster.domain.model.SubCategory
import id.projectLatihan.skdmaster.domain.model.TestCategory

object QuestionValidator {

    private val PLACEHOLDER_REGEX = Regex("""\{([a-zA-Z0-9_]+)\}""")
    private val DATA_URI_IMAGE_REGEX = Regex("""^data:image/(png|jpeg|jpg|webp);base64,[A-Za-z0-9+/=\s]+$""")
    private val PURE_BASE64_REGEX = Regex("""^[A-Za-z0-9+/=\s]{16,}$""")
    private const val MAX_BASE64_LENGTH = 1_400_000 // ~1 MB decoded image

    fun validate(
        question: RawQuestionJson,
        seenIds: Set<String>,
        isExternalImport: Boolean,
    ): List<ImportIssue> {
        val issues = mutableListOf<ImportIssue>()
        val qid = question.id.trim().ifEmpty { "<tanpa-id>" }

        fun addError(code: String, msg: String) {
            issues.add(ImportIssue(qid, ImportIssueSeverity.ERROR, code, msg))
        }

        if (question.id.isBlank()) {
            addError("MISSING_ID", "ID soal tidak boleh kosong.")
        } else if (question.id in seenIds) {
            addError("DUPLICATE_ID", "ID soal '${question.id}' duplikat di dalam pack.")
        }

        val kind = runCatching { QuestionKind.valueOf(question.kind.trim().uppercase()) }.getOrNull()
        if (kind == null) {
            addError("INVALID_KIND", "Jenis soal tidak dikenal: '${question.kind}'.")
        }

        val category = runCatching { TestCategory.valueOf(question.category.trim().uppercase()) }.getOrNull()
        if (category == null) {
            addError("INVALID_CATEGORY", "Kategori tidak dikenal: '${question.category}'.")
        }

        val subCategory = SubCategory.fromCodeOrNull(question.subCategory)
        if (subCategory == null) {
            addError("UNKNOWN_SUBCATEGORY", "Submateri tidak dikenal pada kisi-kisi 2026: '${question.subCategory}'.")
        } else if (category != null && subCategory.category != category) {
            addError(
                "CATEGORY_MISMATCH",
                "Submateri ${subCategory.name} milik ${subCategory.category.name}, bukan ${category.name}.",
            )
        }

        if (question.difficulty !in 1..3) {
            addError("INVALID_DIFFICULTY", "Tingkat kesulitan harus 1..3, ditemukan ${question.difficulty}.")
        }

        question.stemImage?.let { img ->
            validateImageRef(img, isExternalImport)?.let { addError("UNSAFE_IMAGE", it) }
        }
        question.options.forEach { opt ->
            opt.image?.let { img ->
                validateImageRef(img, isExternalImport)?.let { addError("UNSAFE_OPTION_IMAGE", it) }
            }
        }

        when (kind) {
            QuestionKind.STATIC -> validateStatic(question, category, subCategory, ::addError)
            QuestionKind.TEMPLATE -> validateTemplate(question, ::addError)
            QuestionKind.GENERATOR -> validateGenerator(question, ::addError)
            null -> Unit
        }

        return issues
    }

    private fun validateStatic(
        q: RawQuestionJson,
        category: TestCategory?,
        subCategory: SubCategory?,
        addError: (String, String) -> Unit,
    ) {
        if (q.explanation.isBlank()) {
            addError("MISSING_EXPLANATION", "Pembahasan tidak boleh kosong.")
        }
        if (q.stem.isNullOrBlank() && q.stemVariants.none { it.isNotBlank() }) {
            addError("MISSING_STEM", "Teks soal (stem) tidak boleh kosong.")
        }

        val allowedSize = q.options.size == 5 ||
            (subCategory == SubCategory.PERBANDINGAN_KUANTITATIF && q.options.size == 4)
        if (!allowedSize) {
            addError(
                "INVALID_OPTION_COUNT",
                "Jumlah opsi harus 5 (atau 4 untuk perbandingan kuantitatif), ditemukan ${q.options.size}.",
            )
        }

        val optIds = q.options.map { it.id.trim() }
        if (optIds.any { it.isEmpty() } || optIds.toSet().size != optIds.size) {
            addError("INVALID_OPTION_IDS", "ID opsi harus unik dan tidak kosong.")
        }

        val normalizedTexts = q.options.map { it.text.trim() }
        if (normalizedTexts.any { it.isEmpty() }) {
            addError("EMPTY_OPTION_TEXT", "Teks opsi tidak boleh kosong.")
        } else if (normalizedTexts.toSet().size != normalizedTexts.size) {
            addError("DUPLICATE_OPTION_TEXT", "Terdapat teks opsi yang kembar.")
        }

        when (category) {
            TestCategory.TWK, TestCategory.TIU -> {
                val fiveCount = q.options.count { it.score == 5 }
                val zeroCount = q.options.count { it.score == 0 }
                if (fiveCount != 1 || zeroCount != q.options.size - 1) {
                    addError(
                        "INVALID_BINARY_SCORES",
                        "Soal ${category.name} wajib punya tepat satu opsi skor 5 dan lainnya skor 0.",
                    )
                }
            }
            TestCategory.TKP -> {
                if (q.options.map { it.score }.sorted() != listOf(1, 2, 3, 4, 5)) {
                    addError(
                        "INVALID_TKP_SCORES",
                        "Soal TKP wajib memiliki skor 1, 2, 3, 4, dan 5 masing-masing tepat satu kali.",
                    )
                }
            }
            null -> Unit
        }

        val allTexts = buildList {
            q.stem?.let { add(it) }
            addAll(q.stemVariants)
            q.passage?.let { add(it) }
            add(q.explanation)
            q.options.forEach { add(it.text) }
        }
        val missingSlots = linkedSetOf<String>()
        for (text in allTexts) {
            for (match in PLACEHOLDER_REGEX.findAll(text)) {
                val key = match.groupValues[1]
                val values = q.slots[key]
                if (values.isNullOrEmpty() || values.any { it.isBlank() }) {
                    missingSlots.add(key)
                }
            }
        }
        if (missingSlots.isNotEmpty()) {
            addError(
                "MISSING_PLACEHOLDER_SOURCE",
                "Placeholder tidak memiliki sumber slot: ${missingSlots.joinToString(", ")}.",
            )
        }
    }

    private fun validateTemplate(
        q: RawQuestionJson,
        addError: (String, String) -> Unit,
    ) {
        if (q.stem.isNullOrBlank()) {
            addError("MISSING_STEM", "Soal TEMPLATE wajib memiliki stem.")
        }
        if (q.explanation.isBlank()) {
            addError("MISSING_EXPLANATION", "Soal TEMPLATE wajib memiliki pembahasan.")
        }
        if (q.params.isEmpty()) {
            addError("MISSING_PARAMS", "Soal TEMPLATE wajib mendefinisikan params.")
        }
        if (q.answer == null) {
            addError("MISSING_ANSWER", "Soal TEMPLATE wajib mendefinisikan answer.")
        }
        if (q.distractors.isEmpty()) {
            addError("MISSING_DISTRACTORS", "Soal TEMPLATE wajib mendefinisikan minimal satu distractor.")
        }
    }

    private fun validateGenerator(
        q: RawQuestionJson,
        addError: (String, String) -> Unit,
    ) {
        if (q.generator.isNullOrBlank()) {
            addError("MISSING_GENERATOR", "Soal GENERATOR wajib menyebutkan nama generator.")
        }
    }

    fun validateImageRef(imageRef: String, isExternalImport: Boolean): String? {
        val trimmed = imageRef.trim()
        if (trimmed.isEmpty()) return "Referensi gambar tidak boleh kosong."
        if (trimmed.length > MAX_BASE64_LENGTH) {
            return "Ukuran data gambar terlalu besar (melebihi batas aman 1 MB)."
        }
        val lower = trimmed.lowercase()
        if (lower.startsWith("http://") || lower.startsWith("https://") ||
            lower.startsWith("file://") || lower.startsWith("content://")
        ) {
            return "URL atau URI eksternal tidak diizinkan untuk gambar soal."
        }
        if (trimmed.startsWith("data:image/")) {
            return if (DATA_URI_IMAGE_REGEX.matches(trimmed)) {
                null
            } else {
                "Format data URI gambar base64 tidak valid."
            }
        }
        if (isExternalImport) {
            if (trimmed.contains("..") || trimmed.contains('/') || trimmed.contains('\\')) {
                return "Gambar pada pack impor harus berupa data base64, bukan path berkas."
            }
            return if (PURE_BASE64_REGEX.matches(trimmed)) {
                null
            } else {
                "Gambar pada pack impor harus berupa data base64 yang valid."
            }
        }
        // Asset pack relative path check: must stay strictly inside pack folder
        if (trimmed.contains("..") || trimmed.startsWith("/") || trimmed.contains('\\') || trimmed.contains(':')) {
            return "Path gambar tidak boleh keluar dari folder pack: '$trimmed'."
        }
        return null
    }
}
