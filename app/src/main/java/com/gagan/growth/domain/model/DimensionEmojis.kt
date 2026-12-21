package com.gagan.growth.domain.model

/**
 * Curated emoji presets reserved strictly for Dimensions.
 * Kept intentionally separate so the rest of the UI avoids unnecessary emojis.
 */
object DimensionEmojis {
    val Presets: List<String> = listOf(
        "🌱", "🌿", "🪴", "🌳",
        "🏃", "💪", "🧘", "🧠",
        "📚", "💻", "🎨", "🎸",
        "🍳", "📷", "💰", "🗣️",
        "🌍", "🏔️", "🏛️", "🧭",
        "🌙", "🌌", "🌈", "🕰️",
        "🗓️", "👑", "🚀", "🎯"
    )

    val DefaultEmoji: String = "🌱"

    private val legacyIconKeyToEmoji = mapOf(
        "school" to "📚",
        "book" to "📚",
        "education" to "📚",
        "fitness" to "🏃",
        "health" to "💪",
        "mind" to "🧘",
        "code" to "💻",
        "work" to "💻",
        "art" to "🎨",
        "music" to "🎸",
        "growth" to "🌱",
        "finance" to "💰",
        "money" to "💰",
        "travel" to "🌍",
        "target" to "🎯",
        "star" to "🎯"
    )

    /**
     * Returns the display emoji for a dimension's [iconKey].
     * Preserves any custom emoji stored directly (including imported backups).
     */
    fun resolve(iconKey: String): String {
        val trimmed = iconKey.trim()
        if (trimmed.isEmpty()) return DefaultEmoji
        val mapped = legacyIconKeyToEmoji[trimmed.lowercase()]
        if (mapped != null) return mapped
        return if (containsEmoji(trimmed)) trimmed else DefaultEmoji
    }

    fun containsEmoji(text: String): Boolean {
        return text.codePoints().anyMatch { cp ->
            cp >= 0x2600 || cp in 0x2300..0x23FF || cp == 0x2B50 || cp == 0x2B55
        }
    }
}
