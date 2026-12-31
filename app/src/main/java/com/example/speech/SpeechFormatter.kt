package com.example.speech

import com.example.data.local.ReceivedMessageEntity
import com.example.data.model.MessagePriority
import com.example.data.repository.ReaderSettings

object SpeechFormatter {

    private val urlRegex = Regex(
        pattern = """https?://\S+|www\.\S+""",
        option = RegexOption.IGNORE_CASE
    )
    private val whitespaceRegex = Regex("""\s+""")
    private val repeatedPunctuationRegex = Regex("""([!?.,])\1{2,}""")

    fun formatForNotificationSpeech(
        message: ReceivedMessageEntity,
        settings: ReaderSettings
    ): String {
        val isVietnamese = settings.selectedLocaleTag.startsWith("vi", ignoreCase = true)
        val linkReplacement = if (isVietnamese) "một liên kết" else "a link"

        val cleanedBody = cleanText(message.body, settings.shortenLinks, linkReplacement)
        val cleanedTitle = cleanText(message.title, settings.shortenLinks, linkReplacement)
        val cleanedSource = message.sourceApp.trim()

        val parts = mutableListOf<String>()

        if (settings.announceSourcePrefix) {
            val lead = when (message.priority) {
                MessagePriority.URGENT -> {
                    if (isVietnamese) {
                        if (cleanedSource.isNotEmpty()) "Thông báo khẩn cấp từ $cleanedSource."
                        else "Thông báo khẩn cấp."
                    } else {
                        if (cleanedSource.isNotEmpty()) "Urgent alert from $cleanedSource."
                        else "Urgent alert."
                    }
                }
                MessagePriority.NORMAL -> {
                    if (isVietnamese) {
                        if (cleanedSource.isNotEmpty()) "Thông báo từ $cleanedSource."
                        else "Thông báo mới."
                    } else {
                        if (cleanedSource.isNotEmpty()) "Alert from $cleanedSource."
                        else "New alert."
                    }
                }
            }
            parts += lead
        } else if (message.priority == MessagePriority.URGENT) {
            parts += if (isVietnamese) "Khẩn cấp." else "Urgent."
        }

        if (cleanedTitle.isNotEmpty() && !cleanedBody.startsWith(cleanedTitle, ignoreCase = true)) {
            parts += ensureSentenceEnding(cleanedTitle)
        }

        if (cleanedBody.isNotEmpty()) {
            parts += cleanedBody
        }

        val combined = parts.joinToString(" ").trim()
        return if (settings.maxSpokenChars > 0 && combined.length > settings.maxSpokenChars) {
            val cut = combined.take(settings.maxSpokenChars)
            val lastSpace = cut.lastIndexOf(' ')
            val trimmed = if (lastSpace > settings.maxSpokenChars / 2) cut.take(lastSpace) else cut
            "$trimmed…"
        } else {
            combined
        }
    }

    private fun cleanText(raw: String, shortenLinks: Boolean, linkReplacement: String): String {
        var text = raw.trim()
        if (text.isEmpty()) return ""
        if (shortenLinks) {
            text = urlRegex.replace(text, linkReplacement)
        }
        text = repeatedPunctuationRegex.replace(text, "$1")
        text = whitespaceRegex.replace(text, " ")
        return text.trim()
    }

    private fun ensureSentenceEnding(text: String): String {
        val lastChar = text.lastOrNull() ?: return text
        return if (lastChar in listOf('.', '!', '?', ':', '…')) text else "$text."
    }
}
