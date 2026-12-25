package io.github.herotux.shwen.ui

data class TagInputResult(val committedTags: List<String>, val remainingInput: String)

object DocumentTagTokenizer {
    fun consume(input: String, existingTags: List<String>): TagInputResult {
        if (input.none { it.isWhitespace() || it == ',' || it == '،' }) return TagInputResult(emptyList(), input)
        val parts = input.split(Regex("[\\s,،]+"))
        val endsWithDelimiter = input.lastOrNull()?.let { it.isWhitespace() || it == ',' || it == '،' } == true
        val complete = if (endsWithDelimiter) parts else parts.dropLast(1)
        val known = existingTags.map { it.trim().trimStart('#').lowercase() }.toSet()
        val committed = complete.map { it.trim().trimStart('#') }
            .filter { it.isNotBlank() && it.lowercase() !in known }
            .distinctBy { it.lowercase() }
        return TagInputResult(committed, if (endsWithDelimiter) "" else parts.lastOrNull().orEmpty())
    }

    fun normalize(raw: String): String = raw.trim().trimStart('#')
}
