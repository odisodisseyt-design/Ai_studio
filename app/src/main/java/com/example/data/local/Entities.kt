package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.MessageRole
import com.example.data.NgenEngine
import com.example.data.ProtocolAdapter
import com.example.data.ServerPresetType

@Entity(tableName = "server_profiles")
data class ServerProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val presetType: String = ServerPresetType.CUSTOM.name,
    val baseUrl: String,
    val protocol: String = ProtocolAdapter.BRIDGE_REST.name,
    val generatePath: String = ProtocolAdapter.BRIDGE_REST.defaultPath,
    val healthPath: String = ProtocolAdapter.BRIDGE_REST.defaultHealthPath,
    val mcpToolName: String = "generate_sprite",
    val engine: String = NgenEngine.AUTO.id,
    val apiKey: String = "",
    val timeoutSeconds: Int = 120,
    val createdAt: Long = System.currentTimeMillis(),
) {
    val presetEnum: ServerPresetType
        get() = runCatching { ServerPresetType.valueOf(presetType) }.getOrDefault(ServerPresetType.CUSTOM)

    val protocolEnum: ProtocolAdapter
        get() = runCatching { ProtocolAdapter.valueOf(protocol) }.getOrDefault(ProtocolAdapter.BRIDGE_REST)
}

@Entity(tableName = "chat_sessions")
data class ChatSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val serverId: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "chat_messages",
    foreignKeys = [
        ForeignKey(
            entity = ChatSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("sessionId")],
)
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val role: String = MessageRole.USER.name,
    val text: String,
    val effectivePrompt: String = "",
    val serverName: String = "",
    val presetType: String = ServerPresetType.LILIPIXEL.name,
    val width: Int = 32,
    val height: Int = 32,
    val steps: Int = 30,
    val guidanceScale: Float = 3.0f,
    val seed: Long? = null,
    val batchSize: Int = 1,
    val transparentBg: Boolean = true,
    val realismMode: Boolean = false,
    val engine: String = NgenEngine.AUTO.id,
    val referencePath: String? = null,
    val generationTimeMs: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
) {
    val roleEnum: MessageRole
        get() = runCatching { MessageRole.valueOf(role) }.getOrDefault(MessageRole.USER)

    val presetEnum: ServerPresetType
        get() = runCatching { ServerPresetType.valueOf(presetType) }.getOrDefault(ServerPresetType.CUSTOM)
}

@Entity(
    tableName = "sprites",
    foreignKeys = [
        ForeignKey(
            entity = ChatMessageEntity::class,
            parentColumns = ["id"],
            childColumns = ["messageId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("messageId")],
)
data class SpriteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val messageId: Long,
    val sessionId: Long,
    val filePath: String,
    val prompt: String,
    val modelName: String,
    val presetType: String,
    val width: Int,
    val height: Int,
    val seed: Long?,
    val steps: Int,
    val guidanceScale: Float,
    val hasAlpha: Boolean,
    val createdAt: Long = System.currentTimeMillis(),
)
