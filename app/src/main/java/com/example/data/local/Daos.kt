package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ServerDao {
    @Query("SELECT * FROM server_profiles ORDER BY id ASC")
    fun observeServers(): Flow<List<ServerProfileEntity>>

    @Query("SELECT COUNT(*) FROM server_profiles")
    suspend fun count(): Int

    @Query("SELECT COUNT(*) FROM server_profiles WHERE presetType = :presetType")
    suspend fun countByPreset(presetType: String): Int

    @Query("SELECT * FROM server_profiles WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ServerProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(server: ServerProfileEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(servers: List<ServerProfileEntity>)

    @Update
    suspend fun update(server: ServerProfileEntity)

    @Delete
    suspend fun delete(server: ServerProfileEntity)

    @Query("DELETE FROM server_profiles WHERE presetType = 'LILIPIXEL'")
    suspend fun deleteLegacyLiliPixel()
}

@Dao
interface ChatDao {
    @Query("SELECT * FROM chat_sessions ORDER BY updatedAt DESC")
    fun observeSessions(): Flow<List<ChatSessionEntity>>

    @Query("SELECT * FROM chat_sessions WHERE id = :id LIMIT 1")
    suspend fun getSessionById(id: Long): ChatSessionEntity?

    @Query("SELECT COUNT(*) FROM chat_sessions")
    suspend fun sessionCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: ChatSessionEntity): Long

    @Query("UPDATE chat_sessions SET title = :title, updatedAt = :updatedAt WHERE id = :id")
    suspend fun renameSession(id: Long, title: String, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE chat_sessions SET updatedAt = :updatedAt WHERE id = :id")
    suspend fun touchSession(id: Long, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM chat_sessions WHERE id = :id")
    suspend fun deleteSessionById(id: Long)

    @Query("SELECT * FROM chat_messages WHERE sessionId = :sessionId ORDER BY createdAt ASC, id ASC")
    fun observeMessages(sessionId: Long): Flow<List<ChatMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ChatMessageEntity): Long

    @Query("DELETE FROM chat_messages WHERE id = :id")
    suspend fun deleteMessageById(id: Long)
}

@Dao
interface SpriteDao {
    @Query("SELECT * FROM sprites ORDER BY createdAt DESC, id DESC")
    fun observeAllSprites(): Flow<List<SpriteEntity>>

    @Query("SELECT * FROM sprites WHERE sessionId = :sessionId ORDER BY createdAt ASC, id ASC")
    fun observeSpritesBySession(sessionId: Long): Flow<List<SpriteEntity>>

    @Query("SELECT * FROM sprites WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): SpriteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(sprites: List<SpriteEntity>)

    @Query("DELETE FROM sprites WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT filePath FROM sprites WHERE sessionId = :sessionId")
    suspend fun getFilePathsForSession(sessionId: Long): List<String>
}
