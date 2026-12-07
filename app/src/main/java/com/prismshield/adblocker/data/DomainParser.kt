package com.prismshield.adblocker.data

/**
 * Normalizes and parses single domains or multi-line bulk lists supporting:
 * - Plain domains: ads.example.com
 * - Wildcard prefixes: *.doubleclick.net
 * - Hosts file entries: 0.0.0.0 ads.example.com, 127.0.0.1 tracker.net
 * - Adblock / Brave filter syntax: ||ads.example.com^, @@||safe.example.com^
 * - Full URLs: https://ads.example.com/banner?id=1
 * - Comma or space separated lists
 */
object DomainParser {

    private val DOMAIN_REGEX = Regex(
        """^(\*\.)?([a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\.)+[a-z]{2,63}$"""
    )

    data class ParsedEntry(
        val domain: String,
        val action: RuleAction
    )

    data class BulkParseResult(
        val entries: List<ParsedEntry>,
        val invalidLines: List<String>,
        val duplicateCount: Int,
        val commentCount: Int
    )

    fun normalizeSingle(rawInput: String): ParsedEntry? {
        var text = rawInput.trim()
        if (text.isEmpty()) return null

        // Ignore comments
        if (text.startsWith("#") || text.startsWith("!") || text.startsWith("//")) {
            return null
        }

        // Strip inline comments
        val hashIdx = text.indexOf('#')
        if (hashIdx > 0) {
            text = text.substring(0, hashIdx).trim()
        }

        var action = RuleAction.BLOCK

        // Adblock exception rule: @@||domain.com^
        if (text.startsWith("@@")) {
            action = RuleAction.ALLOW
            text = text.removePrefix("@@").trim()
        }

        // Adblock domain anchor: ||domain.com^$third-party
        if (text.startsWith("||")) {
            text = text.removePrefix("||")
            val caretIdx = text.indexOf('^')
            if (caretIdx >= 0) {
                text = text.substring(0, caretIdx)
            }
            val dollarIdx = text.indexOf('$')
            if (dollarIdx >= 0) {
                text = text.substring(0, dollarIdx)
            }
            val slashIdx = text.indexOf('/')
            if (slashIdx >= 0) {
                text = text.substring(0, slashIdx)
            }
        }

        // Hosts format: "0.0.0.0 example.com" or "127.0.0.1 example.com" or "::1 example.com"
        val whitespaceParts = text.split(Regex("""\s+"""))
        if (whitespaceParts.size >= 2 && isLoopbackOrZeroIp(whitespaceParts[0])) {
            text = whitespaceParts[1]
        } else if (whitespaceParts.size == 1) {
            text = whitespaceParts[0]
        }

        // Strip URL scheme, userinfo, port, path, query
        if (text.contains("://")) {
            text = text.substringAfter("://")
        }
        if (text.contains("@")) {
            text = text.substringAfterLast("@")
        }
        text = text.substringBefore('/')
            .substringBefore('?')
            .substringBefore('#')
            .substringBefore(':')
            .trim()
            .trimEnd('.')
            .lowercase()

        if (text.isEmpty() || text == "localhost" || text == "local") return null
        if (!DOMAIN_REGEX.matches(text)) return null

        return ParsedEntry(domain = text, action = action)
    }

    fun parseBulk(rawText: String): BulkParseResult {
        val seen = LinkedHashMap<String, ParsedEntry>()
        val invalidLines = mutableListOf<String>()
        var duplicateCount = 0
        var commentCount = 0

        val rawLines = rawText.split('\n', '\r')
        for (rawLine in rawLines) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) continue
            if (trimmed.startsWith("#") || trimmed.startsWith("!") || trimmed.startsWith("//")) {
                commentCount++
                continue
            }

            // Support comma-separated domains on a single line if not a hosts entry
            val tokens = if (trimmed.contains(',') && !trimmed.contains(' ')) {
                trimmed.split(',')
            } else {
                listOf(trimmed)
            }

            for (token in tokens) {
                val cleanToken = token.trim()
                if (cleanToken.isEmpty()) continue
                val parsed = normalizeSingle(cleanToken)
                if (parsed == null) {
                    invalidLines.add(cleanToken)
                } else {
                    val existing = seen[parsed.domain]
                    if (existing != null) {
                        duplicateCount++
                        // Allow overrides block if duplicated in same paste
                        if (parsed.action == RuleAction.ALLOW) {
                            seen[parsed.domain] = parsed
                        }
                    } else {
                        seen[parsed.domain] = parsed
                    }
                }
            }
        }

        return BulkParseResult(
            entries = seen.values.toList(),
            invalidLines = invalidLines,
            duplicateCount = duplicateCount,
            commentCount = commentCount
        )
    }

    private fun isLoopbackOrZeroIp(token: String): Boolean {
        return token == "0.0.0.0" || token == "127.0.0.1" || token == "::" || token == "::1"
    }
}
