package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.NgenEngine
import com.example.data.ProtocolAdapter
import com.example.data.ServerPresetType

@Database(
    entities = [
        ServerProfileEntity::class,
        ChatSessionEntity::class,
        ChatMessageEntity::class,
        SpriteEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class SpriteChatDatabase : RoomDatabase() {
    abstract fun serverDao(): ServerDao
    abstract fun chatDao(): ChatDao
    abstract fun spriteDao(): SpriteDao

    companion object {
        @Volatile
        private var INSTANCE: SpriteChatDatabase? = null

        fun getInstance(context: Context): SpriteChatDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SpriteChatDatabase::class.java,
                    "spritechat.db",
                ).fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }

        fun sd15RedmondProfile(): ServerProfileEntity = ServerProfileEntity(
            name = "SD 1.5 + PixelArtRedmond",
            presetType = ServerPresetType.SD15_REDMOND.name,
            baseUrl = "http://192.168.1.100:7860",
            protocol = ProtocolAdapter.SD_WEBUI.name,
            generatePath = ProtocolAdapter.SD_WEBUI.defaultPath,
            healthPath = ProtocolAdapter.SD_WEBUI.defaultHealthPath,
            engine = NgenEngine.SD15.id,
            timeoutSeconds = 180,
        )

        fun ngenSpriteProfile(): ServerProfileEntity = ServerProfileEntity(
            name = "NgenSprite",
            presetType = ServerPresetType.NGENSPRITE.name,
            baseUrl = "http://192.168.1.100:8081",
            protocol = ProtocolAdapter.BRIDGE_REST.name,
            generatePath = ProtocolAdapter.BRIDGE_REST.defaultPath,
            healthPath = ProtocolAdapter.BRIDGE_REST.defaultHealthPath,
            mcpToolName = "generate_sprite",
            engine = NgenEngine.AUTO.id,
            timeoutSeconds = 180,
        )

        fun defaultServerProfiles(): List<ServerProfileEntity> = listOf(
            sd15RedmondProfile(),
            ngenSpriteProfile(),
        )
    }
}
