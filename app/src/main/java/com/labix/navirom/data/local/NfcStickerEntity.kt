package com.labix.navirom.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "nfc_stickers",
    indices = [Index(value = ["folderId"])]
)
data class NfcStickerEntity(
    @PrimaryKey val uid: String,
    val label: String,
    val folderId: String,
    val folderPath: String,
    val createdAt: Long = System.currentTimeMillis(),
    val lastTriggeredAt: Long? = null
)
