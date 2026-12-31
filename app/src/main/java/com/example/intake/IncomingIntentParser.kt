package com.example.intake

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.example.R
import com.example.data.local.ReceivedMessageEntity
import com.example.data.model.MessageChannel
import com.example.data.model.MessagePriority

object IncomingIntentParser {

    const val ACTION_SPEAK = "com.phu1237.dropspeak.ACTION_SPEAK"
    const val EXTRA_SOURCE = "extra_source"
    const val EXTRA_TITLE = "extra_title"
    const val EXTRA_TEXT = "extra_text"
    const val EXTRA_PRIORITY = "extra_priority"

    private const val MAX_BODY_CHARS = 4000
    private const val MAX_TITLE_CHARS = 180
    private const val MAX_SOURCE_CHARS = 60

    fun parse(
        context: Context,
        intent: Intent?,
        referrer: Uri?
    ): ReceivedMessageEntity? {
        if (intent == null) return null

        return when (intent.action) {
            Intent.ACTION_SEND -> parseActionSend(context, intent, referrer)
            Intent.ACTION_SEND_MULTIPLE -> parseActionSendMultiple(context, intent, referrer)
            Intent.ACTION_PROCESS_TEXT -> parseProcessText(context, intent, referrer)
            Intent.ACTION_VIEW -> parseDeepLink(context, intent.data)
            ACTION_SPEAK -> parseAutomationIntent(context, intent, referrer)
            else -> null
        }
    }

    private fun parseActionSend(
        context: Context,
        intent: Intent,
        referrer: Uri?
    ): ReceivedMessageEntity? {
        val rawBody = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val rawSubject = intent.getCharSequenceExtra(Intent.EXTRA_SUBJECT)?.toString()?.trim().orEmpty()
        val rawTitle = intent.getCharSequenceExtra(Intent.EXTRA_TITLE)?.toString()?.trim().orEmpty()

        val title = (rawSubject.ifEmpty { rawTitle }).take(MAX_TITLE_CHARS)
        val body = rawBody.take(MAX_BODY_CHARS)
        if (body.isEmpty() && title.isEmpty()) return null

        val source = resolveReferrerAppName(context, referrer)
            ?: context.getString(R.string.source_other_app)
        return ReceivedMessageEntity(
            sourceApp = source.take(MAX_SOURCE_CHARS),
            title = title,
            body = body.ifEmpty { title },
            channelKey = MessageChannel.SHARE.storageKey,
            priorityKey = MessagePriority.NORMAL.storageKey
        )
    }

    private fun parseActionSendMultiple(
        context: Context,
        intent: Intent,
        referrer: Uri?
    ): ReceivedMessageEntity? {
        val texts = intent.getCharSequenceArrayListExtra(Intent.EXTRA_TEXT)
            ?.mapNotNull { it?.toString()?.trim()?.takeIf { s -> s.isNotEmpty() } }
            .orEmpty()
        val joined = texts.joinToString("\n").take(MAX_BODY_CHARS)
        if (joined.isEmpty()) return null

        val title = intent.getCharSequenceExtra(Intent.EXTRA_SUBJECT)
            ?.toString()
            ?.trim()
            .orEmpty()
            .take(MAX_TITLE_CHARS)
        val source = resolveReferrerAppName(context, referrer)
            ?: context.getString(R.string.source_other_app)

        return ReceivedMessageEntity(
            sourceApp = source.take(MAX_SOURCE_CHARS),
            title = title,
            body = joined,
            channelKey = MessageChannel.SHARE.storageKey,
            priorityKey = MessagePriority.NORMAL.storageKey
        )
    }

    private fun parseProcessText(
        context: Context,
        intent: Intent,
        referrer: Uri?
    ): ReceivedMessageEntity? {
        val selected = intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)
            ?.toString()
            ?.trim()
            .orEmpty()
            .take(MAX_BODY_CHARS)
        if (selected.isEmpty()) return null

        val source = resolveReferrerAppName(context, referrer)
            ?: context.getString(R.string.source_selected_text)
        return ReceivedMessageEntity(
            sourceApp = source.take(MAX_SOURCE_CHARS),
            title = context.getString(R.string.title_selected_text),
            body = selected,
            channelKey = MessageChannel.PROCESS_TEXT.storageKey,
            priorityKey = MessagePriority.NORMAL.storageKey
        )
    }

    private fun parseDeepLink(context: Context, uri: Uri?): ReceivedMessageEntity? {
        if (uri == null || uri.scheme != "dropspeak" || uri.host != "speak") return null

        val body = (
            uri.getQueryParameter("text")
                ?: uri.getQueryParameter("body")
                ?: uri.getQueryParameter("message")
                ?: ""
            ).trim().take(MAX_BODY_CHARS)
        val title = (uri.getQueryParameter("title") ?: "").trim().take(MAX_TITLE_CHARS)
        if (body.isEmpty() && title.isEmpty()) return null

        val defaultSource = context.getString(R.string.source_deep_link)
        val source = (
            uri.getQueryParameter("source")
                ?: uri.getQueryParameter("app")
                ?: defaultSource
            ).trim().ifEmpty { defaultSource }.take(MAX_SOURCE_CHARS)

        val priority = MessagePriority.fromKey(uri.getQueryParameter("priority"))

        return ReceivedMessageEntity(
            sourceApp = source,
            title = title,
            body = body.ifEmpty { title },
            channelKey = MessageChannel.DEEP_LINK.storageKey,
            priorityKey = priority.storageKey
        )
    }

    private fun parseAutomationIntent(
        context: Context,
        intent: Intent,
        referrer: Uri?
    ): ReceivedMessageEntity? {
        val body = (
            intent.getStringExtra(EXTRA_TEXT)
                ?: intent.getStringExtra(Intent.EXTRA_TEXT)
                ?: ""
            ).trim().take(MAX_BODY_CHARS)
        val title = (
            intent.getStringExtra(EXTRA_TITLE)
                ?: intent.getStringExtra(Intent.EXTRA_SUBJECT)
                ?: ""
            ).trim().take(MAX_TITLE_CHARS)
        if (body.isEmpty() && title.isEmpty()) return null

        val explicitSource = intent.getStringExtra(EXTRA_SOURCE)?.trim().orEmpty()
        val source = explicitSource.ifEmpty {
            resolveReferrerAppName(context, referrer)
                ?: context.getString(R.string.source_automation)
        }.take(MAX_SOURCE_CHARS)
        val priority = MessagePriority.fromKey(intent.getStringExtra(EXTRA_PRIORITY))

        return ReceivedMessageEntity(
            sourceApp = source,
            title = title,
            body = body.ifEmpty { title },
            channelKey = MessageChannel.DEEP_LINK.storageKey,
            priorityKey = priority.storageKey
        )
    }

    private fun resolveReferrerAppName(context: Context, referrer: Uri?): String? {
        if (referrer == null || referrer.scheme != "android-app") return null
        val pkg = referrer.host?.trim().orEmpty()
        if (pkg.isEmpty() || pkg == context.packageName) return null

        knownFriendlyNames[pkg]?.let { return it }

        return try {
            val pm = context.packageManager
            val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(
                    pkg,
                    android.content.pm.PackageManager.ApplicationInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(pkg, 0)
            }
            pm.getApplicationLabel(appInfo).toString().takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            pkg.substringAfterLast('.').replaceFirstChar { it.uppercaseChar() }
        }
    }

    private val knownFriendlyNames = mapOf(
        "com.zing.zalo" to "Zalo",
        "com.facebook.orca" to "Messenger",
        "com.facebook.katana" to "Facebook",
        "org.telegram.messenger" to "Telegram",
        "com.whatsapp" to "WhatsApp",
        "com.google.android.gm" to "Gmail",
        "com.android.chrome" to "Chrome",
        "com.google.android.apps.messaging" to "Messages",
        "com.samsung.android.messaging" to "Messages",
        "com.shopee.vn" to "Shopee",
        "com.grabtaxi.passenger" to "Grab",
        "com.mservice.momotransfer" to "MoMo"
    )
}
