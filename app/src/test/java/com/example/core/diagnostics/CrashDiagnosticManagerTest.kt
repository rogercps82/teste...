package com.example.core.diagnostics

import android.app.Application
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.features.opening.SmartOpeningScreen
import com.example.features.opening.SmartOpeningUiState
import com.example.ui.theme.AutovexTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class, qualifiers = "w412dp-h915dp")
class CrashDiagnosticManagerTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        CrashDiagnosticManager.resetForTesting()
        CrashDiagnosticManager.clearReports(context)
    }

    @After
    fun tearDown() {
        CrashDiagnosticManager.resetForTesting()
        CrashDiagnosticManager.clearReports(context)
    }

    @Test
    fun uncaughtExceptionHandler_capturesFullDetails_logsWithExclusiveTag_persistsPrivately_andDelegatesToPreviousHandler() {
        val delegatedThread = AtomicReference<Thread?>()
        val delegatedThrowable = AtomicReference<Throwable?>()
        val loggedEntries = mutableListOf<Pair<String, String>>()

        val previousHandler = Thread.UncaughtExceptionHandler { thread, throwable ->
            delegatedThread.set(thread)
            delegatedThrowable.set(throwable)
        }

        val handler = CrashDiagnosticManager.AutovexUncaughtExceptionHandler(
            context = context,
            previousHandler = previousHandler,
            logger = { tag, msg -> loggedEntries.add(tag to msg) },
            clockMs = { 1_763_830_800_000L }
        )

        val rootCause = IllegalArgumentException("Canvas draw parameter invalid on Android 11")
        val middleCause = IllegalStateException("Cockpit render failure", rootCause)
        val topException = RuntimeException("Uncaught Cockpit crash", middleCause).apply {
            addSuppressed(UnsupportedOperationException("Suppressed shader error"))
        }

        val workerThread = Thread("CockpitRenderThread")
        handler.uncaughtException(workerThread, topException)

        // 1. Delegou obrigatoriamente ao handler original (nunca silencia!)
        assertEquals(workerThread, delegatedThread.get())
        assertEquals(topException, delegatedThrowable.get())

        // 2. Logou com a tag exclusiva AUTOVEX_CRASH_DIAGNOSTIC
        assertTrue(loggedEntries.isNotEmpty())
        assertTrue(loggedEntries.all { it.first == CrashDiagnosticManager.LOG_TAG })
        val fullLoggedText = loggedEntries.joinToString("\n") { it.second }
        assertTrue(fullLoggedText.contains("CockpitRenderThread"))
        assertTrue(fullLoggedText.contains("Uncaught Cockpit crash"))

        // 3. Gravou no arquivo interno privado do app
        assertTrue(CrashDiagnosticManager.hasSavedReport(context))
        val savedReport = CrashDiagnosticManager.readLatestReport(context)
        assertNotNull(savedReport)
        val text = savedReport!!

        assertTrue(text.contains("Data/Horario (Local):"))
        assertTrue(text.contains("Data/Horario (ISO):"))
        assertTrue(text.contains("Nome da Thread:       CockpitRenderThread"))
        assertTrue(text.contains("Tipo da Excecao:      java.lang.RuntimeException"))
        assertTrue(text.contains("Mensagem:             Uncaught Cockpit crash"))
        assertTrue(text.contains("Tipo da Causa Raiz:   java.lang.IllegalArgumentException"))
        assertTrue(text.contains("Mensagem Causa Raiz:  Canvas draw parameter invalid on Android 11"))
        assertTrue(text.contains("Cockpit render failure"))
        assertTrue(text.contains("[Suprimida #1] java.lang.UnsupportedOperationException"))
        assertTrue(text.contains("[STACK TRACE COMPLETA]"))
        assertTrue(text.contains("Versao do App:"))
        assertTrue(text.contains("Versao do Android:    Android"))
        assertTrue(text.contains("API 30"))

        val metadata = CrashDiagnosticManager.getLatestReportMetadata(context)
        assertNotNull(metadata)
        assertTrue(metadata!!.exceptionSummary.contains("java.lang.RuntimeException"))
    }

    @Test
    fun uncaughtExceptionHandler_stillDelegatesToPreviousHandler_whenFileWriteFails() {
        val delegated = AtomicBoolean(false)
        val loggedCount = mutableListOf<String>()

        // Cria um arquivo regular no caminho esperado como diretório para forçar falha de escrita
        val blockingFile = File(context.cacheDir, "not_a_directory_crash_test").apply {
            writeText("blocker")
        }

        val handler = CrashDiagnosticManager.AutovexUncaughtExceptionHandler(
            context = context,
            previousHandler = Thread.UncaughtExceptionHandler { _, _ -> delegated.set(true) },
            directoryProvider = { blockingFile },
            logger = { tag, _ -> loggedCount.add(tag) }
        )

        handler.uncaughtException(Thread.currentThread(), IllegalStateException("Simulated crash"))

        assertTrue("Original handler must always be invoked even if file I/O fails", delegated.get())
        assertTrue(loggedCount.contains(CrashDiagnosticManager.LOG_TAG))
        blockingFile.delete()
    }

    @Test
    fun install_registersGlobalDefaultUncaughtExceptionHandlerIdempotently() {
        val original = Thread.getDefaultUncaughtExceptionHandler()
        try {
            CrashDiagnosticManager.install(context)
            val firstInstalled = Thread.getDefaultUncaughtExceptionHandler()
            assertTrue(firstInstalled is CrashDiagnosticManager.AutovexUncaughtExceptionHandler)

            // Segunda chamada não deve empilhar handlers duplicados
            CrashDiagnosticManager.install(context)
            assertEquals(firstInstalled, Thread.getDefaultUncaughtExceptionHandler())
        } finally {
            CrashDiagnosticManager.resetForTesting()
            Thread.setDefaultUncaughtExceptionHandler(original)
        }
    }

    @Test
    fun writeReportToUri_exportsFullSavedReport() {
        val report = CrashDiagnosticManager.buildCrashReport(
            context = context,
            thread = Thread("main"),
            throwable = IllegalStateException("Export test crash")
        )
        assertTrue(
            CrashDiagnosticManager.persistReportSafely(
                CrashDiagnosticManager.getDiagnosticsDir(context),
                report
            )
        )

        val exportTarget = File(context.cacheDir, "exported_crash.txt")
        val uri = Uri.fromFile(exportTarget)
        val result = CrashDiagnosticManager.writeReportToUri(context, uri)
        assertTrue(result.isSuccess)
        assertTrue(exportTarget.readText().contains("Export test crash"))
        exportTarget.delete()
    }

    @Test
    fun smartOpeningScreen_showsDiscreetBannerWhenCrashExists_allowsCopyAndClear() {
        val report = CrashDiagnosticManager.buildCrashReport(
            context = context,
            thread = Thread("main"),
            throwable = IllegalStateException("Crash ao abrir Cockpit no Android 11")
        )
        assertTrue(
            CrashDiagnosticManager.persistReportSafely(
                CrashDiagnosticManager.getDiagnosticsDir(context),
                report
            )
        )

        composeRule.setContent {
            AutovexTheme {
                SmartOpeningScreen(
                    uiState = SmartOpeningUiState(isLoading = false),
                    onEnterCockpit = {}
                )
            }
        }

        // Banner discreto aparece na tela de abertura após reabrir o app
        composeRule.onNodeWithTag("crash_diagnostic_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_open_crash_diagnostic_banner").performClick()

        // Diálogo exibe a stack trace capturada
        composeRule.onNodeWithTag("crash_diagnostic_report_preview")
            .assertIsDisplayed()
            .assertTextContains("Crash ao abrir Cockpit no Android 11", substring = true)

        // Copiar para área de transferência funciona
        composeRule.onNodeWithTag("btn_crash_export_copy").performClick()
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clipText = clipboard.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
        assertTrue(clipText.contains("Crash ao abrir Cockpit no Android 11"))

        // Limpar remove os relatórios salvos e esconde o banner
        composeRule.onNodeWithTag("btn_crash_clear_reports").performClick()
        assertFalse(CrashDiagnosticManager.hasSavedReport(context))
        composeRule.onNodeWithTag("btn_crash_dialog_close").performClick()
        assertTrue(
            composeRule.onAllNodesWithTag("crash_diagnostic_banner")
                .fetchSemanticsNodes().isEmpty()
        )
    }
}
