package com.vaultpass.android.data.csv

import com.vaultpass.android.domain.model.EntryCategory
import com.vaultpass.android.domain.model.VaultEntry
import java.io.InputStream
import java.io.InputStreamReader
import javax.inject.Inject
import javax.inject.Singleton

data class CsvImportResult(
    val entries: List<VaultEntry>,
    val errors: List<CsvImportError>,
    val totalRows: Int,
)

data class CsvImportError(
    val row: Int,
    val message: String,
)

@Singleton
class CsvImporter @Inject constructor() {

    companion object {
        private val REQUIRED_HEADERS = setOf("title", "username", "password")
        private val ALL_HEADERS = setOf("title", "username", "password", "url", "notes", "category")
    }

    fun importCsv(inputStream: InputStream, vaultId: String): CsvImportResult {
        val entries = mutableListOf<VaultEntry>()
        val errors = mutableListOf<CsvImportError>()
        var totalRows = 0

        InputStreamReader(inputStream, Charsets.UTF_8).use { reader ->
            val lines = reader.readLines()
            if (lines.isEmpty()) {
                return CsvImportResult(entries, listOf(CsvImportError(0, "Empty file")), 0)
            }

            val headers = parseCsvLine(lines[0]).map { it.lowercase().trim() }
            val headerIndices = ALL_HEADERS.associateWith { headers.indexOf(it) }

            val missingRequired = REQUIRED_HEADERS.filter { headerIndices[it] == -1 }
            if (missingRequired.isNotEmpty()) {
                return CsvImportResult(
                    entries,
                    listOf(CsvImportError(0, "Missing required headers: ${missingRequired.joinToString()}")),
                    0,
                )
            }

            for (i in 1 until lines.size) {
                val line = lines[i].trim()
                if (line.isEmpty()) continue
                totalRows++

                try {
                    val fields = parseCsvLine(line)
                    val entry = VaultEntry(
                        vaultId = vaultId,
                        title = getField(fields, headerIndices["title"]!!),
                        username = getField(fields, headerIndices["username"]!!),
                        password = getField(fields, headerIndices["password"]!!),
                        url = getField(fields, headerIndices["url"] ?: -1),
                        notes = getField(fields, headerIndices["notes"] ?: -1),
                        category = parseCategory(getField(fields, headerIndices["category"] ?: -1)),
                    )

                    if (entry.title.isBlank()) {
                        errors.add(CsvImportError(i + 1, "Title is required"))
                        continue
                    }

                    entries.add(entry)
                } catch (e: Exception) {
                    errors.add(CsvImportError(i + 1, "Parse error: ${e.message}"))
                }
            }
        }

        return CsvImportResult(entries, errors, totalRows)
    }

    private fun getField(fields: List<String>, index: Int): String {
        return if (index in fields.indices) fields[index] else ""
    }

    private fun parseCategory(value: String): EntryCategory {
        return try {
            if (value.isBlank()) EntryCategory.LOGIN
            else EntryCategory.valueOf(value.uppercase())
        } catch (_: IllegalArgumentException) {
            EntryCategory.LOGIN
        }
    }

    internal fun parseCsvLine(line: String): List<String> {
        val fields = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0

        while (i < line.length) {
            val c = line[i]
            when {
                inQuotes -> {
                    if (c == '"') {
                        if (i + 1 < line.length && line[i + 1] == '"') {
                            current.append('"')
                            i++
                        } else {
                            inQuotes = false
                        }
                    } else {
                        current.append(c)
                    }
                }
                c == '"' -> inQuotes = true
                c == ',' -> {
                    fields.add(current.toString())
                    current.clear()
                }
                else -> current.append(c)
            }
            i++
        }
        fields.add(current.toString())
        return fields
    }
}
