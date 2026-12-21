package id.projectLatihan.skdmaster.domain.pack

import id.projectLatihan.skdmaster.domain.model.RawQuestionJson
import kotlinx.serialization.json.Json
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.io.PushbackReader
import java.nio.charset.StandardCharsets

data class PackHeader(
    val schemaVersion: Int,
    val syllabus: String,
    val packId: String,
    val title: String,
    val version: Int,
)

sealed interface StreamedQuestionEvent {
    data class Decoded(val index: Int, val question: RawQuestionJson) : StreamedQuestionEvent
    data class Malformed(val index: Int, val reason: String) : StreamedQuestionEvent
}

/**
 * Pure-Kotlin streaming JSON reader for SKD pack files.
 * Streams elements of the "questions" array one object at a time so packs with
 * 20,000+ questions never load the entire JSON tree into memory, and enforces a max byte cap.
 */
class StreamingPackReader(
    private val json: Json,
    private val maxBytes: Long = DEFAULT_MAX_BYTES,
) {
    suspend fun readStream(
        inputStream: InputStream,
        onHeaderField: ((packId: String) -> Unit)? = null,
        onQuestion: suspend (StreamedQuestionEvent) -> Unit,
    ): PackHeader {
        val limited = LimitedInputStream(inputStream, maxBytes)
        val reader = PushbackReader(BufferedReader(InputStreamReader(limited, StandardCharsets.UTF_8), 16 * 1024), 4)

        var schemaVersion = 1
        var syllabus = "2026"
        var packId = ""
        var title = ""
        var version = 1
        var foundQuestionsArray = false

        skipWhitespace(reader)
        expectChar(reader, '{')
        skipWhitespace(reader)

        if (peekChar(reader) != '}') {
            while (true) {
                skipWhitespace(reader)
                val key = readJsonString(reader)
                skipWhitespace(reader)
                expectChar(reader, ':')
                skipWhitespace(reader)

                when (key) {
                    "schemaVersion" -> schemaVersion = readRawScalar(reader).toIntOrNull() ?: 1
                    "syllabus" -> syllabus = readJsonString(reader)
                    "packId" -> {
                        packId = readJsonString(reader)
                        onHeaderField?.invoke(packId)
                    }
                    "title" -> title = readJsonString(reader)
                    "version" -> version = readRawScalar(reader).toIntOrNull() ?: 1
                    "questions" -> {
                        foundQuestionsArray = true
                        streamQuestionsArray(reader, onQuestion)
                    }
                    else -> skipJsonValue(reader)
                }

                skipWhitespace(reader)
                val next = readChar(reader)
                if (next == '}') break
                if (next != ',') {
                    throw IllegalArgumentException("Format JSON pack tidak valid: diharapkan ',' atau '}', ditemukan '$next'.")
                }
            }
        }

        require(packId.isNotBlank()) { "Field 'packId' wajib diisi pada pack JSON." }
        require(title.isNotBlank()) { "Field 'title' wajib diisi pada pack JSON." }
        require(foundQuestionsArray) { "Field array 'questions' tidak ditemukan pada pack JSON." }

        return PackHeader(
            schemaVersion = schemaVersion,
            syllabus = syllabus,
            packId = packId,
            title = title,
            version = version,
        )
    }

    private suspend fun streamQuestionsArray(
        reader: PushbackReader,
        onQuestion: suspend (StreamedQuestionEvent) -> Unit,
    ) {
        expectChar(reader, '[')
        skipWhitespace(reader)
        if (peekChar(reader) == ']') {
            readChar(reader)
            return
        }

        var index = 0
        while (true) {
            skipWhitespace(reader)
            val elementJson = readBalancedJsonValue(reader)
            val decoded = runCatching {
                json.decodeFromString(RawQuestionJson.serializer(), elementJson)
            }
            decoded.fold(
                onSuccess = { q -> onQuestion(StreamedQuestionEvent.Decoded(index, q)) },
                onFailure = { err ->
                    onQuestion(
                        StreamedQuestionEvent.Malformed(
                            index = index,
                            reason = "JSON soal indeks #$index rusak: ${err.message ?: "format tidak valid"}",
                        ),
                    )
                },
            )
            index++
            skipWhitespace(reader)
            val sep = readChar(reader)
            if (sep == ']') break
            if (sep != ',') {
                throw IllegalArgumentException("Array 'questions' rusak setelah indeks ${index - 1}.")
            }
        }
    }

    private fun readBalancedJsonValue(reader: PushbackReader): String {
        val sb = StringBuilder(512)
        val first = peekChar(reader)
        if (first == '{' || first == '[') {
            var depth = 0
            var inString = false
            var escaped = false
            while (true) {
                val c = readChar(reader)
                sb.append(c)
                if (inString) {
                    if (escaped) {
                        escaped = false
                    } else if (c == '\\') {
                        escaped = true
                    } else if (c == '"') {
                        inString = false
                    }
                } else {
                    when (c) {
                        '"' -> inString = true
                        '{', '[' -> depth++
                        '}', ']' -> {
                            depth--
                            if (depth == 0) break
                        }
                    }
                }
            }
            return sb.toString()
        }
        return readRawScalar(reader)
    }

    private fun skipJsonValue(reader: PushbackReader) {
        skipWhitespace(reader)
        val c = peekChar(reader)
        when (c) {
            '"' -> readJsonString(reader)
            '{', '[' -> readBalancedJsonValue(reader)
            else -> readRawScalar(reader)
        }
    }

    private fun readJsonString(reader: PushbackReader): String {
        expectChar(reader, '"')
        val sb = StringBuilder()
        while (true) {
            val c = readChar(reader)
            when (c) {
                '"' -> return sb.toString()
                '\\' -> {
                    val esc = readChar(reader)
                    when (esc) {
                        '"' -> sb.append('"')
                        '\\' -> sb.append('\\')
                        '/' -> sb.append('/')
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            val hex = CharArray(4) { readChar(reader) }
                            val code = String(hex).toIntOrNull(16)
                                ?: throw IllegalArgumentException("Escape unicode tidak valid.")
                            sb.append(code.toChar())
                        }
                        else -> sb.append(esc)
                    }
                }
                else -> sb.append(c)
            }
        }
    }

    private fun readRawScalar(reader: PushbackReader): String {
        val sb = StringBuilder()
        while (true) {
            val code = reader.read()
            if (code == -1) break
            val c = code.toChar()
            if (c == ',' || c == '}' || c == ']' || c.isWhitespace()) {
                reader.unread(code)
                break
            }
            sb.append(c)
        }
        return sb.toString().trim()
    }

    private fun skipWhitespace(reader: PushbackReader) {
        while (true) {
            val code = reader.read()
            if (code == -1) return
            val c = code.toChar()
            if (c == '\uFEFF' || c.isWhitespace()) continue
            reader.unread(code)
            return
        }
    }

    private fun peekChar(reader: PushbackReader): Char {
        val code = reader.read()
        if (code == -1) throw IllegalArgumentException("Akhir berkas JSON tak terduga.")
        reader.unread(code)
        return code.toChar()
    }

    private fun readChar(reader: PushbackReader): Char {
        val code = reader.read()
        if (code == -1) throw IllegalArgumentException("Akhir berkas JSON tak terduga.")
        return code.toChar()
    }

    private fun expectChar(reader: PushbackReader, expected: Char) {
        val actual = readChar(reader)
        if (actual != expected) {
            throw IllegalArgumentException("Format JSON tidak valid: diharapkan '$expected', ditemukan '$actual'.")
        }
    }

    private class LimitedInputStream(
        private val delegate: InputStream,
        private val maxBytes: Long,
    ) : InputStream() {
        private var readBytes = 0L

        override fun read(): Int {
            val b = delegate.read()
            if (b != -1) checkLimit(1)
            return b
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            val count = delegate.read(b, off, len)
            if (count > 0) checkLimit(count.toLong())
            return count
        }

        private fun checkLimit(delta: Long) {
            readBytes += delta
            if (readBytes > maxBytes) {
                throw IllegalArgumentException(
                    "Ukuran berkas melebihi batas aman (${maxBytes / (1024 * 1024)} MB).",
                )
            }
        }
    }

    companion object {
        const val DEFAULT_MAX_BYTES: Long = 25L * 1024L * 1024L // 25 MB
    }
}
