package com.xiaoying.journal

import android.content.res.AssetManager
import android.database.sqlite.SQLiteDatabase
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.text.Normalizer
import java.util.stream.Collectors
import java.util.zip.GZIPInputStream
import org.json.JSONArray
import org.json.JSONObject

class JournalDictionaryLookup(
    private val assets: AssetManager,
    private val databaseFile: File,
) {
    @Volatile
    private var database: SQLiteDatabase? = null

    fun lookup(rawTerm: String): JSONObject {
        val term = cleanTerm(rawTerm)
        require(term.isNotBlank()) {
            "Enter a Chinese character, word, or idiom."
        }
        require(term.codePointCount(0, term.length) <= MAX_TERM_LENGTH) {
            "Dictionary lookups support up to $MAX_TERM_LENGTH characters."
        }
        synchronized(this) {
            val db = ensureDatabase()
            val entry = findEntry(db, term)
                ?: throw IllegalArgumentException(
                    "No local dictionary entry was found.",
                )
            val definitions = splitDefinitions(entry.explanation)
            require(definitions.isNotEmpty()) {
                "The local dictionary entry has no readable definition."
            }
            val details = JSONArray()
            addDetail(details, "部首", entry.radicals)
            addDetail(details, "笔画", entry.strokes)
            addDetail(details, "出处", entry.derivation)
            addDetail(details, "例句", entry.example)
            val matchedWithin = entry.normalized != term
            return JSONObject()
                .put("term", entry.headword)
                .put("title", entry.headword)
                .put("inputTerm", term)
                .put("matchedWithin", matchedWithin)
                .put(
                    "matchNote",
                    if (matchedWithin) {
                        "Matched \"${entry.headword}\" within \"$term\""
                    } else {
                        ""
                    },
                )
                .put(
                    "pinyin",
                    lookupPinyin(
                        db = db,
                        normalized = entry.normalized,
                        direct = entry.pinyin,
                    ),
                )
                .put(
                    "partOfSpeech",
                    when (entry.kind) {
                        "character" -> "汉字"
                        "idiom" -> "成语"
                        else -> "词语"
                    },
                )
                .put("definitions", JSONArray(definitions))
                .put("details", details)
                .put("source", "Local Chinese Dictionary")
                .put("license", "chinese-xinhua · CC-CEDICT")
                .put("offline", true)
        }
    }

    private fun findEntry(
        db: SQLiteDatabase,
        term: String,
    ): Entry? = exactEntry(db, term) ?: containedEntry(db, term)

    private fun exactEntry(
        db: SQLiteDatabase,
        term: String,
    ): Entry? = db.query(
        "entries",
        COLUMNS,
        "normalized = ?",
        arrayOf(term),
        null,
        null,
        KIND_ORDER,
        "1",
    ).use { cursor ->
        if (cursor.moveToFirst()) cursor.toEntry() else null
    }

    private fun containedEntry(
        db: SQLiteDatabase,
        term: String,
    ): Entry? {
        val candidates = containedCandidates(term)
        if (candidates.isEmpty()) return null
        val placeholders = candidates.joinToString(",") { "?" }
        return db.rawQuery(
            """
            SELECT headword, normalized, kind, pinyin, explanation,
                   radicals, strokes, derivation, example
            FROM entries
            WHERE normalized IN ($placeholders)
            ORDER BY length(normalized) DESC,
                     CASE kind
                       WHEN 'idiom' THEN 0
                       WHEN 'character' THEN 1
                       ELSE 2
                     END,
                     instr(?, normalized),
                     normalized
            LIMIT 1
            """.trimIndent(),
            (candidates + term).toTypedArray(),
        ).use { cursor ->
            if (cursor.moveToFirst()) cursor.toEntry() else null
        }
    }

    private fun containedCandidates(term: String): List<String> {
        val characters = term.codePoints().toArray()
        val candidates = linkedSetOf<String>()
        for (start in characters.indices) {
            for (end in (start + 1)..characters.size) {
                val candidate = String(characters, start, end - start)
                if (candidate.isNotBlank() && candidate != term) {
                    candidates += candidate
                }
            }
        }
        return candidates.toList()
    }

    private fun android.database.Cursor.toEntry(): Entry = Entry(
        headword = getString(getColumnIndexOrThrow("headword")),
        normalized = getString(getColumnIndexOrThrow("normalized")),
        kind = getString(getColumnIndexOrThrow("kind")),
        pinyin = getString(getColumnIndexOrThrow("pinyin")),
        explanation = getString(getColumnIndexOrThrow("explanation")),
        radicals = getString(getColumnIndexOrThrow("radicals")),
        strokes = getString(getColumnIndexOrThrow("strokes")),
        derivation = getString(getColumnIndexOrThrow("derivation")),
        example = getString(getColumnIndexOrThrow("example")),
    )

    private fun lookupPinyin(
        db: SQLiteDatabase,
        normalized: String,
        direct: String,
    ): String {
        direct.trim()
            .takeIf(String::isNotBlank)
            ?.let { return it }
        runCatching {
            db.query(
                "pronunciations",
                arrayOf("pinyin"),
                "normalized = ?",
                arrayOf(normalized),
                null,
                null,
                null,
                "1",
            ).use { cursor ->
                if (cursor.moveToFirst()) {
                    return cursor.getString(0)
                        .trim()
                        .takeIf(String::isNotBlank)
                        ?: return@use null
                }
                null
            }
        }.getOrNull()?.let { return it }
        return normalized.codePoints()
            .mapToObj { codePoint ->
                runCatching {
                    db.query(
                        "entries",
                        arrayOf("pinyin"),
                        "normalized = ? AND kind = ?",
                        arrayOf(
                            String(Character.toChars(codePoint)),
                            "character",
                        ),
                        null,
                        null,
                        null,
                        "1",
                    ).use { cursor ->
                        if (cursor.moveToFirst()) {
                            cursor.getString(0)
                                .substringBefore(',')
                                .trim()
                        } else {
                            ""
                        }
                    }
                }.getOrDefault("")
            }
            .filter(String::isNotBlank)
            .collect(Collectors.toList())
            .joinToString(" ")
    }

    private fun ensureDatabase(): SQLiteDatabase {
        database?.let { return it }
        if (!databaseFile.isFile || databaseFile.length() == 0L) {
            installDatabase()
        }
        val opened = runCatching {
            SQLiteDatabase.openDatabase(
                databaseFile.absolutePath,
                null,
                SQLiteDatabase.OPEN_READONLY,
            )
        }.getOrElse {
            databaseFile.delete()
            installDatabase()
            SQLiteDatabase.openDatabase(
                databaseFile.absolutePath,
                null,
                SQLiteDatabase.OPEN_READONLY,
            )
        }
        database = opened
        return opened
    }

    private fun installDatabase() {
        databaseFile.parentFile?.mkdirs()
        val temporary = File(
            databaseFile.parentFile,
            databaseFile.name + ".tmp",
        )
        temporary.delete()
        val raw = runCatching {
            assets.open(DICTIONARY_ASSET_GZ)
        }.getOrElse {
            assets.open(DICTIONARY_ASSET)
        }
        BufferedInputStream(raw).use { input ->
            input.mark(2)
            val first = input.read()
            val second = input.read()
            input.reset()
            FileOutputStream(temporary).use { output ->
                if (first == 0x1f && second == 0x8b) {
                    GZIPInputStream(input).copyTo(
                        output,
                        1024 * 1024,
                    )
                } else {
                    input.copyTo(output, 1024 * 1024)
                }
            }
        }
        if (!temporary.renameTo(databaseFile)) {
            temporary.copyTo(databaseFile, overwrite = true)
            temporary.delete()
        }
    }

    companion object {
        private const val MAX_TERM_LENGTH = 40
        private const val DICTIONARY_ASSET_GZ =
            "journal-dictionary.sqlite.gz"
        private const val DICTIONARY_ASSET =
            "journal-dictionary.sqlite"
        private val COLUMNS = arrayOf(
            "headword",
            "normalized",
            "kind",
            "pinyin",
            "explanation",
            "radicals",
            "strokes",
            "derivation",
            "example",
        )
        private val KIND_ORDER = """
            CASE kind
              WHEN 'idiom' THEN 0
              WHEN 'character' THEN 1
              ELSE 2
            END
""".trimIndent()
        private val IGNORED_TERM_CHARACTERS =
            Regex("""[\s\p{P}\p{S}]""")
        private val NUMBERED_LINE = Regex(
            """^\s*(?:\d+[.、]|[①-⑳]|⒈|⒉|⒊|⒋)\s*""",
        )

        fun cleanTerm(value: String): String =
            Normalizer.normalize(value, Normalizer.Form.NFKC)
                .replace(IGNORED_TERM_CHARACTERS, "")

        fun splitDefinitions(value: String): List<String> =
            value
                .replace("\r\n", "\n")
                .replace('\r', '\n')
                .split(Regex("""\n+"""))
                .map { line ->
                    line.replace(NUMBERED_LINE, "")
                        .replace(Regex("""\s+"""), " ")
                        .trim()
                }
                .filter(String::isNotBlank)
                .distinct()
                .take(6)
                .map { it.take(700) }

        private fun addDetail(
            target: JSONArray,
            label: String,
            raw: String?,
        ) {
            val value = raw.orEmpty()
                .replace(Regex("""\s+"""), " ")
                .trim()
            if (value.isNotBlank() && value != "无") {
                target.put(
                    JSONObject()
                        .put("label", label)
                        .put("text", value.take(700)),
                )
            }
        }
    }

    private data class Entry(
        val headword: String,
        val normalized: String,
        val kind: String,
        val pinyin: String,
        val explanation: String,
        val radicals: String,
        val strokes: String,
        val derivation: String,
        val example: String,
    )
}
