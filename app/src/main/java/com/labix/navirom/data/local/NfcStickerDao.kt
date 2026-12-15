package com.labix.navirom.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface NfcStickerDao {
    @Query("SELECT * FROM nfc_stickers ORDER BY label COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<NfcStickerEntity>>

    @Query("SELECT * FROM nfc_stickers ORDER BY label COLLATE NOCASE ASC")
    suspend fun getAll(): List<NfcStickerEntity>

    @Query("SELECT * FROM nfc_stickers WHERE uid = :uid LIMIT 1")
    suspend fun findByUid(uid: String): NfcStickerEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(sticker: NfcStickerEntity)

    @Query("UPDATE nfc_stickers SET label = :label, folderId = :folderId, folderPath = :folderPath WHERE uid = :uid")
    suspend fun update(uid: String, label: String, folderId: String, folderPath: String)

    @Query("UPDATE nfc_stickers SET lastTriggeredAt = :triggeredAt WHERE uid = :uid")
    suspend fun markTriggered(uid: String, triggeredAt: Long)

    @Query("DELETE FROM nfc_stickers WHERE uid = :uid")
    suspend fun delete(uid: String)
}
