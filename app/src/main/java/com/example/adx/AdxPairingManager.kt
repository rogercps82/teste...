package com.example.adx

import androidx.room.withTransaction
import com.example.database.AutovexDatabase
import com.example.database.entity.AdxPairingKeyEntity

/**
 * Gerenciador de pareamento criptográfico offline AUTOVEX <-> VexFin (ADX 1.0).
 *
 * Regras de segurança:
 * - Chave privada do AUTOVEX reside exclusivamente no `AndroidKeyStore`.
 * - Chave pública do VexFin exige validação manual explícita de fingerprint SHA-256.
 * - Nunca sobrescreve silenciosamente uma chave VexFin confiável já pareada:
 *   exige revogação ou confirmação explícita de substituição (`allowReplaceExisting = true`).
 */
class AdxPairingManager(
    private val database: AutovexDatabase,
    private val keyProvider: AdxKeyProvider = AndroidKeyStoreAdxKeyProvider()
) {
    private val adxDao = database.adxDao()

    suspend fun ensureLocalIdentity(): AdxLocalIdentity {
        val keyMaterial = keyProvider.getOrCreateLocalSigningKey(AdxProtocol.LOCAL_KEYSTORE_ALIAS)
        val existing = adxDao.getActivePairingKeyByRoleSync(AdxProtocol.ROLE_LOCAL_AUTOVEX)
        if (existing == null || existing.fingerprintSha256 != keyMaterial.fingerprintSha256) {
            val now = System.currentTimeMillis()
            database.withTransaction {
                if (existing != null) {
                    adxDao.revokePairingKey(existing.keyId, now)
                }
                adxDao.upsertPairingKey(
                    AdxPairingKeyEntity(
                        keyId = keyMaterial.keyId,
                        role = AdxProtocol.ROLE_LOCAL_AUTOVEX,
                        peerAppName = AdxProtocol.SOURCE_APP_AUTOVEX,
                        algorithm = AdxProtocol.SIGNATURE_ALGORITHM,
                        publicKeySpkiBase64 = keyMaterial.publicKeySpkiBase64,
                        fingerprintSha256 = keyMaterial.fingerprintSha256,
                        keystoreAlias = keyMaterial.keystoreAlias,
                        pairedAt = now,
                        revokedAt = null
                    )
                )
            }
        }
        return AdxLocalIdentity(
            keyId = keyMaterial.keyId,
            publicKeySpkiBase64 = keyMaterial.publicKeySpkiBase64,
            fingerprintSha256 = keyMaterial.fingerprintSha256,
            formattedFingerprint = AdxCryptoManager.formatFingerprintGrouped(keyMaterial.fingerprintSha256),
            keystoreAlias = keyMaterial.keystoreAlias
        )
    }

    suspend fun getActiveTrustedVexFinKey(): AdxPairingKeyEntity? {
        return adxDao.getActivePairingKeyByRoleSync(AdxProtocol.ROLE_PEER_VEXFIN)
    }

    /**
     * Registra uma chave pública ECDSA P-256 do VexFin após conferência manual do fingerprint SHA-256.
     */
    suspend fun registerTrustedVexFinKey(
        publicKeySpkiBase64: String,
        expectedFingerprint: String,
        peerLabel: String = AdxProtocol.DESTINATION_APP_VEXFIN,
        allowReplaceExisting: Boolean = false
    ): Result<AdxPairingKeyEntity> {
        return runCatching {
            val cleanSpki = publicKeySpkiBase64
                .replace("-----BEGIN PUBLIC KEY-----", "")
                .replace("-----END PUBLIC KEY-----", "")
                .replace(Regex("\\s+"), "")
            require(cleanSpki.isNotEmpty()) { "Informe a chave pública SPKI Base64 do VexFin." }

            val normalizedExpected = AdxCryptoManager.normalizeFingerprint(expectedFingerprint)
            require(AdxCryptoManager.isValidSha256Hex(normalizedExpected)) {
                "Fingerprint SHA-256 inválido. Informe exatamente 64 dígitos hexadecimais."
            }

            val parsedPublicKey = AdxCryptoManager.parseEcPublicKeyFromSpkiBase64(cleanSpki)
            val canonicalSpki = AdxCryptoManager.encodeBase64(parsedPublicKey.encoded)
            val computedFingerprint = AdxCryptoManager.sha256Hex(parsedPublicKey.encoded)

            require(computedFingerprint == normalizedExpected) {
                "O fingerprint informado não corresponde à chave pública do VexFin. Pareamento bloqueado por segurança."
            }

            val localKey = adxDao.getActivePairingKeyByRoleSync(AdxProtocol.ROLE_LOCAL_AUTOVEX)
            require(localKey == null || localKey.fingerprintSha256 != computedFingerprint) {
                "A chave informada pertence ao próprio AUTOVEX. Informe a chave pública do VexFin."
            }

            val now = System.currentTimeMillis()
            database.withTransaction {
                val existingTrusted = adxDao.getActivePairingKeyByRoleSync(AdxProtocol.ROLE_PEER_VEXFIN)
                if (existingTrusted != null) {
                    if (existingTrusted.fingerprintSha256 == computedFingerprint) {
                        return@withTransaction existingTrusted
                    }
                    if (!allowReplaceExisting) {
                        throw IllegalStateException(
                            "Já existe uma chave VexFin confiável pareada (${existingTrusted.fingerprintSha256.take(12)}...). Revogue ou confirme explicitamente a substituição."
                        )
                    }
                    adxDao.revokePairingKey(existingTrusted.keyId, now)
                }

                // Se esta chave já existiu revogada no passado, re-registra com keyId determinístico por fingerprint
                val keyId = "vexfin-${computedFingerprint.take(16)}"
                val entity = AdxPairingKeyEntity(
                    keyId = keyId,
                    role = AdxProtocol.ROLE_PEER_VEXFIN,
                    peerAppName = peerLabel.trim().ifBlank { AdxProtocol.DESTINATION_APP_VEXFIN },
                    algorithm = AdxProtocol.SIGNATURE_ALGORITHM,
                    publicKeySpkiBase64 = canonicalSpki,
                    fingerprintSha256 = computedFingerprint,
                    keystoreAlias = null,
                    pairedAt = now,
                    revokedAt = null
                )
                adxDao.upsertPairingKey(entity)
                entity
            }
        }
    }

    suspend fun revokeTrustedVexFinKey(): Result<Boolean> {
        return runCatching {
            val active = adxDao.getActivePairingKeyByRoleSync(AdxProtocol.ROLE_PEER_VEXFIN)
                ?: return@runCatching false
            adxDao.revokePairingKey(active.keyId, System.currentTimeMillis())
            true
        }
    }

    suspend fun findTrustedVexFinKeyByFingerprint(fingerprint: String): AdxPairingKeyEntity? {
        val norm = AdxCryptoManager.normalizeFingerprint(fingerprint)
        if (!AdxCryptoManager.isValidSha256Hex(norm)) return null
        val key = adxDao.getActivePairingKeyByFingerprintSync(norm) ?: return null
        return if (key.role == AdxProtocol.ROLE_PEER_VEXFIN && key.revokedAt == null) key else null
    }
}
