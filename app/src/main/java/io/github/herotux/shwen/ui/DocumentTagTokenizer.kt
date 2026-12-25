package io.github.herotux.shwen.ui

data class TagInputResult(
    val committedTags: List<String>,
    val remainingInput: String
)

/** Splits tag tokens only at explicit whitespace/comma delimiters. */
object DocumentTagTokenizer {
    fun consume(input: String, existingTags: List<String>): TagInputResult {
        val hasDelimiter = input.any { it.isWhitespace() || it == ',' || it == '،' }
        if (!hasDelimiter) return TagInputResult(emptyList(), input)

        val parts = input.split(Regex("[\\s,،]+"))
        val endsWithDelimiter = input.lastOrNull()?.let {
            it.isWhitespace() || it == ',' || it == '،'
        } == true
        val complete = if (endsWithDelimiter) parts else parts.dropLast(1)
        val known = existingTags.map { it.trim().trimStart('#').lowercase() }.toSet()
        val committed = complete.map { it.trim().trimStart('#') }
            .filter { it.isNotBlank() && it.lowercase() !in known }
            .distinctBy { it.lowercase() }
        return TagInputResult(
            committedTags = committed,
            remainingInput = if (endsWithDelimiter) "" else parts.lastOrNull().orEmpty()
        )
    }

    fun normalize(raw: String): String = raw.trim().trimStart('#')
}
