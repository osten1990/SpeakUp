package com.example.speakup.service

import java.util.regex.Pattern

object TextNormalizer {

    private val URL_PATTERN = Pattern.compile("https?://\\S+|www\\.\\S+", Pattern.CASE_INSENSITIVE)
    private val EMOJI_PATTERN = Pattern.compile(
        "[\\uD83C-\\uDBFF\\uDC00-\\uDFFF]+|[\\u2600-\\u27BF]"
    )
    private val MULTIPLE_PUNCTUATION = Pattern.compile("([!?.]){2,}")

    private val ABBREVIATIONS = mapOf(
        "спс" to "спасибо",
        "пж" to "пожалуйста",
        "пжл" to "пожалуйста",
        "нз" to "не за что",
        "дд" to "добрый день",
        "дв" to "добрый вечер",
        "ду" to "доброе утро",
        "руб" to "рублей",
        "коп" to "копеек",
        "т.д." to "так далее",
        "т.п." to "тому подобное"
    )

    fun normalize(rawText: String, cleanUrlsAndEmojis: Boolean = true): String {
        if (rawText.isBlank()) return ""

        var text = rawText

        if (cleanUrlsAndEmojis) {
            // Replace URLs with human-readable "ссылка"
            text = URL_PATTERN.matcher(text).replaceAll(" ссылка ")

            // Remove emojis
            text = EMOJI_PATTERN.matcher(text).replaceAll("")
        }

        // Clean media tags from messaging apps
        text = text.replace("[Sticker]", "Стикер")
            .replace("[Photo]", "Фотография")
            .replace("[Voice Message]", "Голосовое сообщение")
            .replace("[Video]", "Видео")
            .replace("[Document]", "Документ")

        // Replace common chat abbreviations
        for ((abbr, full) in ABBREVIATIONS) {
            text = text.replace(Regex("(?i)\\b$abbr\\b"), full)
        }

        // Collapse multiple punctuation (e.g. "!!!" -> "!")
        text = MULTIPLE_PUNCTUATION.matcher(text).replaceAll("$1")

        // Clean up excessive whitespace and newlines
        return text.replace(Regex("\\s+"), " ").trim()
    }
}
