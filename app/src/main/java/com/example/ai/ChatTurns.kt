package com.example.ai

/**
 * Cleans stored chat history before it is sent to a provider.
 *
 * The assistant stores the user's message before calling the model, so the history read back
 * can already end with the message being sent, which the model then sees twice. Stored history
 * can also start with a greeting from the assistant or hold two user turns in a row after a
 * failed request. Anthropic-style APIs reject those shapes; others merely answer worse.
 *
 * The result starts with a user turn, alternates roles and ends with an assistant turn, so
 * appending the new user message keeps the conversation valid.
 */
object ChatTurns {
    const val USER = "user"
    const val ASSISTANT = "assistant"

    fun normalize(history: List<Pair<String, String>>, userMessage: String): List<Pair<String, String>> {
        val turns = history
            .map { (role, text) -> (if (role == USER) USER else ASSISTANT) to text.trim() }
            .filter { it.second.isNotEmpty() }
            .toMutableList()

        val current = userMessage.trim()
        while (turns.isNotEmpty() && turns.last().first == USER && turns.last().second == current) {
            turns.removeAt(turns.lastIndex)
        }

        val merged = ArrayList<Pair<String, String>>(turns.size)
        for (turn in turns) {
            val last = merged.lastOrNull()
            if (last != null && last.first == turn.first) {
                merged[merged.lastIndex] = last.first to (last.second + "\n\n" + turn.second)
            } else {
                merged += turn
            }
        }

        while (merged.isNotEmpty() && merged.first().first != USER) merged.removeAt(0)
        // A trailing user turn never got an answer; sending it would put two user turns in a row.
        if (merged.isNotEmpty() && merged.last().first == USER) merged.removeAt(merged.lastIndex)
        return merged
    }
}
