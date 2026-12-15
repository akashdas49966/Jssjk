package com.akash.desktopbrowser.data

data class UserscriptMetadata(
    val name: String,
    val version: String,
    val description: String,
    val matches: List<String>,
    val excludes: List<String>,
    val runAt: String
)

object UserscriptParser {

    fun parse(source: String): UserscriptMetadata {
        var name = "Custom Script"
        var version = "1.0"
        var description = ""
        val matches = mutableListOf<String>()
        val excludes = mutableListOf<String>()
        var runAt = "document-end"

        var inHeader = false
        source.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.contains("==UserScript==")) {
                inHeader = true
                return@forEach
            }
            if (line.contains("==/UserScript==")) {
                inHeader = false
                return@forEach
            }
            if (!inHeader) return@forEach

            val clean = line.removePrefix("//").trim()
            if (!clean.startsWith("@")) return@forEach

            val parts = clean.split(Regex("\\s+"), limit = 2)
            val directive = parts[0].lowercase()
            val value = parts.getOrNull(1)?.trim().orEmpty()
            if (value.isEmpty()) return@forEach

            when (directive) {
                "@name" -> name = value
                "@version" -> version = value
                "@description" -> description = value
                "@match", "@include" -> matches.add(value)
                "@exclude" -> excludes.add(value)
                "@run-at" -> runAt = value.lowercase()
            }
        }

        if (matches.isEmpty()) {
            matches.add("*://*/*")
        }

        return UserscriptMetadata(
            name = name,
            version = version,
            description = description,
            matches = matches,
            excludes = excludes,
            runAt = runAt
        )
    }

    fun matchesUrl(url: String, matches: List<String>, excludes: List<String>): Boolean {
        if (!url.startsWith("http://", ignoreCase = true) &&
            !url.startsWith("https://", ignoreCase = true)
        ) {
            return false
        }
        val excluded = excludes.any { pattern -> globMatches(pattern.trim(), url) }
        if (excluded) return false
        if (matches.isEmpty()) return true
        return matches.any { pattern -> globMatches(pattern.trim(), url) }
    }

    fun wrapForInjection(source: String): String {
        return """
            (function() {
              try {
                $source
              } catch (__akashUserScriptErr) {
                console.warn('Userscript error:', __akashUserScriptErr);
              }
            })();
        """.trimIndent()
    }

    private fun globMatches(pattern: String, target: String): Boolean {
        if (pattern.isBlank()) return false
        if (pattern == "*" || pattern == "*://*/*") return true
        val regexSb = StringBuilder("^")
        pattern.forEach { ch ->
            when (ch) {
                '*' -> regexSb.append(".*")
                '?' -> regexSb.append(".")
                '.', '+', '(', ')', '[', ']', '{', '}', '^', '$', '|', '\\' -> {
                    regexSb.append('\\').append(ch)
                }
                else -> regexSb.append(ch)
            }
        }
        regexSb.append("$")
        return runCatching {
            Regex(regexSb.toString(), RegexOption.IGNORE_CASE).containsMatchIn(target)
        }.getOrDefault(false)
    }
}
