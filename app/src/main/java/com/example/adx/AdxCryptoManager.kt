package com.example.adx

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.PublicKey
import java.security.Signature
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import java.util.Locale
import java.util.TreeMap

data class AdxLocalKeyMaterial(
    val keyId: String,
    val publicKeySpkiBase64: String,
    val fingerprintSha256: String,
    val keystoreAlias: String
)

/**
 * Provedor de chaves de assinatura ECDSA P-256 do transmissor ADX.
 * Em produção utiliza exclusivamente `AndroidKeyStore`, mantendo a chave privada
 * não exportável dentro do hardware/keystore do dispositivo.
 */
interface AdxKeyProvider {
    fun getOrCreateLocalSigningKey(alias: String = AdxProtocol.LOCAL_KEYSTORE_ALIAS): AdxLocalKeyMaterial
    fun signPayload(alias: String = AdxProtocol.LOCAL_KEYSTORE_ALIAS, payloadBytes: ByteArray): ByteArray
}

class AndroidKeyStoreAdxKeyProvider : AdxKeyProvider {
    companion object {
        private const val ANDROID_KEYSTORE_PROVIDER = "AndroidKeyStore"
    }

    override fun getOrCreateLocalSigningKey(alias: String): AdxLocalKeyMaterial {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE_PROVIDER).apply { load(null) }
        val existingCert = keyStore.getCertificate(alias)
        val publicKey: PublicKey = if (existingCert != null && keyStore.containsAlias(alias)) {
            existingCert.publicKey
        } else {
            val kpg = KeyPairGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_EC,
                ANDROID_KEYSTORE_PROVIDER
            )
            val spec = KeyGenParameterSpec.Builder(
                alias,
                KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY
            )
                .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
                .setDigests(KeyProperties.DIGEST_SHA256)
                .build()
            kpg.initialize(spec)
            kpg.generateKeyPair().public
        }

        val spkiBytes = publicKey.encoded
        val spkiBase64 = AdxCryptoManager.encodeBase64(spkiBytes)
        val fingerprint = AdxCryptoManager.sha256Hex(spkiBytes)
        val keyId = "autovex-${fingerprint.take(16)}"

        return AdxLocalKeyMaterial(
            keyId = keyId,
            publicKeySpkiBase64 = spkiBase64,
            fingerprintSha256 = fingerprint,
            keystoreAlias = alias
        )
    }

    override fun signPayload(alias: String, payloadBytes: ByteArray): ByteArray {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE_PROVIDER).apply { load(null) }
        val entry = keyStore.getEntry(alias, null) as? KeyStore.PrivateKeyEntry
            ?: throw IllegalStateException("Chave privada ADX não encontrada no AndroidKeyStore para alias '$alias'.")
        val signature = Signature.getInstance("SHA256withECDSA")
        signature.initSign(entry.privateKey)
        signature.update(payloadBytes)
        return signature.sign()
    }
}

/**
 * Primitivas criptográficas determinísticas do protocolo ADX 1.0:
 * - SHA-256 por arquivo e digest raiz `ADX_ROOT_V1`
 * - Payload exato de assinatura ECDSA P-256 de pacotes e recibos
 * - Codificação/decodificação X.509 SPKI Base64 e fingerprint SHA-256
 * - Verificação de assinatura ECDSA P-256 (`SHA256withECDSA`)
 */
object AdxCryptoManager {

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        val sb = StringBuilder(digest.size * 2)
        for (b in digest) {
            sb.append(String.format(Locale.US, "%02x", b))
        }
        return sb.toString()
    }

    fun sha256HexUtf8(text: String): String = sha256Hex(text.toByteArray(Charsets.UTF_8))

    fun encodeBase64(bytes: ByteArray): String = Base64.getEncoder().encodeToString(bytes)

    fun decodeBase64(base64: String): ByteArray {
        val cleaned = base64
            .replace("-----BEGIN PUBLIC KEY-----", "")
            .replace("-----END PUBLIC KEY-----", "")
            .replace(Regex("\\s+"), "")
        require(cleaned.isNotEmpty()) { "Conteúdo Base64 vazio." }
        return Base64.getDecoder().decode(cleaned)
    }

    fun normalizeFingerprint(raw: String): String {
        return raw.trim()
            .replace(":", "")
            .replace("-", "")
            .replace(Regex("\\s+"), "")
            .lowercase(Locale.US)
    }

    fun isValidSha256Hex(hex: String): Boolean {
        return hex.length == 64 && hex.all { it in '0'..'9' || it in 'a'..'f' }
    }

    fun formatFingerprintGrouped(hex: String): String {
        val norm = normalizeFingerprint(hex)
        return norm.uppercase(Locale.US).chunked(2).joinToString(":")
    }

    /**
     * Calcula o digest raiz determinístico `ADX_ROOT_V1` sobre todos os arquivos do pacote
     * (exceto `integrity.json`), ordenados lexicograficamente pelo caminho relativo no ZIP.
     */
    fun computeAdxRootV1Digest(fileDigests: Map<String, String>): String {
        require(fileDigests.isNotEmpty()) { "Mapa de digests do pacote não pode estar vazio." }
        val sorted = TreeMap<String, String>()
        for ((path, digest) in fileDigests) {
            require(path != "integrity.json") { "integrity.json não entra no cálculo de ADX_ROOT_V1." }
            val normalizedDigest = normalizeFingerprint(digest)
            require(isValidSha256Hex(normalizedDigest)) { "Digest SHA-256 inválido para '$path'." }
            sorted[path] = normalizedDigest
        }
        val sb = StringBuilder()
        sb.append(AdxProtocol.ROOT_DIGEST_ALGORITHM)
        for ((path, digest) in sorted) {
            sb.append('\n').append(path).append(':').append(digest)
        }
        return sha256HexUtf8(sb.toString())
    }

    /**
     * Payload exato assinado via ECDSA P-256 para pacotes `.adx`:
     * `ADX_ROOT_V1|protocolVersion|packageId|sourceApp|destinationApp|syncType|rootDigest`
     */
    fun buildPackageSigningPayload(
        protocolVersion: String = AdxProtocol.PROTOCOL_VERSION,
        packageId: String,
        sourceApp: String = AdxProtocol.SOURCE_APP_AUTOVEX,
        destinationApp: String = AdxProtocol.DESTINATION_APP_VEXFIN,
        syncType: String,
        rootDigest: String
    ): String {
        return listOf(
            AdxProtocol.ROOT_DIGEST_ALGORITHM,
            protocolVersion,
            packageId,
            sourceApp,
            destinationApp,
            syncType,
            normalizeFingerprint(rootDigest)
        ).joinToString("|")
    }

    /**
     * Payload exato assinado via ECDSA P-256 pelo VexFin para `.adxreceipt.json`:
     * `ADX_RECEIPT_V1|protocolVersion|receiptId|packageId|traceId|packageDigest|overallStatus|confirmedCursor|receiptRootSha256`
     */
    fun buildReceiptSigningPayload(
        protocolVersion: String,
        receiptId: String,
        packageId: String,
        traceId: String,
        packageDigest: String,
        overallStatus: String,
        confirmedCursor: Long,
        receiptRootSha256: String
    ): String {
        return listOf(
            "ADX_RECEIPT_V1",
            protocolVersion,
            receiptId,
            packageId,
            traceId,
            normalizeFingerprint(packageDigest),
            overallStatus,
            confirmedCursor.toString(),
            normalizeFingerprint(receiptRootSha256)
        ).joinToString("|")
    }

    fun parseEcPublicKeyFromSpkiBase64(spkiBase64: String): PublicKey {
        val derBytes = decodeBase64(spkiBase64)
        val keySpec = X509EncodedKeySpec(derBytes)
        val keyFactory = KeyFactory.getInstance("EC")
        val publicKey = keyFactory.generatePublic(keySpec)
        val ecKey = publicKey as? ECPublicKey
            ?: throw IllegalArgumentException("Chave pública não é ECDSA.")
        val fieldSize = ecKey.params?.curve?.field?.fieldSize ?: 0
        require(fieldSize == 256) { "Curva ECDSA incompatível: esperado P-256 (256 bits), obtido $fieldSize bits." }
        return publicKey
    }

    fun computeSpkiFingerprintSha256(spkiBase64: String): String {
        val publicKey = parseEcPublicKeyFromSpkiBase64(spkiBase64)
        return sha256Hex(publicKey.encoded)
    }

    fun verifyEcdsaSignature(
        publicKeySpkiBase64: String,
        payloadBytes: ByteArray,
        signatureBase64: String
    ): Boolean {
        return runCatching {
            val publicKey = parseEcPublicKeyFromSpkiBase64(publicKeySpkiBase64)
            val sigBytes = decodeBase64(signatureBase64)
            val verifier = Signature.getInstance("SHA256withECDSA")
            verifier.initVerify(publicKey)
            verifier.update(payloadBytes)
            verifier.verify(sigBytes)
        }.getOrDefault(false)
    }
}
