package app.rosaryguide.core.data.journey

/**
 * "Start a new rosary?" (user decisions, 30 Nov 2026, both apps): confirming on a Rosary that opens
 * on its first step keeps the saved one until the new one moves on; a launch that opens further on
 * ("Pray this decade") replaces it as soon as the user confirms, as iOS does.
 */
object ReplacePrompt {
    fun defersReplacement(startIndex: Int): Boolean = startIndex == 0
}
