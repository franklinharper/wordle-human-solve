package com.franklinharper.wordle.deck

// --- A tiny ordered JSON model, dumped the way Python's
// json.dumps dumps by default (", " and ": " separators,
// ensure_ascii escaping) so the col row's models/decks strings
// match genanki's byte-for-byte.

sealed interface JVal

data class JObj(
    val entries: List<Pair<String, JVal>>,
) : JVal

data class JArr(
    val items: List<JVal>,
) : JVal

data class JStr(
    val value: String,
) : JVal

data class JNum(
    val value: Long,
) : JVal

data class JBool(
    val value: Boolean,
) : JVal

data object JNull : JVal

fun dumpJson(value: JVal): String {
    val out = StringBuilder()
    writeJson(value, out)
    return out.toString()
}

private fun writeJson(
    value: JVal,
    out: StringBuilder,
) {
    when (value) {
        is JObj -> {
            out.append('{')
            value.entries.forEachIndexed { i, (key, v) ->
                if (i > 0) out.append(", ")
                writeJsonString(key, out)
                out.append(": ")
                writeJson(v, out)
            }
            out.append('}')
        }

        is JArr -> {
            out.append('[')
            value.items.forEachIndexed { i, v ->
                if (i > 0) out.append(", ")
                writeJson(v, out)
            }
            out.append(']')
        }

        is JStr -> {
            writeJsonString(value.value, out)
        }

        is JNum -> {
            out.append(value.value)
        }

        is JBool -> {
            out.append(if (value.value) "true" else "false")
        }

        JNull -> {
            out.append("null")
        }
    }
}

private fun writeJsonString(
    s: String,
    out: StringBuilder,
) {
    out.append('"')
    for (ch in s) {
        when {
            ch == '"' -> {
                out.append("\\\"")
            }

            ch == '\\' -> {
                out.append("\\\\")
            }

            ch == '\n' -> {
                out.append("\\n")
            }

            ch == '\r' -> {
                out.append("\\r")
            }

            ch == '\t' -> {
                out.append("\\t")
            }

            ch == '\b' -> {
                out.append("\\b")
            }

            ch == '\u000C' -> {
                out.append("\\f")
            }

            ch < ' ' || ch > '~' -> {
                out.append("\\u%04x".format(ch.code))
            }

            else -> {
                out.append(ch)
            }
        }
    }
    out.append('"')
}
