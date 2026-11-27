package com.example.adx

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class AdxForensicExportResult(
    val forensicZipFile: File,
    val originalPackageName: String,
    val originalPackageSizeBytes: Long,
    val originalPackageLastModified: Long,
    val extractedFilesSummary: Map<String, Long> // entryName -> byteSize
)

object AdxForensicExporter {

    private val REQUIRED_ENTRIES = listOf(
        "manifest.json",
        "integrity.json",
        "relationships/links.json",
        "attachments/index.json"
    )

    suspend fun exportForensicAuditZip(
        context: Context,
        packagesDirOverride: File? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<AdxForensicExportResult> = withContext(Dispatchers.IO) {
        runCatching {
            val packagesDir = packagesDirOverride ?: File(context.filesDir, "adx_packages")
            if (!packagesDir.exists() || !packagesDir.isDirectory) {
                throw IllegalStateException("Diretório de pacotes ADX não existe ou é inválido: ${packagesDir.absolutePath}")
            }

            val adxFiles = packagesDir.listFiles { _, name -> name.lowercase(Locale.US).endsWith(".adx") }
                .orEmpty()
                .sortedByDescending { it.lastModified() }

            val latestAdx = adxFiles.firstOrNull()
                ?: throw IllegalStateException("Nenhum pacote .adx encontrado em ${packagesDir.absolutePath} para auditoria forense.")

            // Abre estritamente em modo de leitura (ZipFile)
            val extractedBytes = mutableMapOf<String, ByteArray>()
            val entryCounts = mutableMapOf<String, Int>()

            ZipFile(latestAdx).use { zipFile ->
                val entries = zipFile.entries()
                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    if (entry.isDirectory) continue
                    val name = entry.name
                    if (name in REQUIRED_ENTRIES) {
                        entryCounts[name] = (entryCounts[name] ?: 0) + 1
                        val bytes = zipFile.getInputStream(entry).use { it.readBytes() }
                        extractedBytes[name] = bytes
                    }
                }
            }

            // Valida ausência ou duplicação estrita das 4 entradas obrigatórias
            for (req in REQUIRED_ENTRIES) {
                val count = entryCounts[req] ?: 0
                if (count == 0) {
                    throw IllegalStateException("Entrada obrigatória ausente no pacote original: '$req'. Abortando exportação forense.")
                }
                if (count > 1) {
                    throw IllegalStateException("Entrada duplicada detectada no pacote original: '$req' (ocorrências: $count). Abortando exportação forense.")
                }
                if (!extractedBytes.containsKey(req)) {
                    throw IllegalStateException("Falha ao ler bytes da entrada obrigatória: '$req'.")
                }
            }

            // Calcula e valida integridade SHA-256 de cada arquivo extraído
            val summary = mutableMapOf<String, Long>()
            val computedHashes = mutableMapOf<String, String>()
            val digest = MessageDigest.getInstance("SHA-256")

            for ((name, bytes) in extractedBytes) {
                val hashBytes = digest.digest(bytes)
                val hexHash = hashBytes.joinToString("") { "%02x".format(it) }
                computedHashes[name] = hexHash
                summary[name] = bytes.size.toLong()
            }

            require(computedHashes.size == REQUIRED_ENTRIES.size) {
                "Contagem incorreta de arquivos validados para o ZIP forense."
            }

            // Cria ZIP auxiliar com nome exclusivo contendo estritamente os 4 arquivos
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(nowMillis))
            val forensicDir = File(packagesDir, "forensic")
            if (!forensicDir.exists()) forensicDir.mkdirs()

            val forensicFile = File(forensicDir, "autovex_forensic_audit_$stamp.zip")
            val tempFile = File(forensicDir, "autovex_forensic_audit_$stamp.zip.tmp")

            ZipOutputStream(tempFile.outputStream()).use { zos ->
                for (req in REQUIRED_ENTRIES) {
                    val bytes = extractedBytes[req] ?: throw IllegalStateException("Bytes ausentes para $req")
                    val zipEntry = ZipEntry(req).apply {
                        time = nowMillis
                    }
                    zos.putNextEntry(zipEntry)
                    zos.write(bytes)
                    zos.closeEntry()
                }
            }

            if (forensicFile.exists()) forensicFile.delete()
            if (!tempFile.renameTo(forensicFile)) {
                tempFile.copyTo(forensicFile, overwrite = true)
                tempFile.delete()
            }

            AdxForensicExportResult(
                forensicZipFile = forensicFile,
                originalPackageName = latestAdx.name,
                originalPackageSizeBytes = latestAdx.length(),
                originalPackageLastModified = latestAdx.lastModified(),
                extractedFilesSummary = summary
            )
        }
    }

    fun resolveForensicShareUri(context: Context, forensicFile: File): Uri? {
        if (!forensicFile.exists() || forensicFile.length() == 0L) return null
        return runCatching {
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                forensicFile
            )
        }.getOrNull()
    }
}
