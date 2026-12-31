package com.example.data.model

enum class MessageChannel(val storageKey: String) {
    SHARE("share"),
    PROCESS_TEXT("process_text"),
    DEEP_LINK("deep_link"),
    CLIPBOARD("clipboard"),
    MANUAL("manual");

    companion object {
        fun fromKey(key: String?): MessageChannel =
            entries.firstOrNull { it.storageKey == key } ?: SHARE
    }
}

enum class MessagePriority(val storageKey: String) {
    NORMAL("normal"),
    URGENT("urgent");

    companion object {
        fun fromKey(key: String?): MessagePriority =
            when (key?.trim()?.lowercase()) {
                "urgent", "high", "khan", "khancap", "1" -> URGENT
                else -> NORMAL
            }
    }
}
