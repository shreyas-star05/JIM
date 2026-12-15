package com.shreyas.jim.core

/**
 * Small JSON reader and writer with no dependencies, so the core module stays plain Kotlin.
 * Objects become Map<String, Any?> (insertion order kept), arrays List<Any?>,
 * integers Long, other numbers Double.
 */
object Json {

    class ParseException(message: String) : Exception(message)

    fun write(value: Any?): String = StringBuilder().also { write(value, it) }.toString()

    private fun write(v: Any?, sb: StringBuilder) {
        when (v) {
            null -> sb.append("null")
            is String -> str(v, sb)
            is Boolean -> sb.append(v)
            is Int, is Long, is Short, is Byte -> sb.append(v.toString())
            is Double -> if (v.isFinite()) sb.append(v.toString()) else sb.append("null")
            is Float -> write(v.toDouble(), sb)
            is Map<*, *> -> {
                sb.append('{')
                var first = true
                for ((k, value) in v) {
                    if (value == null) continue
                    if (!first) sb.append(',')
                    first = false
                    str(k as String, sb)
                    sb.append(':')
                    write(value, sb)
                }
                sb.append('}')
            }
            is Iterable<*> -> {
                sb.append('[')
                var first = true
                for (item in v) {
                    if (!first) sb.append(',')
                    first = false
                    write(item, sb)
                }
                sb.append(']')
            }
            else -> throw IllegalArgumentException("cannot write ${v::class.simpleName} as JSON")
        }
    }

    private fun str(s: String, sb: StringBuilder) {
        sb.append('"')
        for (c in s) {
            when (c) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                else -> if (c < ' ') sb.append("\\u%04x".format(c.code)) else sb.append(c)
            }
        }
        sb.append('"')
    }

    fun parse(text: String): Any? {
        val p = Parser(text)
        p.ws()
        val v = p.value()
        p.ws()
        if (p.i != text.length) throw ParseException("unexpected text at ${p.i}")
        return v
    }

    private class Parser(val s: String) {
        var i = 0
        var depth = 0

        fun ws() {
            while (i < s.length && s[i] in " \t\r\n") i++
        }

        fun fail(msg: String): Nothing = throw ParseException("$msg at $i")

        fun value(): Any? {
            if (i >= s.length) fail("unexpected end")
            return when (val c = s[i]) {
                '{' -> obj()
                '[' -> arr()
                '"' -> string()
                't' -> lit("true", true)
                'f' -> lit("false", false)
                'n' -> lit("null", null)
                else -> if (c == '-' || c.isDigit()) number() else fail("unexpected '$c'")
            }
        }

        fun lit(word: String, v: Any?): Any? {
            if (!s.startsWith(word, i)) fail("expected $word")
            i += word.length
            return v
        }

        fun obj(): Map<String, Any?> {
            if (++depth > 64) fail("nested too deep")
            i++
            val m = LinkedHashMap<String, Any?>()
            ws()
            if (i < s.length && s[i] == '}') {
                i++; depth--; return m
            }
            while (true) {
                ws()
                if (i >= s.length || s[i] != '"') fail("expected a key")
                val k = string()
                ws()
                if (i >= s.length || s[i] != ':') fail("expected ':'")
                i++
                ws()
                m[k] = value()
                ws()
                if (i >= s.length) fail("unexpected end")
                when (s[i]) {
                    ',' -> i++
                    '}' -> {
                        i++; depth--; return m
                    }
                    else -> fail("expected ',' or '}'")
                }
            }
        }

        fun arr(): List<Any?> {
            if (++depth > 64) fail("nested too deep")
            i++
            val l = ArrayList<Any?>()
            ws()
            if (i < s.length && s[i] == ']') {
                i++; depth--; return l
            }
            while (true) {
                ws()
                l += value()
                ws()
                if (i >= s.length) fail("unexpected end")
                when (s[i]) {
                    ',' -> i++
                    ']' -> {
                        i++; depth--; return l
                    }
                    else -> fail("expected ',' or ']'")
                }
            }
        }

        fun string(): String {
            i++
            val sb = StringBuilder()
            while (true) {
                if (i >= s.length) fail("unterminated string")
                val c = s[i++]
                when (c) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (i >= s.length) fail("bad escape")
                        when (val e = s[i++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (i + 4 > s.length) fail("bad unicode escape")
                                sb.append(s.substring(i, i + 4).toInt(16).toChar())
                                i += 4
                            }
                            else -> fail("bad escape '\\$e'")
                        }
                    }
                    else -> sb.append(c)
                }
            }
        }

        fun number(): Any {
            val start = i
            if (s[i] == '-') i++
            while (i < s.length && s[i].isDigit()) i++
            var frac = false
            if (i < s.length && s[i] == '.') {
                frac = true; i++
                while (i < s.length && s[i].isDigit()) i++
            }
            if (i < s.length && (s[i] == 'e' || s[i] == 'E')) {
                frac = true; i++
                if (i < s.length && (s[i] == '+' || s[i] == '-')) i++
                while (i < s.length && s[i].isDigit()) i++
            }
            val t = s.substring(start, i)
            if (t == "-" || t.isEmpty()) fail("bad number")
            return if (frac) t.toDouble() else t.toLongOrNull() ?: t.toDouble()
        }
    }
}

/** Typed, forgiving reads from a parsed object: missing fields fall back to defaults. */
@Suppress("UNCHECKED_CAST")
class JsonObj(val map: Map<String, Any?>) {
    fun str(k: String, d: String = ""): String = map[k] as? String ?: d
    fun strOrNull(k: String): String? = map[k] as? String
    fun long(k: String, d: Long = 0L): Long = (map[k] as? Number)?.toLong() ?: d
    fun longOrNull(k: String): Long? = (map[k] as? Number)?.toLong()
    fun int(k: String, d: Int = 0): Int = (map[k] as? Number)?.toInt() ?: d
    fun intOrNull(k: String): Int? = (map[k] as? Number)?.toInt()
    fun double(k: String, d: Double = 0.0): Double = (map[k] as? Number)?.toDouble() ?: d
    fun doubleOrNull(k: String): Double? = (map[k] as? Number)?.toDouble()
    fun bool(k: String, d: Boolean = false): Boolean = map[k] as? Boolean ?: d
    fun has(k: String): Boolean = map[k] != null
    fun objOrNull(k: String): JsonObj? = (map[k] as? Map<String, Any?>)?.let { JsonObj(it) }
    fun list(k: String): List<Any?> = map[k] as? List<Any?> ?: emptyList()
    fun objs(k: String): List<JsonObj> = list(k).mapNotNull { (it as? Map<String, Any?>)?.let { m -> JsonObj(m) } }
    fun strs(k: String): List<String> = list(k).mapNotNull { it as? String }
    fun doubles(k: String): List<Double> = list(k).mapNotNull { (it as? Number)?.toDouble() }
    fun longs(k: String): List<Long> = list(k).mapNotNull { (it as? Number)?.toLong() }
}
