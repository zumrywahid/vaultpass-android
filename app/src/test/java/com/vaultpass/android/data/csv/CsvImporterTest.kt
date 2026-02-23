package com.vaultpass.android.data.csv

import com.vaultpass.android.domain.model.EntryCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayInputStream

class CsvImporterTest {

    private lateinit var importer: CsvImporter

    @Before
    fun setup() {
        importer = CsvImporter()
    }

    @Test
    fun `import empty file returns error`() {
        val input = ByteArrayInputStream("".toByteArray())
        val result = importer.importCsv(input, "v1")
        assertTrue(result.entries.isEmpty())
        assertEquals(1, result.errors.size)
        assertTrue(result.errors[0].message.contains("Empty"))
    }

    @Test
    fun `import with missing required headers returns error`() {
        val csv = "title,url\nTest,https://test.com"
        val input = ByteArrayInputStream(csv.toByteArray())
        val result = importer.importCsv(input, "v1")
        assertTrue(result.entries.isEmpty())
        assertEquals(1, result.errors.size)
        assertTrue(result.errors[0].message.contains("Missing required headers"))
    }

    @Test
    fun `import valid CSV parses entries correctly`() {
        val csv = """
            title,username,password,url,notes,category
            GitHub,user@test.com,secret123,https://github.com,My GitHub,LOGIN
        """.trimIndent()
        val input = ByteArrayInputStream(csv.toByteArray())
        val result = importer.importCsv(input, "v1")
        assertEquals(1, result.entries.size)
        assertEquals(0, result.errors.size)
        val entry = result.entries[0]
        assertEquals("GitHub", entry.title)
        assertEquals("user@test.com", entry.username)
        assertEquals("secret123", entry.password)
        assertEquals("https://github.com", entry.url)
        assertEquals("My GitHub", entry.notes)
        assertEquals(EntryCategory.LOGIN, entry.category)
        assertEquals("v1", entry.vaultId)
    }

    @Test
    fun `import with quoted fields handles commas`() {
        val csv = """
            title,username,password
            "Test, Entry",user,pass
        """.trimIndent()
        val input = ByteArrayInputStream(csv.toByteArray())
        val result = importer.importCsv(input, "v1")
        assertEquals(1, result.entries.size)
        assertEquals("Test, Entry", result.entries[0].title)
    }

    @Test
    fun `import with escaped quotes`() {
        val csv = "title,username,password\n\"Test \"\"Entry\"\"\",user,pass"
        val input = ByteArrayInputStream(csv.toByteArray())
        val result = importer.importCsv(input, "v1")
        assertEquals(1, result.entries.size)
        assertEquals("Test \"Entry\"", result.entries[0].title)
    }

    @Test
    fun `import with missing optional columns uses defaults`() {
        val csv = """
            title,username,password
            Test,user,pass
        """.trimIndent()
        val input = ByteArrayInputStream(csv.toByteArray())
        val result = importer.importCsv(input, "v1")
        assertEquals(1, result.entries.size)
        assertEquals("", result.entries[0].url)
        assertEquals("", result.entries[0].notes)
        assertEquals(EntryCategory.LOGIN, result.entries[0].category)
    }

    @Test
    fun `import with blank title skips row`() {
        val csv = """
            title,username,password
            ,user,pass
        """.trimIndent()
        val input = ByteArrayInputStream(csv.toByteArray())
        val result = importer.importCsv(input, "v1")
        assertEquals(0, result.entries.size)
        assertEquals(1, result.errors.size)
        assertTrue(result.errors[0].message.contains("Title"))
    }

    @Test
    fun `import with unknown category defaults to LOGIN`() {
        val csv = """
            title,username,password,category
            Test,user,pass,UNKNOWN_CATEGORY
        """.trimIndent()
        val input = ByteArrayInputStream(csv.toByteArray())
        val result = importer.importCsv(input, "v1")
        assertEquals(1, result.entries.size)
        assertEquals(EntryCategory.LOGIN, result.entries[0].category)
    }

    @Test
    fun `import multiple entries`() {
        val csv = """
            title,username,password,url
            GitHub,user1,pass1,https://github.com
            GitLab,user2,pass2,https://gitlab.com
            Bitbucket,user3,pass3,https://bitbucket.org
        """.trimIndent()
        val input = ByteArrayInputStream(csv.toByteArray())
        val result = importer.importCsv(input, "v1")
        assertEquals(3, result.entries.size)
        assertEquals(0, result.errors.size)
        assertEquals(3, result.totalRows)
    }

    @Test
    fun `import skips empty lines`() {
        val csv = "title,username,password\nTest,user,pass\n\n\n"
        val input = ByteArrayInputStream(csv.toByteArray())
        val result = importer.importCsv(input, "v1")
        assertEquals(1, result.entries.size)
    }

    @Test
    fun `import with CREDIT_CARD category`() {
        val csv = """
            title,username,password,category
            Visa,1234,pass,CREDIT_CARD
        """.trimIndent()
        val input = ByteArrayInputStream(csv.toByteArray())
        val result = importer.importCsv(input, "v1")
        assertEquals(EntryCategory.CREDIT_CARD, result.entries[0].category)
    }

    @Test
    fun `parseCsvLine handles simple values`() {
        val fields = importer.parseCsvLine("a,b,c")
        assertEquals(listOf("a", "b", "c"), fields)
    }

    @Test
    fun `parseCsvLine handles quoted values`() {
        val fields = importer.parseCsvLine("\"a,b\",c,d")
        assertEquals(listOf("a,b", "c", "d"), fields)
    }

    @Test
    fun `parseCsvLine handles escaped quotes`() {
        val fields = importer.parseCsvLine("\"a\"\"b\",c")
        assertEquals(listOf("a\"b", "c"), fields)
    }

    @Test
    fun `roundtrip export then import preserves data`() {
        val csv = """
            title,username,password,url,notes,category
            GitHub,user@test.com,secret123,https://github.com,My Notes,LOGIN
        """.trimIndent()
        val importResult = importer.importCsv(ByteArrayInputStream(csv.toByteArray()), "v1")
        assertEquals(1, importResult.entries.size)

        val entry = importResult.entries[0]
        val exporter = CsvExporter()
        val output = java.io.ByteArrayOutputStream()
        exporter.export(listOf(entry), output)

        val reimported = importer.importCsv(ByteArrayInputStream(output.toByteArray()), "v2")
        assertEquals(1, reimported.entries.size)
        assertEquals(entry.title, reimported.entries[0].title)
        assertEquals(entry.username, reimported.entries[0].username)
        assertEquals(entry.password, reimported.entries[0].password)
        assertEquals(entry.url, reimported.entries[0].url)
        assertEquals(entry.notes, reimported.entries[0].notes)
        assertEquals(entry.category, reimported.entries[0].category)
    }
}
