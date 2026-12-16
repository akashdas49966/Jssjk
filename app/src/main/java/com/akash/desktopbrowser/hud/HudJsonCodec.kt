package com.akash.desktopbrowser.hud

/**
 * Lightweight, zero-dependency JSON parser and serializer for HUD layout profiles and popups.
 * Runs identically on Android runtime and pure JVM unit tests without Android SDK JSON stubs.
 */
internal class JsonObj private constructor(
    private val map: LinkedHashMap<String, Any?>
) {
    constructor() : this(LinkedHashMap())

    constructor(raw: String) : this(LinkedHashMap()) {
        val parsed = MiniJsonParser(raw).parseRootObject()
        map.putAll(parsed.map)
    }

    fun put(key: String, value: Any?): JsonObj {
        map[key] = value
        return this
    }

    fun has(key: String): Boolean = map.containsKey(key)

    fun opt(key: String): Any? = map[key]

    fun keys(): Iterator<String> = map.keys.iterator()

    fun optJSONObject(key: String): JsonObj? = map[key] as? JsonObj

    fun optJSONArray(key: String): JsonArr? = map[key] as? JsonArr

    fun optString(key: String, fallback: String = ""): String {
        val v = map[key] ?: return fallback
        return v.toString()
    }

    fun optInt(key: String, fallback: Int = 0): Int {
        val v = map[key] ?: return fallback
        return when (v) {
            is Number -> v.toInt()
            is String -> v.trim().toDoubleOrNull()?.toInt() ?: fallback
            else -> fallback
        }
    }

    fun optLong(key: String, fallback: Long = 0L): Long {
        val v = map[key] ?: return fallback
        return when (v) {
            is Number -> v.toLong()
            is String -> v.trim().toLongOrNull() ?: fallback
            else -> fallback
        }
    }

    fun optDouble(key: String, fallback: Double = 0.0): Double {
        val v = map[key] ?: return fallback
        return when (v) {
            is Number -> v.toDouble()
            is String -> v.trim().toDoubleOrNull() ?: fallback
            else -> fallback
        }
    }

    fun optBoolean(key: String, fallback: Boolean = false): Boolean {
        val v = map[key] ?: return fallback
        return when (v) {
            is Boolean -> v
            is String -> when {
                v.equals("true", ignoreCase = true) -> true
                v.equals("false", ignoreCase = true) -> false
                else -> fallback
            }
            else -> fallback
        }
    }

    override fun toString(): String = toString(indentFactor = 0)

    fun toString(indentFactor: Int): String = buildString {
        writeObject(this, this@JsonObj, indentFactor, depth = 0)
    }

    internal fun rawEntries(): Map<String, Any?> = map
}

internal class JsonArr private constructor(
    private val list: ArrayList<Any?>
) {
    constructor() : this(ArrayList())

    constructor(items: Collection<*>) : this(ArrayList(items))

    fun put(value: Any?): JsonArr {
        list.add(value)
        return this
    }

    fun length(): Int = list.size

    fun optJSONObject(index: Int): JsonObj? = list.getOrNull(index) as? JsonObj

    fun optString(index: Int, fallback: String = ""): String {
        val v = list.getOrNull(index) ?: return fallback
        return v.toString()
    }

    internal fun rawItems(): List<Any?> = list

    override fun toString(): String = buildString {
        writeArray(this, this@JsonArr, indentFactor = 0, depth = 0)
    }
}

private class MiniJsonParser(private val src: String) {
    private var pos = 0

    fun parseRootObject(): JsonObj {
        skipWhitespace()
        if (pos >= src.length || src[pos] != '{') {
            throw IllegalArgumentException("Expected '{' at position $pos")
        }
        val obj = parseObject()
        skipWhitespace()
        if (pos < src.length) {
            throw IllegalArgumentException("Unexpected trailing character '${src[pos]}' at position $pos")
        }
        return obj
    }

    private fun parseValue(): Any? {
        skipWhitespace()
        if (pos >= src.length) throw IllegalArgumentException("Unexpected end of JSON")
        return when (val ch = src[pos]) {
            '{' -> parseObject()
            '[' -> parseArray()
            '"' -> parseString()
            't', 'f' -> parseBoolean()
            'n' -> parseNull()
            '-', in '0'..'9' -> parseNumber()
            else -> throw IllegalArgumentException("Unexpected token '$ch' at position $pos")
        }
    }

    private fun parseObject(): JsonObj {
        pos++ // '{'
        val obj = JsonObj()
        skipWhitespace()
        if (pos < src.length && src[pos] == '}') {
            pos++
            return obj
        }
        while (true) {
            skipWhitespace()
            if (pos >= src.length || src[pos] != '"') {
                throw IllegalArgumentException("Expected string key at position $pos")
            }
            val key = parseString()
            skipWhitespace()
            if (pos >= src.length || src[pos] != ':') {
                throw IllegalArgumentException("Expected ':' after key '$key' at position $pos")
            }
            pos++
            val value = parseValue()
            obj.put(key, value)
            skipWhitespace()
            if (pos >= src.length) throw IllegalArgumentException("Unterminated JSON object")
            when (src[pos]) {
                ',' -> pos++
                '}' -> {
                    pos++
                    return obj
                }
                else -> throw IllegalArgumentException("Expected ',' or '}' at position $pos")
            }
        }
    }

    private fun parseArray(): JsonArr {
        pos++ // '['
        val arr = JsonArr()
        skipWhitespace()
        if (pos < src.length && src[pos] == ']') {
            pos++
            return arr
        }
        while (true) {
            arr.put(parseValue())
            skipWhitespace()
            if (pos >= src.length) throw IllegalArgumentException("Unterminated JSON array")
            when (src[pos]) {
                ',' -> pos++
                ']' -> {
                    pos++
                    return arr
                }
                else -> throw IllegalArgumentException("Expected ',' or ']' at position $pos")
            }
        }
    }

    private fun parseString(): String {
        pos++ // opening '"'
        val sb = StringBuilder()
        while (pos < src.length) {
            val ch = src[pos++]
            when (ch) {
                '"' -> return sb.toString()
                '\\' -> {
                    if (pos >= src.length) throw IllegalArgumentException("Unterminated escape")
                    when (val esc = src[pos++]) {
                        '"' -> sb.append('"')
                        '\\' -> sb.append('\\')
                        '/' -> sb.append('/')
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            if (pos + 4 > src.length) throw IllegalArgumentException("Invalid unicode escape")
                            val hex = src.substring(pos, pos + 4)
                            pos += 4
                            sb.append(hex.toInt(16).toChar())
                        }
                        else -> throw IllegalArgumentException("Invalid escape '\\$esc'")
                    }
                }
                else -> sb.append(ch)
            }
        }
        throw IllegalArgumentException("Unterminated JSON string")
    }

    private fun parseBoolean(): Boolean {
        return if (src.startsWith("true", pos)) {
            pos += 4
            true
        } else if (src.startsWith("false", pos)) {
            pos += 5
            false
        } else {
            throw IllegalArgumentException("Invalid boolean at position $pos")
        }
    }

    private fun parseNull(): Any? {
        if (src.startsWith("null", pos)) {
            pos += 4
            return null
        }
        throw IllegalArgumentException("Invalid null literal at position $pos")
    }

    private fun parseNumber(): Number {
        val start = pos
        if (src[pos] == '-') pos++
        while (pos < src.length && src[pos] in '0'..'9') pos++
        var isFloat = false
        if (pos < src.length && src[pos] == '.') {
            isFloat = true
            pos++
            while (pos < src.length && src[pos] in '0'..'9') pos++
        }
        if (pos < src.length && (src[pos] == 'e' || src[pos] == 'E')) {
            isFloat = true
            pos++
            if (pos < src.length && (src[pos] == '+' || src[pos] == '-')) pos++
            while (pos < src.length && src[pos] in '0'..'9') pos++
        }
        val numStr = src.substring(start, pos)
        return if (isFloat) {
            numStr.toDoubleOrNull() ?: throw IllegalArgumentException("Invalid number '$numStr'")
        } else {
            numStr.toLongOrNull() ?: numStr.toDoubleOrNull()
                ?: throw IllegalArgumentException("Invalid number '$numStr'")
        }
    }

    private fun skipWhitespace() {
        while (pos < src.length && src[pos].isWhitespace()) {
            pos++
        }
    }
}

private fun writeObject(sb: StringBuilder, obj: JsonObj, indentFactor: Int, depth: Int) {
    val entries = obj.rawEntries()
    if (entries.isEmpty()) {
        sb.append("{}")
        return
    }
    sb.append('{')
    var first = true
    for ((k, v) in entries) {
        if (!first) sb.append(',')
        first = false
        if (indentFactor > 0) {
            sb.append('\n')
            repeat((depth + 1) * indentFactor) { sb.append(' ') }
        }
        writeEscapedString(sb, k)
        sb.append(if (indentFactor > 0) ": " else ":")
        writeValue(sb, v, indentFactor, depth + 1)
    }
    if (indentFactor > 0) {
        sb.append('\n')
        repeat(depth * indentFactor) { sb.append(' ') }
    }
    sb.append('}')
}

private fun writeArray(sb: StringBuilder, arr: JsonArr, indentFactor: Int, depth: Int) {
    val items = arr.rawItems()
    if (items.isEmpty()) {
        sb.append("[]")
        return
    }
    sb.append('[')
    items.forEachIndexed { idx, v ->
        if (idx > 0) sb.append(',')
        if (indentFactor > 0) {
            sb.append('\n')
            repeat((depth + 1) * indentFactor) { sb.append(' ') }
        }
        writeValue(sb, v, indentFactor, depth + 1)
    }
    if (indentFactor > 0) {
        sb.append('\n')
        repeat(depth * indentFactor) { sb.append(' ') }
    }
    sb.append(']')
}

private fun writeValue(sb: StringBuilder, value: Any?, indentFactor: Int, depth: Int) {
    when (value) {
        null -> sb.append("null")
        is JsonObj -> writeObject(sb, value, indentFactor, depth)
        is JsonArr -> writeArray(sb, value, indentFactor, depth)
        is Boolean -> sb.append(value.toString())
        is Double -> {
            if (value.isNaN() || value.isInfinite()) sb.append("0")
            else sb.append(value.toString())
        }
        is Float -> {
            if (value.isNaN() || value.isInfinite()) sb.append("0")
            else sb.append(value.toString())
        }
        is Number -> sb.append(value.toString())
        else -> writeEscapedString(sb, value.toString())
    }
}

private fun writeEscapedString(sb: StringBuilder, s: String) {
    sb.append('"')
    for (ch in s) {
        when (ch) {
            '"' -> sb.append("\\\"")
            '\\' -> sb.append("\\\\")
            '\b' -> sb.append("\\b")
            '\u000C' -> sb.append("\\f")
            '\n' -> sb.append("\\n")
            '\r' -> sb.append("\\r")
            '\t' -> sb.append("\\t")
            else -> if (ch.code < 0x20) {
                sb.append("\\u%04x".format(ch.code))
            } else {
                sb.append(ch)
            }
        }
    }
    sb.append('"')
}
