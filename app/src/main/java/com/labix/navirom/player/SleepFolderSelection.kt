package com.labix.navirom.player

import com.labix.navirom.data.local.LocalMusicFolder
import com.labix.navirom.data.model.NaviromTrack
import kotlin.random.Random

object SleepFolderSelection {
    fun tracksForFolder(
        folders: List<LocalMusicFolder>,
        folderPath: String?
    ): List<NaviromTrack> {
        if (folderPath.isNullOrBlank()) return emptyList()
        val selected = folderPath.trimEnd('/')
        val folder = folders.firstOrNull {
            it.id.trimEnd('/') == selected || it.path.trimEnd('/') == selected
        } ?: return emptyList()
        return folder.tracks.filter { it.streamUrl.isNotBlank() || !it.localFilePath.isNullOrBlank() }
    }

    fun shuffledQueue(
        folders: List<LocalMusicFolder>,
        folderPath: String?,
        random: Random = Random.Default
    ): List<NaviromTrack> = tracksForFolder(folders, folderPath).shuffled(random)
}
