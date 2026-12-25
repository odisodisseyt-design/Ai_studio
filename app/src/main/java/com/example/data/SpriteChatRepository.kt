package com.example.data

import android.content.Intent
import android.net.Uri
import com.example.data.local.ChatDao
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ChatSessionEntity
import com.example.data.local.ServerDao
import com.example.data.local.ServerProfileEntity
import com.example.data.local.SpriteChatDatabase
import com.example.data.local.SpriteDao
import com.example.data.local.SpriteEntity
import com.example.data.local.UserPreferences
import com.example.data.network.LocalPixelClient
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class SpriteChatRepository(
    private val serverDao: ServerDao,
    private val chatDao: ChatDao,
    private val spriteDao: SpriteDao,
    private val preferences: UserPreferences,
    private val client: LocalPixelClient,
    private val storage: SpriteStorage,
) {
    val servers: Flow<List<ServerProfileEntity>> = serverDao.observeServers()
    val sessions: Flow<List<ChatSessionEntity>> = chatDao.observeSessions()
    val allSprites: Flow<List<SpriteEntity>> = spriteDao.observeAllSprites()

    val darkTheme: Flow<Boolean> = preferences.darkTheme
    val activeServerId: Flow<Long?> = preferences.activeServerId
    val activeSessionId: Flow<Long?> = preferences.activeSessionId
    val autoUpdateEnabled: Flow<Boolean> = preferences.autoUpdateEnabled
    val lastUpdateCheckAt: Flow<Long> = preferences.lastUpdateCheckAt

    fun observeMessages(sessionId: Long): Flow<List<ChatMessageEntity>> =
        chatDao.observeMessages(sessionId)

    fun observeSpritesBySession(sessionId: Long): Flow<List<SpriteEntity>> =
        spriteDao.observeSpritesBySession(sessionId)

    suspend fun ensureInitialized() {
        serverDao.deleteLegacyLiliPixel()
        val wasEmpty = serverDao.count() == 0
        if (wasEmpty) {
            serverDao.insertAll(SpriteChatDatabase.defaultServerProfiles())
            preferences.setSd15RedmondSeeded(true)
            preferences.setNgenSpriteSeeded(true)
        } else {
            if (!preferences.sd15RedmondSeeded.first() &&
                serverDao.countByPreset(ServerPresetType.SD15_REDMOND.name) == 0
            ) {
                serverDao.insert(SpriteChatDatabase.sd15RedmondProfile())
                preferences.setSd15RedmondSeeded(true)
            }
            if (!preferences.ngenSpriteSeeded.first() &&
                serverDao.countByPreset(ServerPresetType.NGENSPRITE.name) == 0
            ) {
                serverDao.insert(SpriteChatDatabase.ngenSpriteProfile())
                preferences.setNgenSpriteSeeded(true)
            }
        }
        if (chatDao.sessionCount() == 0) {
            val sessionId = chatDao.insertSession(
                ChatSessionEntity(title = "Новый чат")
            )
            preferences.setActiveSessionId(sessionId)
        }
    }

    suspend fun setDarkTheme(enabled: Boolean) = preferences.setDarkTheme(enabled)

    suspend fun setActiveServerId(id: Long) = preferences.setActiveServerId(id)

    suspend fun setActiveSessionId(id: Long) = preferences.setActiveSessionId(id)

    suspend fun setAutoUpdateEnabled(enabled: Boolean) = preferences.setAutoUpdateEnabled(enabled)

    suspend fun setLastUpdateCheckAt(timestampMs: Long) = preferences.setLastUpdateCheckAt(timestampMs)

    suspend fun createSession(title: String = "Новый чат", serverId: Long? = null): Long {
        val id = chatDao.insertSession(
            ChatSessionEntity(title = title, serverId = serverId)
        )
        preferences.setActiveSessionId(id)
        return id
    }

    suspend fun renameSession(id: Long, title: String) {
        val clean = title.trim().ifEmpty { "Чат" }
        chatDao.renameSession(id, clean)
    }

    suspend fun deleteSession(id: Long) {
        val paths = spriteDao.getFilePathsForSession(id)
        paths.forEach { storage.deleteFileQuietly(it) }
        chatDao.deleteSessionById(id)
    }

    suspend fun saveServer(server: ServerProfileEntity): Long {
        return if (server.id == 0L) {
            serverDao.insert(server)
        } else {
            serverDao.update(server)
            server.id
        }
    }

    suspend fun deleteServer(server: ServerProfileEntity) = serverDao.delete(server)

    suspend fun pingServer(server: ServerProfileEntity): ServerConnectionStatus =
        client.ping(server)

    fun cancelGeneration() = client.cancelCurrent()

    suspend fun saveReferenceImage(uri: Uri): Pair<String, ByteArray>? =
        storage.saveReferenceUri(uri)

    suspend fun deleteMessage(messageId: Long) = chatDao.deleteMessageById(messageId)

    suspend fun saveInpaintMaskBytes(maskBytes: ByteArray): String =
        storage.saveInpaintMaskBytes(maskBytes)

    suspend fun readFileBytes(filePath: String): ByteArray? =
        storage.readFileBytes(filePath)

    suspend fun saveEditedSprite(source: SpriteEntity, bitmap: android.graphics.Bitmap): SpriteEntity {
        val saved = storage.saveBitmapAsSprite(bitmap)
        val newSprite = SpriteEntity(
            messageId = source.messageId,
            sessionId = source.sessionId,
            filePath = saved.filePath,
            prompt = source.prompt,
            modelName = "${source.modelName} (правка)",
            presetType = source.presetType,
            width = saved.width,
            height = saved.height,
            seed = source.seed,
            steps = source.steps,
            guidanceScale = source.guidanceScale,
            hasAlpha = saved.hasAlpha,
        )
        spriteDao.insertAll(listOf(newSprite))
        return newSprite
    }

    suspend fun removeBackground(source: SpriteEntity): SpriteEntity? {
        val saved = storage.removeCornerBackground(source.filePath) ?: return null
        val newSprite = source.copy(
            id = 0,
            filePath = saved.filePath,
            width = saved.width,
            height = saved.height,
            hasAlpha = saved.hasAlpha,
            modelName = "${source.modelName} (без фона)",
            createdAt = System.currentTimeMillis(),
        )
        spriteDao.insertAll(listOf(newSprite))
        return newSprite
    }

    suspend fun addOutline(source: SpriteEntity): SpriteEntity? {
        val saved = storage.addPixelOutline(source.filePath) ?: return null
        val newSprite = source.copy(
            id = 0,
            filePath = saved.filePath,
            width = saved.width,
            height = saved.height,
            hasAlpha = saved.hasAlpha,
            modelName = "${source.modelName} (обводка)",
            createdAt = System.currentTimeMillis(),
        )
        spriteDao.insertAll(listOf(newSprite))
        return newSprite
    }

    suspend fun flipSpriteHorizontal(source: SpriteEntity): SpriteEntity? {
        val saved = storage.flipHorizontal(source.filePath) ?: return null
        val newSprite = source.copy(
            id = 0,
            filePath = saved.filePath,
            width = saved.width,
            height = saved.height,
            hasAlpha = saved.hasAlpha,
            modelName = "${source.modelName} (отражён)",
            createdAt = System.currentTimeMillis(),
        )
        spriteDao.insertAll(listOf(newSprite))
        return newSprite
    }

    suspend fun exportSpriteSheet(sprites: List<SpriteEntity>, upscaleFactor: Int): Result<String> {
        val label = sprites.firstOrNull()?.prompt ?: "sheet"
        return storage.exportSpriteSheetToGallery(sprites.map { it.filePath }, upscaleFactor, label)
    }

    suspend fun sendPromptAndGenerate(
        sessionId: Long,
        server: ServerProfileEntity,
        rawPrompt: String,
        params: GenerationParams,
        referencePath: String?,
        referenceBytes: ByteArray?,
        maskBytes: ByteArray? = null,
    ): Result<Int> {
        val cleanPrompt = rawPrompt.trim()
        val effectivePrompt = params.buildEffectivePrompt(cleanPrompt, server.presetEnum)
        val batchCount = params.effectiveBatchSize()

        // Auto-title fresh chat on first user message
        val session = chatDao.getSessionById(sessionId)
        if (session != null && session.title == "Новый чат") {
            val shortTitle = cleanPrompt.take(36).let { if (cleanPrompt.length > 36) "$it…" else it }
            chatDao.renameSession(sessionId, shortTitle)
        } else {
            chatDao.touchSession(sessionId)
        }

        chatDao.insertMessage(
            ChatMessageEntity(
                sessionId = sessionId,
                role = MessageRole.USER.name,
                text = cleanPrompt,
                effectivePrompt = effectivePrompt,
                serverName = server.name,
                presetType = server.presetType,
                width = params.size,
                height = params.size,
                steps = params.steps,
                guidanceScale = params.guidanceScale,
                seed = params.seed,
                batchSize = batchCount,
                transparentBg = params.transparentBg,
                realismMode = false,
                engine = params.engine,
                referencePath = referencePath,
            )
        )

        val result = client.generate(server, cleanPrompt, params, referenceBytes, maskBytes)
        return result.fold(
            onSuccess = { response ->
                val messageId = chatDao.insertMessage(
                    ChatMessageEntity(
                        sessionId = sessionId,
                        role = MessageRole.MODEL.name,
                        text = if (response.images.size == 1) {
                            "Готово! Спрайт сгенерирован через ${server.name}."
                        } else {
                            "Готово! Сгенерировано вариантов: ${response.images.size} (${server.name})."
                        },
                        effectivePrompt = response.effectivePrompt,
                        serverName = server.name,
                        presetType = server.presetType,
                        width = params.size,
                        height = params.size,
                        steps = params.steps,
                        guidanceScale = params.guidanceScale,
                        seed = response.images.firstOrNull()?.seed ?: params.seed,
                        batchSize = response.images.size,
                        transparentBg = params.transparentBg,
                        realismMode = false,
                        engine = params.engine,
                        generationTimeMs = response.durationMs,
                    )
                )

                val savedEntities = response.images.map { img ->
                    val saved = storage.saveGeneratedBytes(img.bytes, params.size)
                    SpriteEntity(
                        messageId = messageId,
                        sessionId = sessionId,
                        filePath = saved.filePath,
                        prompt = cleanPrompt,
                        modelName = server.name,
                        presetType = server.presetType,
                        width = saved.width,
                        height = saved.height,
                        seed = img.seed,
                        steps = params.steps,
                        guidanceScale = params.guidanceScale,
                        hasAlpha = saved.hasAlpha,
                    )
                }
                spriteDao.insertAll(savedEntities)
                chatDao.touchSession(sessionId)
                Result.success(savedEntities.size)
            },
            onFailure = { error ->
                chatDao.insertMessage(
                    ChatMessageEntity(
                        sessionId = sessionId,
                        role = MessageRole.ERROR.name,
                        text = error.message ?: "Ошибка подключения к локальному серверу",
                        effectivePrompt = effectivePrompt,
                        serverName = server.name,
                        presetType = server.presetType,
                        width = params.size,
                        height = params.size,
                        steps = params.steps,
                        guidanceScale = params.guidanceScale,
                        seed = params.seed,
                        batchSize = batchCount,
                        transparentBg = params.transparentBg,
                        realismMode = false,
                        engine = params.engine,
                    )
                )
                chatDao.touchSession(sessionId)
                Result.failure(error)
            },
        )
    }

    suspend fun deleteSprite(sprite: SpriteEntity) {
        storage.deleteFileQuietly(sprite.filePath)
        spriteDao.deleteById(sprite.id)
    }

    suspend fun exportSpriteToGallery(sprite: SpriteEntity, upscaleFactor: Int): Result<String> =
        storage.exportToGallery(sprite.filePath, upscaleFactor, sprite.prompt)

    suspend fun createShareIntent(sprite: SpriteEntity, upscaleFactor: Int): Result<Intent> =
        storage.createShareIntent(sprite.filePath, upscaleFactor, sprite.prompt)

    suspend fun extractPalette(filePath: String): List<Int> =
        storage.extractPalette(filePath)
}
