package com.example

import android.app.Application
import com.example.data.local.AppDatabase
import com.example.data.repository.MessageRepository
import com.example.data.repository.SettingsRepository
import com.example.intake.IncomingMessageCoordinator
import com.example.speech.SpeechEngineManager

class AppContainer(application: Application) {
    private val database: AppDatabase = AppDatabase.getInstance(application)
    val messageRepository: MessageRepository = MessageRepository(database.receivedMessageDao())
    val settingsRepository: SettingsRepository = SettingsRepository(application)
    val speechEngine: SpeechEngineManager = SpeechEngineManager(application)
    val incomingCoordinator: IncomingMessageCoordinator = IncomingMessageCoordinator(
        appContext = application,
        messageRepository = messageRepository,
        settingsRepository = settingsRepository,
        speechEngine = speechEngine
    )
}

class DropSpeakApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    override fun onTerminate() {
        container.speechEngine.shutdown()
        super.onTerminate()
    }
}
