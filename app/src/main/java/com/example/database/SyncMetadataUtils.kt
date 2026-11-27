package com.example.database

import java.nio.ByteBuffer
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToLong

/**
 * Estratégia explícita que originou o `syncUuid` persistido de cada entidade FINANCIAL_CORE.
 *
 * - [PERSISTED_UUID_V4]: registro criado já na vigência do Room v12 com UUID v4 persistido.
 * - [LEGACY_DETERMINISTIC_V5]: UUID v5 determinístico gerado historicamente pela v11/restauração legada.
 * - [MIGRATION_ASSIGNED_V4]: UUID v4 gerado e persistido de forma transacional durante migração/restauração.
 * - [HISTORICAL_UNVERIFIED_ORIGIN]: registro herdado da v11 cuja origem exata do `syncUuid` não foi rotulada na época.
 */
object SyncUuidStrategy {
    const val PERSISTED_UUID_V4 = "PERSISTED_UUID_V4"
    const val LEGACY_DETERMINISTIC_V5 = "LEGACY_DETERMINISTIC_V5"
    const val MIGRATION_ASSIGNED_V4 = "MIGRATION_ASSIGNED_V4"
    const val HISTORICAL_UNVERIFIED_ORIGIN = "HISTORICAL_UNVERIFIED_ORIGIN"

    private val VALID_STRATEGIES = setOf(
        PERSISTED_UUID_V4,
        LEGACY_DETERMINISTIC_V5,
        MIGRATION_ASSIGNED_V4,
        HISTORICAL_UNVERIFIED_ORIGIN
    )

    fun normalize(raw: String?, fallback: String = HISTORICAL_UNVERIFIED_ORIGIN): String {
        val cleaned = raw?.trim()?.uppercase(Locale.US).orEmpty()
        return if (cleaned in VALID_STRATEGIES) cleaned else fallback
    }

    fun isValid(raw: String?): Boolean {
        val cleaned = raw?.trim()?.uppercase(Locale.US).orEmpty()
        return cleaned in VALID_STRATEGIES
    }
}

/**
 * Gerador de identificadores UUID estáveis para sincronização futura.
 *
 * - Registros históricos (migração v10 -> v11 e restauração de backups v1–v9):
 *   UUID v5 determinístico tratado como identificador opaco e imutável em upgrades posteriores.
 * - Novos registros e atribuições de migração v11 -> v12:
 *   UUID v4 aleatório via [newUuid] / [generateUniqueUuidV4], em minúsculas canônicas RFC 4122.
 */
object SyncUuidGenerator {

    /**
     * Namespace fixo e imutável exclusivo do AUTOVEX 2.0 para geração determinística UUID v5 (RFC 4122).
     */
    const val AUTOVEX_NAMESPACE_STRING = "6f4a8e2c-9b31-4d7a-8c5f-2a0b2026a001"
    val AUTOVEX_NAMESPACE: UUID = UUID.fromString(AUTOVEX_NAMESPACE_STRING)

    fun newUuid(): String = UUID.randomUUID().toString().lowercase(Locale.US)

    fun isValidUuid(raw: String?): Boolean {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.length != 36) return false
        return try {
            val parsed = UUID.fromString(trimmed)
            parsed.toString().equals(trimmed, ignoreCase = true)
        } catch (_: Exception) {
            false
        }
    }

    fun isValidUuidV4(raw: String?): Boolean {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.length != 36) return false
        return try {
            val parsed = UUID.fromString(trimmed)
            parsed.toString().equals(trimmed, ignoreCase = true) &&
                parsed.version() == 4 &&
                parsed.variant() == 2
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Gera um UUID v4 canônico garantindo ausência de colisão com [existingUuids]
     * e validade RFC 4122 (version=4, variant=2), com limite de tentativas para falha segura.
     */
    fun generateUniqueUuidV4(
        existingUuids: MutableSet<String>,
        maxAttempts: Int = 16,
        uuidSupplier: () -> String = { newUuid() }
    ): String {
        require(maxAttempts > 0) { "maxAttempts deve ser positivo." }
        repeat(maxAttempts) {
            val candidate = uuidSupplier().trim().lowercase(Locale.US)
            if (isValidUuidV4(candidate) && candidate !in existingUuids) {
                existingUuids.add(candidate)
                return candidate
            }
        }
        throw IllegalStateException(
            "Falha ao gerar UUID v4 único sem colisão após $maxAttempts tentativas."
        )
    }

    /**
     * Gera um UUID v5 determinístico (RFC 4122, SHA-1) para uma entidade e identificador local estável.
     *
     * @param entityType Nome canônico da entidade/tabela (ex.: "vehicles", "trip_entries").
     * @param localId Identificador local estável da linha no SQLite.
     * @param extraOrigin Origem adicional opcional, usada apenas quando necessária para evitar colisão
     *                    (ex.: seed inicial sem ID fixo ou registro importado sem ID local).
     */
    fun deterministicUuidV5(
        entityType: String,
        localId: Long,
        extraOrigin: String = ""
    ): String {
        val normalizedType = entityType.trim().lowercase(Locale.US)
        require(normalizedType.isNotEmpty()) { "entityType não pode ser vazio para geração de UUID v5." }

        val canonicalName = buildString {
            append("autovex:v11:")
            append(normalizedType)
            append(':')
            append(localId)
            val cleanOrigin = extraOrigin.trim()
            if (cleanOrigin.isNotEmpty()) {
                append(':')
                append(cleanOrigin)
            }
        }
        return uuidV5(AUTOVEX_NAMESPACE, canonicalName).toString()
    }

    /**
     * Preserva um UUID já existente quando válido/não vazio; caso contrário gera UUID v5 determinístico
     * se houver [localId] positivo, ou UUID v4 novo caso seja um registro ainda não persistido.
     */
    fun ensureUuid(
        raw: String?,
        entityType: String,
        localId: Long,
        extraOrigin: String = ""
    ): String {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isNotEmpty()) return trimmed
        return if (localId > 0L) {
            deterministicUuidV5(entityType = entityType, localId = localId, extraOrigin = extraOrigin)
        } else {
            newUuid()
        }
    }

    internal fun uuidV5(namespace: UUID, name: String): UUID {
        val nsBytes = ByteBuffer.allocate(16)
            .putLong(namespace.mostSignificantBits)
            .putLong(namespace.leastSignificantBits)
            .array()
        val nameBytes = name.toByteArray(Charsets.UTF_8)

        val sha1 = MessageDigest.getInstance("SHA-1")
        sha1.update(nsBytes)
        sha1.update(nameBytes)
        val digest = sha1.digest()

        // RFC 4122 Section 4.3: versão 5 (0101) nos 4 bits mais significativos do byte 6
        digest[6] = ((digest[6].toInt() and 0x0F) or 0x50).toByte()
        // RFC 4122 Section 4.3: variante RFC 4122 (10xx) nos 2 bits mais significativos do byte 8
        digest[8] = ((digest[8].toInt() and 0x3F) or 0x80).toByte()

        val bb = ByteBuffer.wrap(digest, 0, 16)
        val msb = bb.long
        val lsb = bb.long
        return UUID(msb, lsb)
    }
}

/**
 * Classificação de escopo de despesa para futura integração financeira.
 * Valores aceitos estritamente: "PERSONAL" e "WORK".
 */
object ExpenseScope {
    const val PERSONAL = "PERSONAL"
    const val WORK = "WORK"

    fun normalize(raw: String?): String {
        return when (raw?.trim()?.uppercase(Locale.US)) {
            WORK -> WORK
            else -> PERSONAL
        }
    }
}

/**
 * Estado explícito de associação entre uma passagem de pedágio e um deslocamento.
 * Valores previstos estritamente: "ASSOCIATED", "UNASSOCIATED" e "AMBIGUOUS".
 */
object TollAssociationStatus {
    const val ASSOCIATED = "ASSOCIATED"
    const val UNASSOCIATED = "UNASSOCIATED"
    const val AMBIGUOUS = "AMBIGUOUS"

    fun normalize(raw: String?): String {
        return when (raw?.trim()?.uppercase(Locale.US)) {
            ASSOCIATED -> ASSOCIATED
            AMBIGUOUS -> AMBIGUOUS
            else -> UNASSOCIATED
        }
    }
}

/**
 * Gerador determinístico de chave de deduplicação (SHA-256) para passagens de pedágio.
 *
 * Na v11 o índice em `toll_entries.dedupKey` é intencionalmente NÃO ÚNICO para preservar
 * integralmente registros históricos sem apagar nem fundir duplicidades automaticamente.
 */
object TollDedupKeyGenerator {

    fun buildDedupKey(
        vehicleId: Long,
        entryOrigin: String,
        dateText: String,
        timeText: String,
        concessionaire: String,
        highway: String,
        amount: Double
    ): String {
        val normOrigin = entryOrigin.trim().uppercase(Locale.US).ifEmpty { "VELOE_IMPORT" }
        val normDate = dateText.trim()
        val normTime = timeText.trim()
        val normConc = normalizeText(concessionaire)
        val normHighway = normalizeText(highway)
        val amountCents = if (amount.isFinite()) (amount * 100.0).roundToLong() else 0L

        val canonical = "v11|veh=$vehicleId|orig=$normOrigin|dt=$normDate|tm=$normTime|conc=$normConc|hw=$normHighway|cents=$amountCents"
        return sha256Hex(canonical)
    }

    fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun normalizeText(value: String): String {
        return value.trim()
            .lowercase(Locale.US)
            .replace(Regex("\\s+"), " ")
    }
}
