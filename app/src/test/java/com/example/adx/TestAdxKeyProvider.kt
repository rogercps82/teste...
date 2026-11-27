package com.example.adx

import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.ECGenParameterSpec

/**
 * Provedor ECDSA P-256 em memória exclusivo para testes JVM/Robolectric.
 * Nunca utilizado em código de produção (`src/main` utiliza exclusivamente `AndroidKeyStore`).
 */
class TestAdxKeyProvider : AdxKeyProvider {

    private val keyPairs = mutableMapOf<String, KeyPair>()

    override fun getOrCreateLocalSigningKey(alias: String): AdxLocalKeyMaterial {
        val kp = keyPairs.getOrPut(alias) { generateEcP256KeyPair() }
        val spkiBytes = kp.public.encoded
        val spkiBase64 = AdxCryptoManager.encodeBase64(spkiBytes)
        val fingerprint = AdxCryptoManager.sha256Hex(spkiBytes)
        return AdxLocalKeyMaterial(
            keyId = "autovex-${fingerprint.take(16)}",
            publicKeySpkiBase64 = spkiBase64,
            fingerprintSha256 = fingerprint,
            keystoreAlias = alias
        )
    }

    override fun signPayload(alias: String, payloadBytes: ByteArray): ByteArray {
        val kp = keyPairs[alias]
            ?: throw IllegalStateException("Chave de teste não inicializada para alias '$alias'.")
        val sig = Signature.getInstance("SHA256withECDSA")
        sig.initSign(kp.private)
        sig.update(payloadBytes)
        return sig.sign()
    }

    companion object {
        fun generateEcP256KeyPair(): KeyPair {
            val kpg = KeyPairGenerator.getInstance("EC")
            kpg.initialize(ECGenParameterSpec("secp256r1"))
            return kpg.generateKeyPair()
        }
    }
}

/**
 * Simulador criptográfico de assinatura de recibo `.adxreceipt.json` em testes JVM/Robolectric,
 * usando um par de chaves ECDSA P-256 real para validar a verificação de assinatura no AUTOVEX.
 */
class TestVexFinReceiptSigner(
    val keyPair: KeyPair = TestAdxKeyProvider.generateEcP256KeyPair(),
    val peerDeviceUuid: String = "11111111-2222-4333-8444-555555555555"
) {
    val publicKeySpkiBase64: String = AdxCryptoManager.encodeBase64(keyPair.public.encoded)
    val fingerprintSha256: String = AdxCryptoManager.sha256Hex(keyPair.public.encoded)

    data class ReceiptItemInput(
        val changeId: String? = null,
        val changeSequence: Long? = null,
        val entityType: String? = null,
        val entitySyncUuid: String? = null,
        val status: String,
        val code: String? = null,
        val message: String? = null
    )

    fun buildSignedReceiptJson(
        receiptId: String,
        packageId: String,
        traceId: String,
        packageDigest: String,
        overallStatus: String,
        confirmedCursor: Long,
        items: List<ReceiptItemInput> = emptyList(),
        diagnosticMessage: String? = null,
        protocolVersion: String = AdxProtocol.PROTOCOL_VERSION,
        sourceApp: String = AdxProtocol.DESTINATION_APP_VEXFIN,
        destinationApp: String = AdxProtocol.SOURCE_APP_AUTOVEX,
        signerFingerprintOverride: String? = null,
        corruptSignature: Boolean = false
    ): JSONObject {
        val body = JSONObject().apply {
            put("protocolVersion", protocolVersion)
            put("sourceApp", sourceApp)
            put("destinationApp", destinationApp)
            put("receiptId", receiptId)
            put("packageId", packageId)
            put("traceId", traceId)
            put("packageDigest", packageDigest)
            put("peerDeviceUuid", peerDeviceUuid)
            put("overallStatus", overallStatus)
            put("confirmedCursor", confirmedCursor)
            if (!diagnosticMessage.isNullOrBlank()) {
                put("diagnosticMessage", diagnosticMessage)
            }
            val arr = JSONArray()
            items.forEach { item ->
                arr.put(JSONObject().apply {
                    item.changeId?.let { put("changeId", it) }
                    item.changeSequence?.let { put("changeSequence", it) }
                    item.entityType?.let { put("entityType", it) }
                    item.entitySyncUuid?.let { put("entitySyncUuid", it) }
                    put("status", item.status)
                    item.code?.let { put("code", it) }
                    item.message?.let { put("message", it) }
                })
            }
            put("items", arr)
        }

        val canonicalBodyBytes = AdxCanonicalJson.serializeToUtf8Bytes(
            AdxCanonicalJson.canonicalizeOrgJson(body)
        )
        val receiptRootSha256 = AdxCryptoManager.sha256Hex(canonicalBodyBytes)

        val signingPayload = AdxCryptoManager.buildReceiptSigningPayload(
            protocolVersion = protocolVersion,
            receiptId = receiptId,
            packageId = packageId,
            traceId = traceId,
            packageDigest = packageDigest,
            overallStatus = overallStatus,
            confirmedCursor = confirmedCursor,
            receiptRootSha256 = receiptRootSha256
        )

        val sig = Signature.getInstance("SHA256withECDSA")
        sig.initSign(keyPair.private)
        sig.update(signingPayload.toByteArray(Charsets.UTF_8))
        val sigBytes = sig.sign()
        if (corruptSignature) {
            sigBytes[sigBytes.lastIndex] = (sigBytes[sigBytes.lastIndex].toInt() xor 0xFF).toByte()
        }

        body.put("receiptRootSha256", receiptRootSha256)
        body.put("signature", JSONObject().apply {
            put("algorithm", AdxProtocol.SIGNATURE_ALGORITHM)
            put("signerFingerprintSha256", signerFingerprintOverride ?: fingerprintSha256)
            put("signatureBase64", AdxCryptoManager.encodeBase64(sigBytes))
        })
        return body
    }
}
