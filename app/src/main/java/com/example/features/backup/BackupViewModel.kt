package com.example.features.backup

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.backup.BackupFreshnessDataLoader
import com.example.backup.BackupManager
import com.example.backup.BackupPreviewSummary
import com.example.backup.BackupWorker
import com.example.core.datastore.PreferencesManager
import com.example.database.AutovexDatabase
import com.example.database.dao.AdxDao
import com.example.domain.model.BackupFreshnessReport
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

sealed interface RestoreSource {
    data class LocalFile(val file: File) : RestoreSource
    data class ExternalUri(val uri: Uri, val displayName: String) : RestoreSource
}

data class BackupUiState(
    val lastBackupTimestamp: Long = 0L,
    val lastPortableExportTimestamp: Long = 0L,
    val lastAutoBackupTimestamp: Long = 0L,
    val backupFreshness: BackupFreshnessReport = BackupFreshnessReport(),
    val isAutoBackupEnabled: Boolean = true,
    val localBackupsList: List<File> = emptyList(),
    val isOperating: Boolean = false,
    val pendingRestoreSource: RestoreSource? = null,
    val restorePreview: BackupPreviewSummary? = null,
    val createSafetyBackupBeforeRestore: Boolean = true,
    val statusMessage: String? = null,
    val errorMessage: String? = null
) {
    val fileToRestore: File?
        get() = (pendingRestoreSource as? RestoreSource.LocalFile)?.file
}

class BackupViewModel(
    private val context: Context,
    private val backupManager: BackupManager,
    private val preferencesManager: PreferencesManager,
    private val adxDao: AdxDao? = null
) : ViewModel() {

    private val _isOperating = MutableStateFlow(false)
    private val _localFiles = MutableStateFlow<List<File>>(emptyList())
    private val _restoreDialogState = MutableStateFlow<Triple<RestoreSource?, BackupPreviewSummary?, Boolean>>(
        Triple(null, null, true)
    )
    private val _messages = MutableStateFlow<Pair<String?, String?>>(null to null)

    private val freshnessFlow = BackupFreshnessDataLoader.observe(
        preferencesManager = preferencesManager,
        adxDao = adxDao
    )

    val uiState: StateFlow<BackupUiState> = combine(
        preferencesManager.lastBackupTimestamp,
        preferencesManager.isAutoBackupEnabled,
        freshnessFlow,
        _isOperating,
        _localFiles,
        _restoreDialogState,
        _messages
    ) { array ->
        val lastTs = array[0] as Long
        val autoEnabled = array[1] as Boolean
        val freshness = array[2] as BackupFreshnessReport
        val operating = array[3] as Boolean
        @Suppress("UNCHECKED_CAST")
        val files = array[4] as List<File>
        @Suppress("UNCHECKED_CAST")
        val restoreState = array[5] as Triple<RestoreSource?, BackupPreviewSummary?, Boolean>
        @Suppress("UNCHECKED_CAST")
        val msgs = array[6] as Pair<String?, String?>
        BackupUiState(
            lastBackupTimestamp = lastTs,
            lastPortableExportTimestamp = freshness.lastPortableExportTimestampMs ?: 0L,
            lastAutoBackupTimestamp = freshness.lastAutoBackupTimestampMs ?: 0L,
            backupFreshness = freshness,
            isAutoBackupEnabled = autoEnabled,
            localBackupsList = files,
            isOperating = operating,
            pendingRestoreSource = restoreState.first,
            restorePreview = restoreState.second,
            createSafetyBackupBeforeRestore = restoreState.third,
            statusMessage = msgs.first,
            errorMessage = msgs.second
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = BackupUiState()
    )

    init {
        refreshBackupList()
    }

    fun refreshBackupList() {
        viewModelScope.launch {
            _localFiles.value = backupManager.getLocalBackups()
        }
    }

    fun triggerManualBackup() {
        if (_isOperating.value) return
        _isOperating.value = true
        viewModelScope.launch {
            try {
                val result = backupManager.createManualBackup()
                if (result.isSuccess) {
                    _messages.value = "Backup local gerado com sucesso: ${result.getOrNull()?.name}" to null
                    _localFiles.value = backupManager.getLocalBackups()
                } else {
                    _messages.value = null to "Erro ao gerar backup: ${result.exceptionOrNull()?.message}"
                }
            } finally {
                _isOperating.value = false
            }
        }
    }

    fun exportBackupToUri(uri: Uri) {
        if (_isOperating.value) return
        _isOperating.value = true
        viewModelScope.launch {
            try {
                val result = backupManager.exportBackupToUri(uri)
                if (result.isSuccess) {
                    _messages.value = "Backup completo exportado com sucesso para o local selecionado!" to null
                } else {
                    _messages.value = null to "Falha ao exportar backup: ${result.exceptionOrNull()?.message}"
                }
            } finally {
                _isOperating.value = false
            }
        }
    }

    fun confirmRestore(file: File) {
        if (_isOperating.value) return
        _isOperating.value = true
        viewModelScope.launch {
            try {
                val summaryResult = backupManager.readBackupSummaryFromFile(file)
                if (summaryResult.isSuccess) {
                    _restoreDialogState.value = Triple(
                        RestoreSource.LocalFile(file),
                        summaryResult.getOrNull(),
                        true
                    )
                } else {
                    _messages.value = null to "Arquivo inválido: ${summaryResult.exceptionOrNull()?.message}"
                }
            } finally {
                _isOperating.value = false
            }
        }
    }

    fun prepareRestoreFromUri(uri: Uri, displayName: String = "Arquivo externo") {
        if (_isOperating.value) return
        _isOperating.value = true
        viewModelScope.launch {
            try {
                val summaryResult = backupManager.readBackupSummaryFromUri(uri)
                if (summaryResult.isSuccess) {
                    _restoreDialogState.value = Triple(
                        RestoreSource.ExternalUri(uri, displayName),
                        summaryResult.getOrNull(),
                        true
                    )
                } else {
                    _messages.value = null to "Arquivo de backup inválido: ${summaryResult.exceptionOrNull()?.message}"
                }
            } finally {
                _isOperating.value = false
            }
        }
    }

    fun setCreateSafetyBackupBeforeRestore(enabled: Boolean) {
        val cur = _restoreDialogState.value
        _restoreDialogState.value = cur.copy(third = enabled)
    }

    fun cancelRestore() {
        _restoreDialogState.value = Triple(null, null, true)
    }

    fun executeRestore() {
        val state = _restoreDialogState.value
        val source = state.first ?: return
        val safetyBackup = state.third
        if (_isOperating.value) return
        _isOperating.value = true

        viewModelScope.launch {
            try {
                val result = when (source) {
                    is RestoreSource.LocalFile ->
                        backupManager.restoreBackup(source.file, createSafetyBackupFirst = safetyBackup)
                    is RestoreSource.ExternalUri ->
                        backupManager.importBackupFromUri(source.uri, createSafetyBackupFirst = safetyBackup)
                }
                if (result.isSuccess) {
                    val label = when (source) {
                        is RestoreSource.LocalFile -> source.file.name
                        is RestoreSource.ExternalUri -> source.displayName
                    }
                    _messages.value = "Todos os dados foram restaurados com sucesso a partir de '$label'!" to null
                    _restoreDialogState.value = Triple(null, null, true)
                    _localFiles.value = backupManager.getLocalBackups()
                } else {
                    _messages.value = null to "Falha na restauração: ${result.exceptionOrNull()?.message}"
                    _restoreDialogState.value = Triple(null, null, true)
                }
            } finally {
                _isOperating.value = false
            }
        }
    }

    fun toggleAutoBackup(enabled: Boolean) {
        viewModelScope.launch {
            preferencesManager.setAutoBackupEnabled(enabled)
            if (enabled) {
                BackupWorker.schedulePeriodicBackup(context)
                _messages.value = "Backup automático diário agendado via WorkManager." to null
            } else {
                BackupWorker.cancelPeriodicBackup(context)
                _messages.value = "Backup automático desativado." to null
            }
        }
    }

    fun clearMessages() {
        _messages.value = null to null
    }

    class Factory(
        private val context: Context,
        private val database: AutovexDatabase,
        private val preferencesManager: PreferencesManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val manager = BackupManager(context, database, preferencesManager)
            return BackupViewModel(
                context = context,
                backupManager = manager,
                preferencesManager = preferencesManager,
                adxDao = database.adxDao()
            ) as T
        }
    }
}
