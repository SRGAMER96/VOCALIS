package com.example.di

import android.content.Context
import com.example.ai.TtsGateway
import com.example.audio.AudioPlayerController
import com.example.data.local.VocalisDatabase
import com.example.data.prefs.SettingsRepository
import com.example.data.remote.AuthManager
import com.example.data.remote.CloudSyncRepository
import com.example.data.repository.VocalisRepository

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val database = VocalisDatabase.getInstance(appContext)
    val settingsRepository = SettingsRepository(appContext)
    val authManager = AuthManager(appContext)
    val cloudSyncRepository = CloudSyncRepository(appContext)
    private val ttsGateway = TtsGateway()
    val repository = VocalisRepository(
        context = appContext,
        projectDao = database.projectDao(),
        scriptLineDao = database.scriptLineDao(),
        takeDao = database.takeDao(),
        settingsRepository = settingsRepository,
        ttsGateway = ttsGateway,
        cloudSyncRepository = cloudSyncRepository,
        authManager = authManager
    )
    val playerController = AudioPlayerController()
}
