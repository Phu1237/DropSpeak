package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.intake.IncomingIntentParser
import com.example.ui.LoaBaoApp
import com.example.ui.ReaderViewModel
import com.example.ui.theme.LoaBaoTheme

class MainActivity : ComponentActivity() {

    private val viewModel: ReaderViewModel by viewModels {
        val container = (application as LoaBaoApplication).container
        ReaderViewModel.Factory(
            appContext = applicationContext,
            messageRepository = container.messageRepository,
            settingsRepository = container.settingsRepository,
            speechEngine = container.speechEngine,
            incomingCoordinator = container.incomingCoordinator
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (savedInstanceState == null) {
            handleIncomingIntent(intent)
        }

        setContent {
            LoaBaoTheme {
                LoaBaoApp(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val parsed = IncomingIntentParser.parse(
            context = this,
            intent = intent,
            referrer = referrer
        ) ?: return
        viewModel.onIncomingMessage(parsed)
    }
}
