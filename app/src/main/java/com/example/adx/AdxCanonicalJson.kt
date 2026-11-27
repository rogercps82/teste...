package com.example.adx

import java.math.BigDecimal
import java.math.RoundingMode
import java.util.TreeMap

/**
 * Serializador JSON canônico determinístico UTF-8 (ADX_CANONICAL_JSON_V1).
 *
 * Garantias:
 * - Chaves de objetos ordenadas lexicograficamente em ordem crescente.
 * - Sem espaços em branco insignificantes.
 * - Inteiros e decimais normalizados sem notação científica, sem zeros à direita
 *   desnecessários e sem zero negativo (`-0` -> `0`).
 * - Rejeição estrita de `NaN` e `Infinity`.
 * - Conversão monetária determinística para centavos inteiros (`Long`) usando `BigDecimal`.
 */
sealed class AdxJsonValue {
    data class Obj(val entries: Map<String, AdxJsonValue>) : AdxJsonValue()
    data class Arr(val items: List<AdxJsonValue>) : AdxJsonValue()
    data class Str(val value: String) : AdxJsonValue()
    data class IntNum(val value: Long) : AdxJsonValue()
    data class DecNum(val value: BigDecimal) : AdxJsonValue()
    data class Bool(val value: Boolean) : AdxJsonValue()
    data object Null : AdxJsonValue()
}

class AdxJsonObjectBuilder {
    private val map = TreeMap<String, AdxJsonValue>()

    fun put(key: String, value: AdxJsonValue) {
        map[key] = value
    }

    fun put(key: String, value: String?) {
        map[key] = if (value == null) AdxJsonValue.Null else AdxJsonValue.Str(value)
    }

    fun put(key: String, value: Long?) {
        map[key] = if (value == null) AdxJsonValue.Null else AdxJsonValue.IntNum(value)
    }

    fun put(key: String, value: Int?) {
        map[key] = if (value == null) AdxJsonValue.Null else AdxJsonValue.IntNum(value.toLong())
    }

    fun put(key: String, value: Boolean?) {
        map[key] = if (value == null) AdxJsonValue.Null else AdxJsonValue.Bool(value)
    }

    fun putDecimal(key: String, value: Double?) {
        map[key] = if (value == null) AdxJsonValue.Null else AdxCanonicalJson.decimalFromDouble(value)
    }

    fun putDecimal(key: String, value: BigDecimal?) {
        map[key] = if (value == null) AdxJsonValue.Null else AdxJsonValue.DecNum(value)
    }

    fun putCents(key: String, amountDouble: Double?) {
        map[key] = if (amountDouble == null) {
            AdxJsonValue.Null
        } else {
            AdxJsonValue.IntNum(AdxCanonicalJson.doubleToCents(amountDouble))
        }
    }

    fun putArray(key: String, items: List<AdxJsonValue>) {
        map[key] = AdxJsonValue.Arr(items)
    }

    fun putStringArray(key: String, items: List<String>) {
        map[key] = AdxJsonValue.Arr(items.map { AdxJsonValue.Str(it) })
    }

    fun putObject(key: String, block: AdxJsonObjectBuilder.() -> Unit) {
        val child = AdxJsonObjectBuilder().apply(block).build()
        map[key] = child
    }

    fun build(): AdxJsonValue.Obj = AdxJsonValue.Obj(map)
}

object AdxCanonicalJson {

    fun obj(block: AdxJsonObjectBuilder.() -> Unit): AdxJsonValue.Obj =
        AdxJsonObjectBuilder().apply(block).build()

    fun arr(items: List<AdxJsonValue>): AdxJsonValue.Arr = AdxJsonValue.Arr(items)

    fun doubleToCents(amount: Double): Long {
        require(amount.isFinite()) { "Valor monetário não finito rejeitado na serialização ADX: $amount" }
        val normalized = if (amount == 0.0) 0.0 else amount
        return BigDecimal.valueOf(normalized)
            .movePointRight(2)
            .setScale(0, RoundingMode.HALF_UP)
            .longValueExact()
    }

    fun decimalFromDouble(value: Double): AdxJsonValue.DecNum {
        require(value.isFinite()) { "Valor numérico não finito rejeitado na serialização ADX: $value" }
        val normalized = if (value == 0.0) 0.0 else value
        return AdxJsonValue.DecNum(BigDecimal.valueOf(normalized))
    }

    fun formatCanonicalNumber(value: BigDecimal): String {
        if (value.compareTo(BigDecimal.ZERO) == 0) {
            return "0"
        }
        val stripped = value.stripTrailingZeros()
        val plain = if (stripped.scale() < 0) {
            stripped.setScale(0).toPlainString()
        } else {
            stripped.toPlainString()
        }
        return if (plain == "-0") "0" else plain
    }

    fun serialize(value: AdxJsonValue): String {
        val sb = StringBuilder(256)
        writeValue(value, sb)
        return sb.toString()
    }

    fun serializeToUtf8Bytes(value: AdxJsonValue): ByteArray =
        serialize(value).toByteArray(Charsets.UTF_8)

    /**
     * Converte um org.json.JSONObject/JSONArray arbitrário em JSON canônico determinístico
     * (usado na verificação de `receiptRootSha256` de recibos recebidos).
     */
    fun canonicalizeOrgJson(any: Any?): AdxJsonValue {
        return when (any) {
            null, org.json.JSONObject.NULL -> AdxJsonValue.Null
            is org.json.JSONObject -> {
                val sorted = TreeMap<String, AdxJsonValue>()
                val keys = any.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    sorted[key] = canonicalizeOrgJson(any.opt(key))
                }
                AdxJsonValue.Obj(sorted)
            }
            is org.json.JSONArray -> {
                val list = ArrayList<AdxJsonValue>(any.length())
                for (i in 0 until any.length()) {
                    list.add(canonicalizeOrgJson(any.opt(i)))
                }
                AdxJsonValue.Arr(list)
            }
            is Boolean -> AdxJsonValue.Bool(any)
            is Int -> AdxJsonValue.IntNum(any.toLong())
            is Long -> AdxJsonValue.IntNum(any)
            is Double -> decimalFromDouble(any)
            is Float -> decimalFromDouble(any.toDouble())
            is BigDecimal -> AdxJsonValue.DecNum(any)
            is String -> AdxJsonValue.Str(any)
            else -> throw IllegalArgumentException("Tipo JSON não suportado na canonicalização ADX: ${any::class.java.name}")
        }
    }

    private fun writeValue(value: AdxJsonValue, sb: StringBuilder) {
        when (value) {
            is AdxJsonValue.Null -> sb.append("null")
            is AdxJsonValue.Bool -> sb.append(if (value.value) "true" else "false")
            is AdxJsonValue.IntNum -> sb.append(if (value.value == 0L) 0L else value.value)
            is AdxJsonValue.DecNum -> sb.append(formatCanonicalNumber(value.value))
            is AdxJsonValue.Str -> writeEscapedString(value.value, sb)
            is AdxJsonValue.Arr -> {
                sb.append('[')
                value.items.forEachIndexed { idx, item ->
                    if (idx > 0) sb.append(',')
                    writeValue(item, sb)
                }
                sb.append(']')
            }
            is AdxJsonValue.Obj -> {
                sb.append('{')
                val sorted = if (value.entries is TreeMap) value.entries else TreeMap(value.entries)
                var first = true
                for ((k, v) in sorted) {
                    if (!first) sb.append(',')
                    first = false
                    writeEscapedString(k, sb)
                    sb.append(':')
                    writeValue(v, sb)
                }
                sb.append('}')
            }
        }
    }

    private fun writeEscapedString(str: String, sb: StringBuilder) {
        sb.append('"')
        for (ch in str) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> {
                    if (ch.code < 0x20) {
                        sb.append(String.format("\\u%04x", ch.code))
                    } else {
                        sb.append(ch)
                    }
                }
            }
        }
        sb.append('"')
    }
}
