package com.labix.navirom.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** One bedtime event per sticker tap. Label and path are snapshots so deleting a sticker keeps history. */
@Entity(
    tableName = "sleep_trigger_events",
    indices = [Index(value = ["tappedAt"])]
)
data class SleepTriggerEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val tappedAt: Long,
    val stickerUid: String,
    val stickerLabel: String,
    val folderPath: String
)
