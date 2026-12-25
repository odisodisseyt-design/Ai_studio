package com.example

import android.app.Application
import com.example.data.SpriteChatRepository
import com.example.data.SpriteStorage
import com.example.data.local.SpriteChatDatabase
import com.example.data.local.UserPreferences
import com.example.data.network.LocalPixelClient
import com.example.data.update.GitHubUpdater

class AppContainer(application: Application) {
    private val database by lazy { SpriteChatDatabase.getInstance(application) }
    private val preferences by lazy { UserPreferences(application) }
    private val client by lazy { LocalPixelClient() }
    private val storage by lazy { SpriteStorage(application) }
    val updater by lazy { GitHubUpdater(application) }

    val repository by lazy {
        SpriteChatRepository(
            serverDao = database.serverDao(),
            chatDao = database.chatDao(),
            spriteDao = database.spriteDao(),
            preferences = preferences,
            client = client,
            storage = storage,
        )
    }
}

class SpriteChatApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
