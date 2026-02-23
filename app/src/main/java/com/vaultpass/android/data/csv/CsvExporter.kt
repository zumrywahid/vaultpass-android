package com.vaultpass.android.data.csv

import com.vaultpass.android.domain.model.VaultEntry
import java.io.OutputStream
import java.io.OutputStreamWriter
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CsvExporter @Inject constructor() {

    companion object {
        private val HEADERS = listOf(
            "title", "username", "password", "url", "notes", "category",
        )
    }

    fun export(entries: List<VaultEntry>, outputStream: OutputStream) {
        OutputStreamWriter(outputStream, Charsets.UTF_8).use { writer ->
            writer.write(HEADERS.joinToString(","))
            writer.write("\n")

            for (entry in entries) {
                val row = listOf(
                    escapeCsv(entry.title),
                    escapeCsv(entry.username),
                    escapeCsv(entry.password),
                    escapeCsv(entry.url),
                    escapeCsv(entry.notes),
                    escapeCsv(entry.category.name),
                )
                writer.write(row.joinToString(","))
                writer.write("\n")
            }
        }
    }

    private fun escapeCsv(value: String): String {
        val needsQuoting = value.contains(',') ||
            value.contains('"') ||
            value.contains('\n') ||
            value.contains('\r')
        return if (needsQuoting) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }
}
