package com.example

import android.content.Intent
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.intake.IncomingIntentParser
import com.example.intake.SilentSpeakActivity
import com.example.speech.SpeechPlaybackService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SilentSpeakTest {

    @Test
    fun `SilentSpeakActivity finishes immediately on ACTION_SEND without opening MainActivity`() {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Test subject")
            putExtra(Intent.EXTRA_TEXT, "Hello from another app")
        }

        val controller = Robolectric.buildActivity(SilentSpeakActivity::class.java, shareIntent)
        val activity = controller.create().get()

        assertTrue("Expected SilentSpeakActivity to finish immediately", activity.isFinishing)

        val shadowApp = Shadows.shadowOf(ApplicationProvider.getApplicationContext<DropSpeakApplication>())
        val nextActivity = shadowApp.nextStartedActivity
        assertNull("Expected MainActivity NOT to be launched", nextActivity)

        val startedService = shadowApp.nextStartedService
        assertEquals(
            SpeechPlaybackService::class.java.name,
            startedService?.component?.className
        )
    }

    @Test
    fun `SilentSpeakActivity finishes immediately on deep link without opening MainActivity`() {
        val deepLinkIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("dropspeak://speak?source=Zalo&title=New&text=Hello+world")
        )

        val controller = Robolectric.buildActivity(SilentSpeakActivity::class.java, deepLinkIntent)
        val activity = controller.create().get()

        assertTrue("Expected SilentSpeakActivity to finish immediately", activity.isFinishing)

        val shadowApp = Shadows.shadowOf(ApplicationProvider.getApplicationContext<DropSpeakApplication>())
        assertNull("Expected MainActivity NOT to be launched", shadowApp.nextStartedActivity)
    }

    @Test
    fun `IncomingIntentParser parses ACTION_SPEAK intent`() {
        val context = ApplicationProvider.getApplicationContext<DropSpeakApplication>()
        val intent = Intent(IncomingIntentParser.ACTION_SPEAK).apply {
            putExtra(IncomingIntentParser.EXTRA_SOURCE, "Tasker")
            putExtra(IncomingIntentParser.EXTRA_TITLE, "Reminder")
            putExtra(IncomingIntentParser.EXTRA_TEXT, "Call mom at 6 PM")
        }

        val parsed = IncomingIntentParser.parse(context, intent, null)
        assertEquals("Tasker", parsed?.sourceApp)
        assertEquals("Reminder", parsed?.title)
        assertEquals("Call mom at 6 PM", parsed?.body)
    }
}
