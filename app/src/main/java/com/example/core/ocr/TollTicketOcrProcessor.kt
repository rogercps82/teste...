package com.example.core.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.domain.model.TollManualField
import com.example.domain.model.TollOcrStatus
import com.example.domain.model.TollTicketOcrResult
import com.example.domain.model.TollTicketTextParser
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Processador OCR 100% offline para leitura transitória de tickets de pedágio via ML Kit.
 *
 * Política estrita de retenção zero e economia de memória (2 GB RAM):
 * - Redimensiona a imagem na decodificação (máx. 1600 px no maior lado).
 * - Recicla todos os Bitmaps imediatamente após o reconhecimento.
 * - Exclui qualquer arquivo temporário de câmera em bloco finally, no cancelamento ou limpeza do ViewModel.
 * - Nunca persiste a fotografia, URI ou texto bruto do ticket em Room, arquivos permanentes ou backups.
 */
object TollTicketOcrProcessor {

    private const val OCR_TEMP_DIR = "ocr_temp"
    private const val MAX_BITMAP_SIDE_PX = 1600

    fun getTempOcrDir(context: Context): File {
        return File(context.cacheDir, OCR_TEMP_DIR).apply {
            if (!exists()) mkdirs()
        }
    }

    fun createTempCameraCaptureTarget(context: Context): Pair<File, Uri> {
        cleanupAllTempOcrFiles(context)
        val dir = getTempOcrDir(context)
        val tempFile = File.createTempFile("toll_ticket_", ".jpg", dir)
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            tempFile
        )
        return tempFile to uri
    }

    fun cleanupTempFile(file: File?) {
        if (file == null) return
        runCatching {
            if (file.exists()) {
                file.delete()
            }
        }
    }

    fun cleanupAllTempOcrFiles(context: Context) {
        runCatching {
            val dir = File(context.cacheDir, OCR_TEMP_DIR)
            if (dir.exists()) {
                dir.listFiles()?.forEach { child ->
                    runCatching { child.deleteRecursively() }
                }
            }
        }
    }

    suspend fun processImageUri(
        context: Context,
        uri: Uri,
        deleteTempFileAfter: File? = null,
        onStageChanged: (TollOcrStatus) -> Unit = {}
    ): TollTicketOcrResult = withContext(Dispatchers.IO) {
        var decodedBitmap: Bitmap? = null
        var orientedBitmap: Bitmap? = null
        var imageAccessed = true
        var decodeCompleted = true

        try {
            withContext(Dispatchers.Main) {
                onStageChanged(TollOcrStatus.PREPARING_IMAGE)
            }

            decodedBitmap = try {
                decodeDownsampledBitmap(context, uri)
            } catch (_: SecurityException) {
                imageAccessed = false
                null
            } catch (_: java.io.FileNotFoundException) {
                imageAccessed = false
                null
            } catch (_: Exception) {
                decodeCompleted = false
                null
            }

            if (!imageAccessed) {
                return@withContext TollTicketTextParser.parseRecognizedText(
                    rawText = "",
                    imageAccessed = false,
                    decodeCompleted = false,
                    ocrExecuted = false
                )
            }

            if (decodedBitmap == null) {
                return@withContext TollTicketTextParser.parseRecognizedText(
                    rawText = "",
                    imageAccessed = true,
                    decodeCompleted = false,
                    ocrExecuted = false
                )
            }

            val rotationDegrees = readExifRotationDegrees(context, uri)
            orientedBitmap = if (rotationDegrees != 0) {
                rotateBitmap(decodedBitmap, rotationDegrees)
            } else {
                decodedBitmap
            }

            if (orientedBitmap !== decodedBitmap && !decodedBitmap.isRecycled) {
                decodedBitmap.recycle()
                decodedBitmap = null
            }

            withContext(Dispatchers.Main) {
                onStageChanged(TollOcrStatus.READING_TEXT)
            }

            val recognizedText = runMlKitTextRecognition(orientedBitmap)
            TollTicketTextParser.parseRecognizedText(
                rawText = recognizedText,
                imageAccessed = true,
                decodeCompleted = true,
                ocrExecuted = true
            )
        } catch (e: Exception) {
            TollTicketTextParser.parseRecognizedText(
                rawText = "",
                imageAccessed = imageAccessed,
                decodeCompleted = decodeCompleted,
                ocrExecuted = false,
                exception = e
            )
        } finally {
            runCatching {
                if (orientedBitmap != null && !orientedBitmap.isRecycled) {
                    orientedBitmap.recycle()
                }
            }
            runCatching {
                if (decodedBitmap != null && !decodedBitmap.isRecycled) {
                    decodedBitmap.recycle()
                }
            }
            cleanupTempFile(deleteTempFileAfter)
        }
    }

    private fun decodeDownsampledBitmap(context: Context, uri: Uri): Bitmap? {
        val boundsOptions = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOptions)
        } ?: return null

        val outWidth = boundsOptions.outWidth
        val outHeight = boundsOptions.outHeight
        if (outWidth <= 0 || outHeight <= 0) return null

        var sampleSize = 1
        while ((outWidth / sampleSize) > MAX_BITMAP_SIDE_PX || (outHeight / sampleSize) > MAX_BITMAP_SIDE_PX) {
            sampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = sampleSize.coerceAtLeast(1)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        }
    }

    private fun readExifRotationDegrees(context: Context, uri: Uri): Int {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270
                    else -> 0
                }
            } ?: 0
        }.getOrDefault(0)
    }

    private fun rotateBitmap(source: Bitmap, degrees: Int): Bitmap {
        val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }

    private suspend fun runMlKitTextRecognition(bitmap: Bitmap): String {
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val inputImage = InputImage.fromBitmap(bitmap, 0)
        return try {
            suspendCancellableCoroutine { cont ->
                recognizer.process(inputImage)
                    .addOnSuccessListener { visionText ->
                        if (cont.isActive) {
                            cont.resume(visionText.text.orEmpty())
                        }
                    }
                    .addOnFailureListener { exc ->
                        if (cont.isActive) {
                            cont.resumeWithException(exc)
                        }
                    }
            }
        } finally {
            runCatching { recognizer.close() }
        }
    }
}
