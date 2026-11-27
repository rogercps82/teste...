package com.example.adx

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AdxForensicExporterTest {

    private lateinit var context: Context
    private lateinit var packagesDir: File

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        packagesDir = File(context.filesDir, "adx_packages").apply {
            if (exists()) deleteRecursively()
            mkdirs()
        }
    }

    @After
    fun tearDown() {
        if (packagesDir.exists()) {
            packagesDir.deleteRecursively()
        }
    }

    private fun createMockAdxZip(
        fileName: String,
        entries: Map<String, ByteArray>
    ): File {
        val file = File(packagesDir, fileName)
        ZipOutputStream(file.outputStream()).use { zos ->
            for ((path, data) in entries) {
                zos.putNextEntry(ZipEntry(path))
                zos.write(data)
                zos.closeEntry()
            }
        }
        return file
    }

    @Test
    fun forensicExporter_extractsValidPackageSuccessfully_andPreservesOriginal() = runBlocking {
        val originalFile = createMockAdxZip(
            "autovex_full_20261124_010000_12345678.adx",
            mapOf(
                "manifest.json" to "{\"protocol_version\":\"1.0\"}".toByteArray(),
                "integrity.json" to "{\"root_digest\":\"abc\"}".toByteArray(),
                "relationships/links.json" to "{\"linkCount\":0}".toByteArray(),
                "attachments/index.json" to "{\"attachmentCount\":0}".toByteArray(),
                "entities/vehicles.json" to "{\"records\":[]}".toByteArray()
            )
        )
        val originalLastModified = originalFile.lastModified()
        val originalLength = originalFile.length()

        val result = AdxForensicExporter.exportForensicAuditZip(context, packagesDir).getOrThrow()

        assertEquals("autovex_full_20261124_010000_12345678.adx", result.originalPackageName)
        assertEquals(originalLength, result.originalPackageSizeBytes)
        assertEquals(originalLastModified, result.originalPackageLastModified)
        assertTrue(result.forensicZipFile.exists())

        // Verify original file is untouched and not modified/deleted/renamed
        assertTrue(originalFile.exists())
        assertEquals(originalLength, originalFile.length())
        assertEquals(originalLastModified, originalFile.lastModified())

        // Inspect forensic zip content
        ZipFile(result.forensicZipFile).use { zf ->
            val entries = zf.entries().asSequence().map { it.name }.toSet()
            assertEquals(
                setOf(
                    "manifest.json",
                    "integrity.json",
                    "relationships/links.json",
                    "attachments/index.json"
                ),
                entries
            )
        }
    }

    @Test
    fun forensicExporter_failsWhenRequiredEntryMissing() = runBlocking {
        createMockAdxZip(
            "autovex_full_missing_entry.adx",
            mapOf(
                "manifest.json" to "{\"protocol_version\":\"1.0\"}".toByteArray(),
                // integrity.json missing
                "relationships/links.json" to "{\"linkCount\":0}".toByteArray(),
                "attachments/index.json" to "{\"attachmentCount\":0}".toByteArray()
            )
        )

        val result = AdxForensicExporter.exportForensicAuditZip(context, packagesDir)
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message?.contains("ausente") == true)
    }

    @Test
    fun forensicExporter_failsWhenNoPackageExists() = runBlocking {
        val result = AdxForensicExporter.exportForensicAuditZip(context, packagesDir)
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message?.contains("Nenhum pacote") == true)
    }
}
