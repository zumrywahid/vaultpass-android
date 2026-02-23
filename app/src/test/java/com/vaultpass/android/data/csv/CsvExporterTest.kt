package com.vaultpass.android.data.csv

import com.vaultpass.android.domain.model.EntryCategory
import com.vaultpass.android.domain.model.VaultEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayOutputStream

class CsvExporterTest {

    private lateinit var exporter: CsvExporter

    @Before
    fun setup() {
        exporter = CsvExporter()
    }

    @Test
    fun `export empty list produces headers only`() {
        val output = ByteArrayOutputStream()
        exporter.export(emptyList(), output)
        val result = output.toString(Charsets.UTF_8.name())
        assertEquals("title,username,password,url,notes,category\n", result)
    }

    @Test
    fun `export single entry produces correct CSV`() {
        val entry = VaultEntry(
            vaultId = "v1",
            title = "GitHub",
            username = "user@test.com",
            password = "secret123",
            url = "https://github.com",
            notes = "My GitHub",
            category = EntryCategory.LOGIN,
        )
        val output = ByteArrayOutputStream()
        exporter.export(listOf(entry), output)
        val lines = output.toString(Charsets.UTF_8.name()).lines()
        assertEquals("title,username,password,url,notes,category", lines[0])
        assertEquals("GitHub,user@test.com,secret123,https://github.com,My GitHub,LOGIN", lines[1])
    }

    @Test
    fun `export escapes commas in values`() {
        val entry = VaultEntry(
            vaultId = "v1",
            title = "Test, Entry",
            username = "user",
            password = "pass",
        )
        val output = ByteArrayOutputStream()
        exporter.export(listOf(entry), output)
        val result = output.toString(Charsets.UTF_8.name())
        assertTrue(result.contains("\"Test, Entry\""))
    }

    @Test
    fun `export escapes quotes in values`() {
        val entry = VaultEntry(
            vaultId = "v1",
            title = "Test \"Entry\"",
            username = "user",
            password = "pass",
        )
        val output = ByteArrayOutputStream()
        exporter.export(listOf(entry), output)
        val result = output.toString(Charsets.UTF_8.name())
        assertTrue(result.contains("\"Test \"\"Entry\"\"\""))
    }

    @Test
    fun `export escapes newlines in values`() {
        val entry = VaultEntry(
            vaultId = "v1",
            title = "Test",
            username = "user",
            password = "pass",
            notes = "Line1\nLine2",
        )
        val output = ByteArrayOutputStream()
        exporter.export(listOf(entry), output)
        val result = output.toString(Charsets.UTF_8.name())
        assertTrue(result.contains("\"Line1\nLine2\""))
    }

    @Test
    fun `export multiple entries produces correct row count`() {
        val entries = (1..5).map {
            VaultEntry(
                vaultId = "v1",
                title = "Entry $it",
                username = "user$it",
                password = "pass$it",
            )
        }
        val output = ByteArrayOutputStream()
        exporter.export(entries, output)
        val lines = output.toString(Charsets.UTF_8.name()).lines().filter { it.isNotEmpty() }
        assertEquals(6, lines.size) // 1 header + 5 entries
    }
}
