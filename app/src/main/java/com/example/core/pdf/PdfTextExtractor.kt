package com.example.core.pdf

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.util.UUID

data class PdfPageText(
    val pageNumber: Int,
    val text: String
)

data class PdfExtractionResult(
    val fileName: String,
    val sha256: String,
    val pageCount: Int,
    val pages: List<PdfPageText>,
    val tempPdfFile: File?,
    val isImageOnlyOrEmptyText: Boolean
)

/**
 * Extrator local e 100% offline de texto de arquivos PDF usando pdfbox-android.
 * Não realiza OCR em PDFs exclusivamente baseados em imagem; quando detecta ausência
 * de camada textual extraível, informa claramente ao usuário.
 */
object PdfTextExtractor {

    @Volatile
    private var resourceLoaderInitialized = false

    fun ensureInitialized(context: Context) {
        if (!resourceLoaderInitialized) {
            synchronized(this) {
                if (!resourceLoaderInitialized) {
                    runCatching {
                        PDFBoxResourceLoader.init(context.applicationContext)
                    }
                    resourceLoaderInitialized = true
                }
            }
        }
    }

    suspend fun extractFromUri(context: Context, uri: Uri): Result<PdfExtractionResult> =
        withContext(Dispatchers.IO) {
            try {
                ensureInitialized(context)
                val fileName = resolveDisplayName(context, uri)
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: return@withContext Result.failure(
                        IllegalStateException("Não foi possível abrir o arquivo PDF selecionado.")
                    )

                if (bytes.isEmpty()) {
                    return@withContext Result.failure(
                        IllegalArgumentException("O arquivo PDF '$fileName' está vazio.")
                    )
                }

                val tempDir = File(context.cacheDir, "toll_pdf_drafts").apply {
                    if (!exists()) mkdirs()
                }
                val tempFile = File(tempDir, "draft_${UUID.randomUUID()}.pdf").apply {
                    writeBytes(bytes)
                }

                extractFromBytes(
                    bytes = bytes,
                    fileName = fileName,
                    tempPdfFile = tempFile
                ).onFailure {
                    tempFile.delete()
                }
            } catch (e: Exception) {
                Result.failure(
                    IllegalStateException(
                        "Falha ao ler o PDF selecionado: ${e.message ?: "erro desconhecido"}",
                        e
                    )
                )
            }
        }

    fun extractFromBytes(
        bytes: ByteArray,
        fileName: String,
        tempPdfFile: File? = null
    ): Result<PdfExtractionResult> {
        if (bytes.isEmpty()) {
            return Result.failure(IllegalArgumentException("O arquivo PDF '$fileName' está vazio."))
        }
        val sha256 = computeSha256(bytes)
        return try {
            PDDocument.load(ByteArrayInputStream(bytes)).use { document ->
                if (document.isEncrypted) {
                    return Result.failure(
                        IllegalStateException("O PDF '$fileName' está protegido por senha/criptografia.")
                    )
                }
                val pageCount = document.numberOfPages
                if (pageCount <= 0) {
                    return Result.failure(
                        IllegalStateException("O PDF '$fileName' não contém páginas válidas.")
                    )
                }

                val stripper = PDFTextStripper().apply {
                    sortByPosition = true
                }

                val pages = mutableListOf<PdfPageText>()
                for (page in 1..pageCount) {
                    stripper.startPage = page
                    stripper.endPage = page
                    val pageText = stripper.getText(document).orEmpty()
                    pages.add(PdfPageText(pageNumber = page, text = pageText))
                }

                val hasExtractableText = pages.any { it.text.isNotBlank() }
                Result.success(
                    PdfExtractionResult(
                        fileName = fileName,
                        sha256 = sha256,
                        pageCount = pageCount,
                        pages = pages,
                        tempPdfFile = tempPdfFile,
                        isImageOnlyOrEmptyText = !hasExtractableText
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(
                    "Arquivo '$fileName' inválido ou incompatível com leitura PDF local: ${e.message ?: "erro de leitura"}",
                    e
                )
            )
        }
    }

    fun extractFromStream(
        inputStream: InputStream,
        fileName: String
    ): Result<PdfExtractionResult> {
        val bytes = inputStream.readBytes()
        return extractFromBytes(bytes = bytes, fileName = fileName, tempPdfFile = null)
    }

    fun resolveDisplayName(context: Context, uri: Uri): String {
        val queriedName = runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
        }.getOrNull()

        val fallback = uri.lastPathSegment
            ?.substringAfterLast('/')
            ?.substringAfterLast(':')
            ?.takeIf { it.isNotBlank() }
            ?: "extrato_veloe.pdf"

        val resolved = queriedName?.takeIf { it.isNotBlank() } ?: fallback
        return if (resolved.endsWith(".pdf", ignoreCase = true)) resolved else "$resolved.pdf"
    }

    fun computeSha256(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }
}
