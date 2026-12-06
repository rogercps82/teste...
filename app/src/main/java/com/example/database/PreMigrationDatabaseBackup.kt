package com.example.database

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.util.Log
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.BuildConfig
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

/**
 * Manifesto criptográfico e estrutural associado a cada backup binário pré-migração.
 */
data class PreMigrationBackupManifest(
    val backupId: String,
    val createdAt: Long,
    val roomVersion: Int,
    val databaseFileName: String,
    val databaseSizeBytes: Long,
    val integritySha256: String,
    val recordCounts: Map<String, Int>,
    val appVersion: String,
    val sqliteIntegrityCheckResult: String,
    val foreignKeyCheckResult: String
) {
    fun toJsonObject(): JSONObject {
        val countsObj = JSONObject()
        recordCounts.toSortedMap().forEach { (table, count) ->
            countsObj.put(table, count)
        }
        return JSONObject().apply {
            put("backupId", backupId)
            put("createdAt", createdAt)
            put("createdAtIso", formatIsoUtc(createdAt))
            put("roomVersion", roomVersion)
            put("databaseFileName", databaseFileName)
            put("databaseSizeBytes", databaseSizeBytes)
            put("integritySha256", integritySha256)
            put("recordCounts", countsObj)
            put("appVersion", appVersion)
            put("sqliteIntegrityCheckResult", sqliteIntegrityCheckResult)
            put("foreignKeyCheckResult", foreignKeyCheckResult)
        }
    }

    companion object {
        private val REQUIRED_KEYS = listOf(
            "backupId",
            "createdAt",
            "roomVersion",
            "databaseFileName",
            "databaseSizeBytes",
            "integritySha256",
            "recordCounts",
            "appVersion",
            "sqliteIntegrityCheckResult",
            "foreignKeyCheckResult"
        )

        fun fromJsonString(rawJson: String): Result<PreMigrationBackupManifest> {
            return try {
                if (rawJson.isBlank()) {
                    return Result.failure(IllegalArgumentException("Manifesto JSON está vazio."))
                }
                val json = JSONObject(rawJson)
                val missing = REQUIRED_KEYS.filter { !json.has(it) || json.isNull(it) }
                if (missing.isNotEmpty()) {
                    return Result.failure(
                        IllegalArgumentException("Manifesto incompleto: campos ausentes: ${missing.joinToString(", ")}.")
                    )
                }

                val backupId = json.getString("backupId").trim()
                val createdAt = json.getLong("createdAt")
                val roomVersion = json.getInt("roomVersion")
                val databaseFileName = json.getString("databaseFileName").trim()
                val databaseSizeBytes = json.getLong("databaseSizeBytes")
                val integritySha256 = json.getString("integritySha256").trim()
                val appVersion = json.getString("appVersion").trim()
                val sqliteIntegrityCheckResult = json.getString("sqliteIntegrityCheckResult").trim()
                val foreignKeyCheckResult = json.getString("foreignKeyCheckResult").trim()

                if (backupId.isEmpty()) {
                    return Result.failure(IllegalArgumentException("Manifesto inválido: backupId vazio."))
                }
                if (createdAt <= 0L) {
                    return Result.failure(IllegalArgumentException("Manifesto inválido: createdAt inválido."))
                }
                if (databaseFileName.isEmpty()) {
                    return Result.failure(IllegalArgumentException("Manifesto inválido: databaseFileName vazio."))
                }
                if (databaseSizeBytes <= 0L) {
                    return Result.failure(IllegalArgumentException("Manifesto inválido: databaseSizeBytes inválido ($databaseSizeBytes)."))
                }
                if (integritySha256.length != 64 || !integritySha256.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) {
                    return Result.failure(IllegalArgumentException("Manifesto inválido: integritySha256 não possui formato SHA-256 hexadecimal válido."))
                }

                val countsObj = json.optJSONObject("recordCounts")
                    ?: return Result.failure(IllegalArgumentException("Manifesto inválido: recordCounts ausente ou malformado."))
                val recordCounts = linkedMapOf<String, Int>()
                val keysIt = countsObj.keys()
                while (keysIt.hasNext()) {
                    val table = keysIt.next()
                    val count = countsObj.optInt(table, -1)
                    if (count < 0) {
                        return Result.failure(IllegalArgumentException("Manifesto inválido: contagem negativa para tabela '$table'."))
                    }
                    recordCounts[table] = count
                }

                Result.success(
                    PreMigrationBackupManifest(
                        backupId = backupId,
                        createdAt = createdAt,
                        roomVersion = roomVersion,
                        databaseFileName = databaseFileName,
                        databaseSizeBytes = databaseSizeBytes,
                        integritySha256 = integritySha256.lowercase(Locale.US),
                        recordCounts = recordCounts.toSortedMap(),
                        appVersion = appVersion,
                        sqliteIntegrityCheckResult = sqliteIntegrityCheckResult,
                        foreignKeyCheckResult = foreignKeyCheckResult
                    )
                )
            } catch (e: Exception) {
                Result.failure(IllegalArgumentException("Falha ao interpretar manifesto JSON: ${e.message}", e))
            }
        }

        private fun formatIsoUtc(epochMs: Long): String {
            val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
            fmt.timeZone = TimeZone.getTimeZone("UTC")
            return fmt.format(Date(epochMs))
        }
    }
}

/**
 * Resultado detalhado da validação estrita de um backup binário pré-migração.
 */
data class PreMigrationBackupValidationResult(
    val isValid: Boolean,
    val failureReasons: List<String> = emptyList(),
    val manifest: PreMigrationBackupManifest? = null,
    val computedSha256: String? = null,
    val actualSizeBytes: Long? = null,
    val actualRoomVersion: Int? = null,
    val actualIntegrityCheck: String? = null,
    val actualForeignKeyViolations: Int? = null,
    val actualRecordCounts: Map<String, Int>? = null
)

/**
 * Resultado retornado somente quando a geração E a validação pós-gravação obtêm 100% de sucesso.
 */
data class PreMigrationBackupResult(
    val backupFile: File,
    val manifestFile: File,
    val manifest: PreMigrationBackupManifest,
    val validation: PreMigrationBackupValidationResult,
    val snapshotMethod: String
)

/**
 * Entrada listada em `filesDir/autovex_premigration_backups/`.
 */
data class PreMigrationBackupEntry(
    val backupFile: File,
    val manifestFile: File
)

/**
 * Sistema de proteção binária pré-migração imutável do banco SQLite local do AUTOVEX 2.0.
 *
 * Garantias implementadas:
 * 1. Consistência com SQLite WAL: executa `VACUUM INTO` diretamente no banco aberto (ou
 *    fallback seguro com `PRAGMA wal_checkpoint(TRUNCATE)`), produzindo um arquivo SQLite
 *    autocontido com todas as transações confirmadas sem interromper nem corromper o banco ativo.
 * 2. Imutabilidade: nunca sobrescreve backups anteriores e nunca apaga backups existentes.
 * 3. Escrita atômica: grava em `.tmp`, renomeia somente após conclusão e limpa `.tmp` em falhas.
 * 4. Manifesto verificável: calcula SHA-256 sobre os bytes reais do `.db` final e coleta
 *    `recordCounts`, `PRAGMA user_version`, `PRAGMA integrity_check` e `PRAGMA foreign_key_check`
 *    diretamente a partir do snapshot finalizado (nunca de consultas separadas ao banco ativo).
 * 5. Validação obrigatória pós-gravação: qualquer divergência invalida o backup com motivo explícito.
 */
object PreMigrationDatabaseBackup {

    private const val TAG = "AutovexPreMigBackup"
    const val BACKUP_DIR_NAME = "autovex_premigration_backups"
    const val CURRENT_SUPPORTED_ROOM_VERSION = 13
    const val SNAPSHOT_METHOD_VACUUM_INTO = "VACUUM_INTO"
    const val SNAPSHOT_METHOD_WAL_CHECKPOINT_COPY = "WAL_CHECKPOINT_COPY"

    private val INTERNAL_SQLITE_TABLES = setOf(
        "android_metadata",
        "room_master_table"
    )

    fun resolveBackupDirectory(context: Context, backupDirOverride: File? = null): File {
        return backupDirOverride ?: File(context.filesDir, BACKUP_DIR_NAME)
    }

    fun resolveManifestFile(backupFile: File): File {
        val baseName = backupFile.name.removeSuffix(".db")
        return File(backupFile.parentFile, "$baseName.manifest.json")
    }

    /**
     * Se existir um banco físico em disco com `PRAGMA user_version` inferior a [targetVersion]
     * (por exemplo, v10 prestes a migrar para v11), gera automaticamente um backup binário
     * WAL-safe imutável com manifesto SHA-256 antes da abertura pelo Room.
     *
     * Retorna `Result.success(null)` se o banco ainda não existe em disco ou já está em versão >= [targetVersion].
     */
    fun createBackupIfUpgradingFromLowerVersion(
        context: Context,
        databaseName: String,
        targetVersion: Int = CURRENT_SUPPORTED_ROOM_VERSION,
        appVersion: String = BuildConfig.VERSION_NAME,
        backupDirOverride: File? = null
    ): Result<PreMigrationBackupResult?> {
        val dbFile = context.getDatabasePath(databaseName)
        if (!dbFile.exists() || !dbFile.isFile || dbFile.length() == 0L) {
            return Result.success(null)
        }
        val diskVersion = readUserVersionReadOnly(dbFile)
            ?: return Result.failure(
                IllegalStateException("Não foi possível ler PRAGMA user_version do banco em disco antes da migração.")
            )
        if (diskVersion !in 1 until targetVersion) {
            return Result.success(null)
        }
        Log.i(
            TAG,
            "Detectado banco físico v$diskVersion antes de abrir Room v$targetVersion; gerando backup binário pré-migração."
        )
        return createConsistentBackupFromFile(
            context = context,
            sourceDbFile = dbFile,
            appVersion = appVersion,
            backupDirOverride = backupDirOverride,
            maxCompatibleRoomVersion = targetVersion
        ).map { it }
    }

    private fun readUserVersionReadOnly(dbFile: File): Int? {
        var db: SQLiteDatabase? = null
        return try {
            db = SQLiteDatabase.openDatabase(
                dbFile.absolutePath,
                null,
                SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS
            )
            db.rawQuery("PRAGMA user_version", null).use { cursor ->
                if (cursor.moveToFirst()) cursor.getInt(0) else null
            }
        } catch (e: Exception) {
            Log.e(TAG, "Falha ao ler PRAGMA user_version de ${dbFile.name}: ${e.message}", e)
            null
        } finally {
            runCatching { db?.close() }
        }
    }

    /**
     * Gera um backup binário consistente a partir de uma instância ativa do [AutovexDatabase]
     * sem fechar nem interromper o banco em uso (compatível com SQLite WAL).
     */
    fun createConsistentBackup(
        context: Context,
        database: AutovexDatabase,
        appVersion: String = BuildConfig.VERSION_NAME,
        backupDirOverride: File? = null,
        maxCompatibleRoomVersion: Int = CURRENT_SUPPORTED_ROOM_VERSION
    ): Result<PreMigrationBackupResult> {
        return createConsistentBackupFromSupportDb(
            backupDir = resolveBackupDirectory(context, backupDirOverride),
            supportDb = database.openHelper.writableDatabase,
            sourceDbFileForFallback = database.openHelper.databaseName?.let { context.getDatabasePath(it) },
            appVersion = appVersion,
            maxCompatibleRoomVersion = maxCompatibleRoomVersion
        )
    }

    /**
     * Gera um backup binário consistente a partir de um arquivo SQLite em disco
     * (incluindo eventual `-wal` adjacente não checkpointado).
     */
    fun createConsistentBackupFromFile(
        context: Context,
        sourceDbFile: File,
        appVersion: String = BuildConfig.VERSION_NAME,
        backupDirOverride: File? = null,
        maxCompatibleRoomVersion: Int = CURRENT_SUPPORTED_ROOM_VERSION
    ): Result<PreMigrationBackupResult> {
        if (!sourceDbFile.exists() || !sourceDbFile.isFile || sourceDbFile.length() == 0L) {
            return Result.failure(
                IllegalArgumentException("Arquivo de banco de origem inexistente ou vazio: ${sourceDbFile.absolutePath}")
            )
        }
        val backupDir = resolveBackupDirectory(context, backupDirOverride)
        var openedDb: SQLiteDatabase? = null
        return try {
            openedDb = SQLiteDatabase.openDatabase(
                sourceDbFile.absolutePath,
                null,
                SQLiteDatabase.OPEN_READWRITE
            )
            createConsistentBackupInternal(
                backupDir = backupDir,
                appVersion = appVersion,
                maxCompatibleRoomVersion = maxCompatibleRoomVersion,
                executeVacuumInto = { escapedPath ->
                    openedDb.execSQL("VACUUM INTO '$escapedPath'")
                },
                executeFallbackCopy = { tempFile ->
                    openedDb.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null).use { it.moveToFirst() }
                    copyFileWithSync(sourceDbFile, tempFile)
                }
            )
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Falha ao abrir banco de origem para snapshot binário: ${e.message}", e))
        } finally {
            runCatching { openedDb?.close() }
        }
    }

    internal fun createConsistentBackupFromSupportDb(
        backupDir: File,
        supportDb: SupportSQLiteDatabase,
        sourceDbFileForFallback: File? = null,
        appVersion: String = BuildConfig.VERSION_NAME,
        maxCompatibleRoomVersion: Int = CURRENT_SUPPORTED_ROOM_VERSION
    ): Result<PreMigrationBackupResult> {
        return createConsistentBackupInternal(
            backupDir = backupDir,
            appVersion = appVersion,
            maxCompatibleRoomVersion = maxCompatibleRoomVersion,
            executeVacuumInto = { escapedPath ->
                supportDb.execSQL("VACUUM INTO '$escapedPath'")
            },
            executeFallbackCopy = { tempFile ->
                val sourceFile = sourceDbFileForFallback
                    ?: supportDb.path?.takeIf { it.isNotBlank() && it != ":memory:" }?.let(::File)
                    ?: throw IllegalStateException("Caminho físico do banco indisponível para fallback de cópia.")
                supportDb.query("PRAGMA wal_checkpoint(TRUNCATE)").use { it.moveToFirst() }
                copyFileWithSync(sourceFile, tempFile)
            }
        )
    }

    private fun createConsistentBackupInternal(
        backupDir: File,
        appVersion: String,
        maxCompatibleRoomVersion: Int,
        executeVacuumInto: (escapedTempPath: String) -> Unit,
        executeFallbackCopy: (tempFile: File) -> Unit
    ): Result<PreMigrationBackupResult> {
        var tempDbFile: File? = null
        var tempManifestFile: File? = null

        return try {
            if (!backupDir.exists() && !backupDir.mkdirs()) {
                return Result.failure(
                    IllegalStateException("Não foi possível criar diretório de backups pré-migração: ${backupDir.absolutePath}")
                )
            }
            if (!backupDir.isDirectory || !backupDir.canWrite()) {
                return Result.failure(
                    IllegalStateException("Diretório de backups pré-migração não tem permissão de escrita: ${backupDir.absolutePath}")
                )
            }

            val createdAt = System.currentTimeMillis()
            val backupId = UUID.randomUUID().toString()
            val shortId = backupId.substring(0, 8)
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date(createdAt))

            // 1. Grava snapshot consistente em arquivo temporário exclusivo (nunca toca backups existentes)
            val stagingDbFile = File(backupDir, ".staging_${stamp}_${shortId}.db.tmp")
            if (stagingDbFile.exists()) stagingDbFile.delete()
            tempDbFile = stagingDbFile

            val snapshotMethod = try {
                val escapedPath = stagingDbFile.absolutePath.replace("'", "''")
                executeVacuumInto(escapedPath)
                SNAPSHOT_METHOD_VACUUM_INTO
            } catch (vacuumError: Exception) {
                Log.w(TAG, "VACUUM INTO indisponível (${vacuumError.message}); tentando fallback WAL checkpoint + cópia.")
                if (stagingDbFile.exists()) stagingDbFile.delete()
                executeFallbackCopy(stagingDbFile)
                SNAPSHOT_METHOD_WAL_CHECKPOINT_COPY
            }

            if (!stagingDbFile.exists() || stagingDbFile.length() == 0L) {
                return Result.failure(
                    IllegalStateException("Snapshot temporário gerado está ausente ou vazio.")
                )
            }

            // 2. Inspeciona metadados diretamente a partir do snapshot antes de nomear o arquivo definitivo
            val stagingInspection = inspectSnapshotReadOnly(stagingDbFile)
                .getOrElse { err ->
                    return Result.failure(
                        IllegalStateException("Falha ao inspecionar snapshot gerado: ${err.message}", err)
                    )
                }

            // 3. Gera nome definitivo imutável com versão Room, data, hora e identificador único (sem jamais sobrescrever)
            var finalDbFile = File(backupDir, "autovex_v${stagingInspection.roomVersion}_${stamp}_${shortId}.db")
            var collisionCounter = 1
            while (finalDbFile.exists() || resolveManifestFile(finalDbFile).exists()) {
                finalDbFile = File(
                    backupDir,
                    "autovex_v${stagingInspection.roomVersion}_${stamp}_${shortId}_$collisionCounter.db"
                )
                collisionCounter++
            }
            val finalManifestFile = resolveManifestFile(finalDbFile)

            // 4. Promove arquivo temporário para definitivo sem sobrescrever nada
            if (!stagingDbFile.renameTo(finalDbFile)) {
                copyFileWithSync(stagingDbFile, finalDbFile)
                stagingDbFile.delete()
            }
            tempDbFile = null

            // 5. Calcula SHA-256 sobre os bytes reais do arquivo `.db` finalizado e reinspeciona o snapshot definitivo
            val finalSizeBytes = finalDbFile.length()
            val finalSha256 = computeFileSha256(finalDbFile)
            val finalInspection = inspectSnapshotReadOnly(finalDbFile)
                .getOrElse { err ->
                    return Result.failure(
                        IllegalStateException("Falha ao inspecionar arquivo final do backup: ${err.message}", err)
                    )
                }

            val manifest = PreMigrationBackupManifest(
                backupId = backupId,
                createdAt = createdAt,
                roomVersion = finalInspection.roomVersion,
                databaseFileName = finalDbFile.name,
                databaseSizeBytes = finalSizeBytes,
                integritySha256 = finalSha256,
                recordCounts = finalInspection.recordCounts,
                appVersion = appVersion,
                sqliteIntegrityCheckResult = finalInspection.integrityCheckResult,
                foreignKeyCheckResult = finalInspection.foreignKeyCheckResult
            )

            // 6. Grava manifesto atomicamente com fsync
            val stagingManifestFile = File(backupDir, ".${finalManifestFile.name}.tmp")
            tempManifestFile = stagingManifestFile
            writeUtf8WithSync(stagingManifestFile, manifest.toJsonObject().toString(2))
            if (!stagingManifestFile.renameTo(finalManifestFile)) {
                copyFileWithSync(stagingManifestFile, finalManifestFile)
                stagingManifestFile.delete()
            }
            tempManifestFile = null

            // 7. Validação obrigatória pós-gravação antes de declarar o backup válido
            val validation = validateBackup(
                backupFile = finalDbFile,
                manifestFile = finalManifestFile,
                maxCompatibleRoomVersion = maxCompatibleRoomVersion
            )

            if (!validation.isValid) {
                val reasons = validation.failureReasons.joinToString("; ")
                Log.e(TAG, "Backup ${finalDbFile.name} reprovado na validação pós-gravação: $reasons")
                return Result.failure(
                    IllegalStateException("Backup binário reprovado na validação obrigatória: $reasons")
                )
            }

            Log.i(
                TAG,
                "Backup binário pré-migração validado com sucesso: ${finalDbFile.name} " +
                    "(v${manifest.roomVersion}, ${manifest.databaseSizeBytes} bytes, método=$snapshotMethod)."
            )

            Result.success(
                PreMigrationBackupResult(
                    backupFile = finalDbFile,
                    manifestFile = finalManifestFile,
                    manifest = manifest,
                    validation = validation,
                    snapshotMethod = snapshotMethod
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "Erro ao gerar backup binário pré-migração: ${e.message}", e)
            Result.failure(e)
        } finally {
            // Garante limpeza de artefatos temporários em qualquer erro ou interrupção
            runCatching { tempDbFile?.takeIf { it.exists() }?.delete() }
            runCatching { tempManifestFile?.takeIf { it.exists() }?.delete() }
        }
    }

    /**
     * Valida rigorosamente um backup binário e seu manifesto associado.
     *
     * Verifica todas as condições obrigatórias:
     * 1. Existência e tamanho real do arquivo `.db` em correspondência exata com o manifesto;
     * 2. Manifesto presente, estruturalmente válido e com `databaseFileName` correspondente;
     * 3. Recálculo do SHA-256 sobre os bytes reais do `.db` igual ao `integritySha256` do manifesto;
     * 4. `PRAGMA integrity_check` == `"ok"`;
     * 5. `PRAGMA foreign_key_check` sem violações (`"ok"`);
     * 6. `PRAGMA user_version` compatível (`1..maxCompatibleRoomVersion`) e igual ao `roomVersion` do manifesto;
     * 7. Contagem exata de registros de todas as tabelas lida do próprio snapshot igual a `manifest.recordCounts`.
     */
    fun validateBackup(
        backupFile: File,
        manifestFile: File = resolveManifestFile(backupFile),
        maxCompatibleRoomVersion: Int = CURRENT_SUPPORTED_ROOM_VERSION
    ): PreMigrationBackupValidationResult {
        val failures = mutableListOf<String>()

        if (backupFile.name.endsWith(".tmp", ignoreCase = true) || backupFile.name.startsWith(".")) {
            failures.add("Arquivo temporário/incompleto não pode ser tratado como backup válido: ${backupFile.name}.")
        }
        if (!backupFile.exists() || !backupFile.isFile) {
            failures.add("Arquivo de backup SQLite não encontrado: ${backupFile.name}.")
        }
        val actualSize = if (backupFile.exists() && backupFile.isFile) backupFile.length() else 0L
        if (backupFile.exists() && actualSize <= 0L) {
            failures.add("Arquivo de backup SQLite está vazio (0 bytes).")
        }

        if (!manifestFile.exists() || !manifestFile.isFile) {
            failures.add("Arquivo de manifesto não encontrado: ${manifestFile.name}.")
        }

        val manifest: PreMigrationBackupManifest? = if (manifestFile.exists() && manifestFile.isFile) {
            val raw = runCatching { manifestFile.readText(Charsets.UTF_8) }
                .onFailure { failures.add("Falha ao ler manifesto: ${it.message}") }
                .getOrNull()
            if (raw != null) {
                PreMigrationBackupManifest.fromJsonString(raw).fold(
                    onSuccess = { it },
                    onFailure = { err ->
                        failures.add(err.message ?: "Manifesto inválido.")
                        null
                    }
                )
            } else null
        } else null

        if (manifest != null) {
            if (manifest.databaseFileName != backupFile.name) {
                failures.add(
                    "Nome do arquivo no manifesto ('${manifest.databaseFileName}') difere do arquivo avaliado ('${backupFile.name}')."
                )
            }
            if (actualSize != manifest.databaseSizeBytes) {
                failures.add(
                    "Tamanho do arquivo divergente: esperado ${manifest.databaseSizeBytes} bytes, encontrado $actualSize bytes."
                )
            }
            if (manifest.roomVersion <= 0 || manifest.roomVersion > maxCompatibleRoomVersion) {
                failures.add(
                    "Versão Room no manifesto incompatível: v${manifest.roomVersion} (máxima suportada: v$maxCompatibleRoomVersion)."
                )
            }
            if (!manifest.sqliteIntegrityCheckResult.equals("ok", ignoreCase = true)) {
                failures.add(
                    "Manifesto registra falha prévia de integrity_check: '${manifest.sqliteIntegrityCheckResult}'."
                )
            }
            if (!manifest.foreignKeyCheckResult.equals("ok", ignoreCase = true)) {
                failures.add(
                    "Manifesto registra falha prévia de foreign_key_check: '${manifest.foreignKeyCheckResult}'."
                )
            }
        }

        var computedSha256: String? = null
        if (backupFile.exists() && backupFile.isFile && actualSize > 0L) {
            computedSha256 = runCatching { computeFileSha256(backupFile) }
                .onFailure { failures.add("Falha ao calcular SHA-256 do arquivo de backup: ${it.message}") }
                .getOrNull()

            if (manifest != null && computedSha256 != null &&
                !computedSha256.equals(manifest.integritySha256, ignoreCase = true)
            ) {
                failures.add(
                    "SHA-256 divergente: manifesto declara '${manifest.integritySha256}', calculado '$computedSha256'."
                )
            }
        }

        var actualRoomVersion: Int? = null
        var actualIntegrityCheck: String? = null
        var actualForeignKeyViolations: Int? = null
        var actualRecordCounts: Map<String, Int>? = null

        if (backupFile.exists() && backupFile.isFile && actualSize > 0L) {
            val inspectionResult = inspectSnapshotReadOnly(backupFile)
            inspectionResult.fold(
                onSuccess = { inspection ->
                    actualRoomVersion = inspection.roomVersion
                    actualIntegrityCheck = inspection.integrityCheckResult
                    actualForeignKeyViolations = inspection.foreignKeyViolationsCount
                    actualRecordCounts = inspection.recordCounts

                    if (!inspection.integrityCheckResult.equals("ok", ignoreCase = true)) {
                        failures.add("PRAGMA integrity_check reprovado: '${inspection.integrityCheckResult}'.")
                    }
                    if (inspection.foreignKeyViolationsCount > 0 || !inspection.foreignKeyCheckResult.equals("ok", ignoreCase = true)) {
                        failures.add(
                            "PRAGMA foreign_key_check encontrou ${inspection.foreignKeyViolationsCount} violação(ões): ${inspection.foreignKeyCheckResult}."
                        )
                    }
                    if (inspection.roomVersion <= 0 || inspection.roomVersion > maxCompatibleRoomVersion) {
                        failures.add(
                            "PRAGMA user_version incompatível no arquivo SQLite: v${inspection.roomVersion} (máxima suportada: v$maxCompatibleRoomVersion)."
                        )
                    }
                    if (manifest != null) {
                        if (inspection.roomVersion != manifest.roomVersion) {
                            failures.add(
                                "Versão Room divergente entre manifesto (v${manifest.roomVersion}) e SQLite (v${inspection.roomVersion})."
                            )
                        }
                        if (inspection.recordCounts != manifest.recordCounts) {
                            val diffs = buildRecordCountDiffs(manifest.recordCounts, inspection.recordCounts)
                            failures.add("Contagem de registros divergente entre manifesto e snapshot: $diffs.")
                        }
                    }
                },
                onFailure = { err ->
                    failures.add("Falha ao abrir ou verificar integridade SQLite do backup: ${err.message}")
                }
            )
        }

        return PreMigrationBackupValidationResult(
            isValid = failures.isEmpty(),
            failureReasons = failures,
            manifest = manifest,
            computedSha256 = computedSha256,
            actualSizeBytes = actualSize,
            actualRoomVersion = actualRoomVersion,
            actualIntegrityCheck = actualIntegrityCheck,
            actualForeignKeyViolations = actualForeignKeyViolations,
            actualRecordCounts = actualRecordCounts
        )
    }

    /**
     * Lista apenas backups binários finalizados (`.db`), ignorando arquivos temporários `.tmp`
     * ou ocultos deixados por eventuais interrupções.
     */
    fun listPreMigrationBackups(
        context: Context,
        backupDirOverride: File? = null
    ): List<PreMigrationBackupEntry> {
        val dir = resolveBackupDirectory(context, backupDirOverride)
        if (!dir.exists() || !dir.isDirectory) return emptyList()
        return dir.listFiles { file ->
            file.isFile &&
                !file.name.startsWith(".") &&
                file.name.endsWith(".db", ignoreCase = true) &&
                !file.name.endsWith(".tmp", ignoreCase = true)
        }
            ?.sortedByDescending { it.lastModified() }
            ?.map { dbFile -> PreMigrationBackupEntry(dbFile, resolveManifestFile(dbFile)) }
            ?: emptyList()
    }

    fun computeFileSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(64 * 1024)
        FileInputStream(file).use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private data class SnapshotInspection(
        val roomVersion: Int,
        val integrityCheckResult: String,
        val foreignKeyCheckResult: String,
        val foreignKeyViolationsCount: Int,
        val recordCounts: Map<String, Int>
    )

    private fun inspectSnapshotReadOnly(snapshotFile: File): Result<SnapshotInspection> {
        var db: SQLiteDatabase? = null
        return try {
            db = SQLiteDatabase.openDatabase(
                snapshotFile.absolutePath,
                null,
                SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS
            )

            // 1. PRAGMA integrity_check
            val integrityLines = mutableListOf<String>()
            db.rawQuery("PRAGMA integrity_check", null).use { cursor ->
                while (cursor.moveToNext()) {
                    integrityLines.add(cursor.getString(0) ?: "")
                }
            }
            val integrityResult = if (integrityLines.size == 1 && integrityLines[0].equals("ok", ignoreCase = true)) {
                "ok"
            } else {
                integrityLines.joinToString(" | ").ifBlank { "error: empty integrity_check" }
            }

            // 2. PRAGMA foreign_key_check (funciona independentemente de PRAGMA foreign_keys ON/OFF)
            val fkViolations = mutableListOf<String>()
            db.rawQuery("PRAGMA foreign_key_check", null).use { cursor ->
                while (cursor.moveToNext()) {
                    val table = cursor.getString(0) ?: "?"
                    val rowId = if (!cursor.isNull(1)) cursor.getLong(1).toString() else "?"
                    val parent = cursor.getString(2) ?: "?"
                    val fkId = if (!cursor.isNull(3)) cursor.getInt(3).toString() else "?"
                    fkViolations.add("$table(rowid=$rowId)->$parent[fk=$fkId]")
                }
            }
            val fkResult = if (fkViolations.isEmpty()) {
                "ok"
            } else {
                "VIOLATIONS(${fkViolations.size}): ${fkViolations.take(10).joinToString(", ")}"
            }

            // 3. PRAGMA user_version
            val roomVersion = db.rawQuery("PRAGMA user_version", null).use { cursor ->
                if (cursor.moveToFirst()) cursor.getInt(0) else 0
            }

            // 4. Contagem exata de registros por tabela lida do próprio snapshot
            val tableNames = mutableListOf<String>()
            db.rawQuery(
                "SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%' ORDER BY name ASC",
                null
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    val name = cursor.getString(0) ?: continue
                    if (name !in INTERNAL_SQLITE_TABLES) {
                        tableNames.add(name)
                    }
                }
            }

            val counts = linkedMapOf<String, Int>()
            tableNames.forEach { table ->
                val escapedTable = table.replace("\"", "\"\"")
                val count = db.rawQuery("SELECT COUNT(*) FROM \"$escapedTable\"", null).use { cursor ->
                    if (cursor.moveToFirst()) cursor.getInt(0) else 0
                }
                counts[table] = count
            }

            Result.success(
                SnapshotInspection(
                    roomVersion = roomVersion,
                    integrityCheckResult = integrityResult,
                    foreignKeyCheckResult = fkResult,
                    foreignKeyViolationsCount = fkViolations.size,
                    recordCounts = counts.toSortedMap()
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            runCatching { db?.close() }
        }
    }

    private fun buildRecordCountDiffs(expected: Map<String, Int>, actual: Map<String, Int>): String {
        val allKeys = (expected.keys + actual.keys).sorted()
        return allKeys.mapNotNull { key ->
            val exp = expected[key]
            val act = actual[key]
            if (exp != act) "$key(esperado=${exp ?: "ausente"}, real=${act ?: "ausente"})" else null
        }.joinToString(", ")
    }

    private fun copyFileWithSync(source: File, destination: File) {
        val buffer = ByteArray(64 * 1024)
        FileInputStream(source).use { input ->
            FileOutputStream(destination).use { output ->
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    output.write(buffer, 0, read)
                }
                output.flush()
                runCatching { output.fd.sync() }
            }
        }
    }

    private fun writeUtf8WithSync(destination: File, content: String) {
        val bytes = content.toByteArray(Charsets.UTF_8)
        FileOutputStream(destination).use { output ->
            output.write(bytes)
            output.flush()
            runCatching { output.fd.sync() }
        }
    }
}
