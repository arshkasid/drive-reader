package app.drivereader.reader

/**
 * Pure text helpers for turning notification text into something pleasant to hear.
 * No Android framework dependencies, so everything here is unit tested on the JVM.
 */
object SpeechText {

    /** Default words spoken in place of a URL. */
    const val DEFAULT_LINK_WORD = "a link"

    /** Default words appended after a shortened message (joined with " ... "). */
    const val DEFAULT_MORE_WORDS = "and more"

    /** Matches http(s) and www URLs, leaving trailing sentence punctuation outside the match. */
    private val URL = Regex(
        """(?i)\b(?:https?://|www\.)[^\s<>"']*[^\s<>"'.,!?;:)\]}]""",
    )

    private val WHITESPACE = Regex("""\s+""")

    // Code detection

    /** Any one of these alone is enough to call the text code. */
    private val STRONG_CODE = listOf(
        // Markdown code fence.
        Regex("```"),
        // C / C++ include.
        Regex("""(?m)^\s*#include\s*[<"]"""),
        // Function definitions: Python, Kotlin, Go, Rust, Swift.
        Regex("""(?m)^\s*(?:def|fun|func|fn)\s+\w+\s*\([^)\n]*\)\s*(?:->\s*[\w\[\], ]+)?\s*[:{=]"""),
        // JavaScript function.
        Regex("""\bfunction\s*\w*\s*\([^)\n]*\)\s*\{"""),
        // Java / C# style member with a visibility modifier.
        Regex("""\b(?:public|private|protected)\s+(?:static\s+)?(?:final\s+)?[\w<>\[\]]+\s+\w+\("""),
        // Print and log calls.
        Regex("""\b(?:console\.(?:log|error|warn)|System\.out\.print\w*|printf|println)\("""),
        // SQL statement (upper case keywords only, to avoid prose).
        Regex("""(?m)^\s*(?:SELECT\s.+\sFROM\s|INSERT\s+INTO\s|UPDATE\s+\w+\s+SET\s|DELETE\s+FROM\s|CREATE\s+TABLE\s)"""),
        // PHP and script tags.
        Regex("""<\?php\b|<script\b"""),
    )

    /** Each of these is a hint. Two different hints make the text code. */
    private val CODE_HINTS = listOf(
        // A line ending in ; { or }.
        Regex("""(?m)[;{}][ \t]*$"""),
        // A call followed by a semicolon: foo(x);
        Regex("""\w\([^()\n]*\)\s*;"""),
        // Method call: foo.bar(x)
        Regex("""\b[A-Za-z_]\w*\.[A-Za-z_]\w*\([^()\n]*\)"""),
        // Programming operators (not "--" or "->", which appear in prose).
        Regex("""===|!==|==|!=|=>|&&|\|\||\+\+|::|\+=|-=|\*=|/=|<=|>="""),
        // Typed or keyword declaration with assignment.
        Regex("""\b(?:const|let|var|val|int|long|float|double|bool|boolean|char|auto|String)\s+[A-Za-z_]\w*\s*=[^=]"""),
        // Control flow with braces, or return statement with a semicolon.
        Regex("""\b(?:if|for|while|switch|catch)\s*\([^\n]*\)\s*\{|\belse\s*\{|\breturn\b[^.!?\n]*;"""),
        // Indexing directly after an identifier: items[0]
        Regex("""\w\[[\w"'.]*]"""),
        // camelCase or snake_case call with no space before the parenthesis.
        Regex("""\b[a-z]+[A-Z]\w*\(|\b[a-z]+_[a-z_]+\("""),
        // Closing HTML / XML tag.
        Regex("""</[A-Za-z][\w-]*>"""),
        // Line comment or block comment at the start of a line.
        Regex("""(?m)^\s*(?://|/\*|\*/)"""),
        // Lower case keywords that start a statement.
        Regex("""(?m)^\s*(?:import|package|using|namespace|interface|struct|enum)\s+[\w.]+[;{]?\s*$"""),
        Regex("""(?m)^\s*from\s+[\w.]+\s+import\s+\w+"""),
    )

    private const val SYMBOLS = "{}[];=<>|&\\~^"

    /**
     * Heuristic: does [text] look like a snippet of source code rather than human prose?
     * Normal sentences with parentheses, emoticons and links are not code.
     */
    fun looksLikeCode(text: String): Boolean {
        if (text.isBlank()) return false
        // URLs contain lots of symbols but are not code.
        val t = URL.replace(text, " ")
        if (STRONG_CODE.any { it.containsMatchIn(t) }) return true

        var hints = CODE_HINTS.count { it.containsMatchIn(t) }
        if (hasHighSymbolDensity(t)) hints++
        if (hasIndentedBlock(t)) hints++
        return hints >= 2
    }

    private fun hasHighSymbolDensity(t: String): Boolean {
        val nonSpace = t.count { !it.isWhitespace() }
        if (nonSpace < 20) return false
        val symbols = t.count { it in SYMBOLS }
        return symbols.toDouble() / nonSpace >= 0.08
    }

    private fun hasIndentedBlock(t: String): Boolean {
        val lines = t.lines().filter { it.isNotBlank() }
        if (lines.size < 3) return false
        val indented = lines.count { it.startsWith("  ") || it.startsWith("\t") }
        return indented >= 2
    }

    // Cleaning and shortening

    /** Replaces URLs with [linkWord] and collapses all whitespace (including new lines). */
    fun clean(text: String, linkWord: String = DEFAULT_LINK_WORD): String =
        URL.replace(text) { linkWord }
            .replace(WHITESPACE, " ")
            .trim()

    /**
     * Returns [text] unchanged if it fits in [maxChars]. Otherwise cuts it at the last sentence
     * end inside the limit when that keeps more than a third of the limit, else at the last word
     * boundary, and appends " ... [moreWords]".
     */
    fun shorten(text: String, maxChars: Int, moreWords: String = DEFAULT_MORE_WORDS): String {
        val limit = maxChars.coerceAtLeast(1)
        if (text.length <= limit) return text
        val suffix = " ... $moreWords"

        val sentenceEnd = lastSentenceEnd(text, limit)
        if (sentenceEnd >= 0 && sentenceEnd + 1 > limit / 3) {
            return text.substring(0, sentenceEnd + 1).trimEnd() + suffix
        }

        val window = text.substring(0, limit)
        // Cut at the last whitespace in the window, or right at the limit if the next char is a space.
        val cut = if (text[limit].isWhitespace()) limit else window.indexOfLast { it.isWhitespace() }
        val head = if (cut > 0) window.substring(0, cut) else window
        val trimmed = head.trimEnd().trimEnd(',', ';', ':', '-', '(', '[', '/').trimEnd()
        return (trimmed.ifEmpty { window.trimEnd() }) + suffix
    }

    /** Index of the last '.', '!', '?' or ellipsis within the first [limit] chars that ends a sentence. */
    private fun lastSentenceEnd(text: String, limit: Int): Int {
        var i = minOf(limit, text.length) - 1
        while (i >= 0) {
            val c = text[i]
            if (c == '.' || c == '!' || c == '?' || c == '…') {
                val next = text.getOrNull(i + 1)
                if (next == null || next.isWhitespace()) return i
            }
            i--
        }
        return -1
    }

    // Verification codes

    private val CODE_WORDING = Regex(
        """(?i)\b(?:codes?|otp|passcode|pin|verification|verify|one[- ]?time|2fa|mfa|""" +
            """two[- ]factor|authentication|código|codigo)\b""",
    )

    /** A 4 to 8 digit number, or a 3+3 digit code like "123-456" / "123 456". */
    private val CODE_NUMBER = Regex("""(?<![\d.,])\d{4,8}(?![\d]|[.,]\d)|(?<!\d)\d{3}[- ]\d{3}(?!\d)""")

    /** True when [text] mentions a code / OTP / verification AND contains a 4 to 8 digit number. */
    fun isVerificationCode(text: String): Boolean =
        CODE_WORDING.containsMatchIn(text) && CODE_NUMBER.containsMatchIn(text)
}
