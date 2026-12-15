package com.labix.navirom.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Deselect
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOff
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.outlined.FolderOff
import androidx.compose.material.icons.outlined.Nfc
import androidx.compose.material.icons.filled.Album
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.labix.navirom.data.local.LocalMusicFolder
import com.labix.navirom.data.model.DownloadStatus
import com.labix.navirom.data.model.NaviromTrack
import com.labix.navirom.ui.AppLanguage
import com.labix.navirom.ui.NaviromStrings
import com.labix.navirom.ui.components.AlbumCard
import com.labix.navirom.ui.components.ArtistCard
import com.labix.navirom.ui.components.TrackListItem
import com.labix.navirom.ui.util.LocalFilesSubTab
import com.labix.navirom.ui.util.LocalLibrarySort
import com.labix.navirom.ui.util.LocalSortOrder
import com.labix.navirom.ui.util.filterLocalAlbums
import com.labix.navirom.ui.util.filterLocalArtists
import com.labix.navirom.ui.util.filterLocalFolders
import com.labix.navirom.ui.util.filterLocalTracks
import com.labix.navirom.ui.util.rememberNaviromHaptics
import kotlinx.coroutines.delay

/**
 * On-device Local Files hub: folders, songs, albums and artists derived only from
 * the scanned local music folders, with search and per-sub-tab sorting.
 */
@Composable
fun LocalFilesContent(
    subTab: LocalFilesSubTab,
    onSubTabSelected: (LocalFilesSubTab) -> Unit,
    sortOrder: LocalSortOrder,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    localTracks: List<NaviromTrack>,
    localFolders: List<LocalMusicFolder>,
    disabledLocalFolderIds: Set<String>,
    currentTrack: NaviromTrack?,
    isPlaying: Boolean,
    downloadStatuses: Map<String, DownloadStatus>,
    downloadProgresses: Map<String, Float>,
    favoriteIds: List<String>,
    appLanguage: AppLanguage,
    miniPlayerVisible: Boolean,
    isScanningLocalAudio: Boolean,
    onRequestLocalScan: () -> Unit,
    onGoToSettings: () -> Unit,
    onToggleLocalFolder: (String) -> Unit,
    onSelectAllLocalFolders: () -> Unit,
    onDeselectAllLocalFolders: () -> Unit,
    onSelectAlbum: (String) -> Unit,
    onSelectArtist: (String) -> Unit,
    onTrackClick: (NaviromTrack, List<NaviromTrack>) -> Unit,
    onPlayAll: (List<NaviromTrack>) -> Unit,
    onShuffleAll: (List<NaviromTrack>) -> Unit,
    onSmartShuffle: ((List<NaviromTrack>?) -> Unit)?,
    onPlayTracksNext: ((List<NaviromTrack>) -> Unit)?,
    onAddTracksToQueue: ((List<NaviromTrack>) -> Unit)?,
    onToggleFavorite: (String) -> Unit,
    onDownloadTrack: (NaviromTrack) -> Unit,
    onPlayNext: (NaviromTrack) -> Unit,
    onAddToQueue: (NaviromTrack) -> Unit,
    onOpenNfcStickers: () -> Unit,
    modifier: Modifier = Modifier
) {
    fun str(key: String): String = NaviromStrings.get(key, appLanguage)
    val haptics = rememberNaviromHaptics()
    val context = LocalContext.current

    val enabledFolders = remember(localFolders, disabledLocalFolderIds) {
        LocalLibrarySort.enabledLocalFolders(localFolders, disabledLocalFolderIds)
            .let { LocalLibrarySort.sortFolders(it, sortOrder) }
    }
    val enabledTracks = remember(localFolders, localTracks, disabledLocalFolderIds) {
        if (localFolders.any { it.tracks.isNotEmpty() }) {
            LocalLibrarySort.enabledLocalTracks(localFolders, disabledLocalFolderIds)
        } else {
            localTracks
        }
    }
    val albumGroups = remember(enabledTracks) { LocalLibrarySort.buildAlbums(enabledTracks) }
    val artistGroups = remember(enabledTracks) { LocalLibrarySort.buildArtists(enabledTracks) }

    val visibleFolders = remember(enabledFolders, searchQuery) {
        filterLocalFolders(enabledFolders, searchQuery)
    }
    val visibleTracks = remember(enabledTracks, sortOrder, searchQuery) {
        filterLocalTracks(LocalLibrarySort.sortTracks(enabledTracks, sortOrder), searchQuery)
    }
    val visibleAlbums = remember(albumGroups, sortOrder, searchQuery) {
        filterLocalAlbums(LocalLibrarySort.sortAlbums(albumGroups, sortOrder), searchQuery)
    }
    val visibleArtists = remember(artistGroups, sortOrder, searchQuery) {
        filterLocalArtists(LocalLibrarySort.sortArtists(artistGroups, sortOrder), searchQuery)
    }

    val counts = mapOf(
        LocalFilesSubTab.FOLDERS to enabledFolders.size,
        LocalFilesSubTab.SONGS to enabledTracks.size,
        LocalFilesSubTab.ALBUMS to albumGroups.size,
        LocalFilesSubTab.ARTISTS to artistGroups.size
    )

    val songsListState = rememberLazyListState()
    val albumsGridState = rememberLazyGridState()
    val artistsGridState = rememberLazyGridState()

    var isSongSelectionMode by remember { mutableStateOf(false) }
    var selectedSongIds by remember { mutableStateOf(emptySet<String>()) }
    var isAlbumSelectionMode by remember { mutableStateOf(false) }
    var selectedAlbumIds by remember { mutableStateOf(emptySet<String>()) }
    var isArtistSelectionMode by remember { mutableStateOf(false) }
    var selectedArtistIds by remember { mutableStateOf(emptySet<String>()) }

    var rippleTrigger by remember { mutableStateOf(0L) }
    var rippleOriginIndex by remember { mutableStateOf(-1) }
    var rippleVisibleIds by remember { mutableStateOf(emptySet<String>()) }

    fun resetRipple() {
        rippleTrigger = 0L
        rippleOriginIndex = -1
        rippleVisibleIds = emptySet()
    }

    fun clearSongSelection() {
        isSongSelectionMode = false
        selectedSongIds = emptySet()
        resetRipple()
    }

    fun clearAlbumSelection() {
        isAlbumSelectionMode = false
        selectedAlbumIds = emptySet()
        resetRipple()
    }

    fun clearArtistSelection() {
        isArtistSelectionMode = false
        selectedArtistIds = emptySet()
        resetRipple()
    }

    LaunchedEffect(subTab) {
        clearSongSelection()
        clearAlbumSelection()
        clearArtistSelection()
    }

    LaunchedEffect(rippleTrigger) {
        if (rippleTrigger != 0L) {
            delay(4400)
            resetRipple()
        }
    }

    BackHandler(enabled = isSongSelectionMode || isAlbumSelectionMode || isArtistSelectionMode) {
        clearSongSelection()
        clearAlbumSelection()
        clearArtistSelection()
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LocalFilesSubTab.entries.forEach { tab ->
                EditorialSubTabItem(
                    title = "${str(tab.labelKey)} (${counts[tab] ?: 0})",
                    isSelected = subTab == tab,
                    onClick = {
                        haptics.click()
                        onSubTabSelected(tab)
                    },
                    testTag = "local_subtab_${tab.name.lowercase()}"
                )
            }
        }

        if (subTab == LocalFilesSubTab.FOLDERS) {
            OutlinedButton(
                onClick = onOpenNfcStickers,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .testTag("open_nfc_stickers")
            ) {
                Icon(Icons.Outlined.Nfc, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.Start) {
                    Text(str("nfc_stickers_title"))
                    Text(str("nfc_stickers_row_hint"), style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        // Search is rendered in the Library header (minimized icon -> expands over greeting).

        val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        focusManager.clearFocus()
                    }
                }
        ) {
            when (subTab) {
                LocalFilesSubTab.FOLDERS -> LocalFoldersView(
                    allFoldersWithMusic = localFolders.filter { it.tracks.isNotEmpty() },
                    enabledFolders = enabledFolders,
                    visibleFolders = visibleFolders,
                    disabledLocalFolderIds = disabledLocalFolderIds,
                    searchActive = searchQuery.isNotBlank(),
                    currentTrack = currentTrack,
                    isPlaying = isPlaying,
                    downloadStatuses = downloadStatuses,
                    downloadProgresses = downloadProgresses,
                    favoriteIds = favoriteIds,
                    isScanningLocalAudio = isScanningLocalAudio,
                    onRequestLocalScan = onRequestLocalScan,
                    onGoToSettings = onGoToSettings,
                    onToggleLocalFolder = onToggleLocalFolder,
                    onSelectAllLocalFolders = onSelectAllLocalFolders,
                    onDeselectAllLocalFolders = onDeselectAllLocalFolders,
                    onTrackClick = onTrackClick,
                    onPlayAll = onPlayAll,
                    onShuffleAll = onShuffleAll,
                    onPlayTracksNext = onPlayTracksNext,
                    onAddTracksToQueue = onAddTracksToQueue,
                    onToggleFavorite = onToggleFavorite,
                    onDownloadTrack = onDownloadTrack,
                    onPlayNext = onPlayNext,
                    onAddToQueue = onAddToQueue,
                    str = ::str
                )

                LocalFilesSubTab.SONGS -> LocalSongsView(
                    songs = visibleTracks,
                    listState = songsListState,
                    currentTrack = currentTrack,
                    isPlaying = isPlaying,
                    downloadStatuses = downloadStatuses,
                    downloadProgresses = downloadProgresses,
                    favoriteIds = favoriteIds,
                    isSelectionMode = isSongSelectionMode,
                    selectedIds = selectedSongIds,
                    rippleTrigger = rippleTrigger,
                    rippleOriginIndex = rippleOriginIndex,
                    rippleVisibleIds = rippleVisibleIds,
                    onTrackClick = onTrackClick,
                    onPlayAll = onPlayAll,
                    onShuffleAll = onShuffleAll,
                    onSmartShuffle = onSmartShuffle,
                    onToggleFavorite = onToggleFavorite,
                    onDownloadTrack = onDownloadTrack,
                    onPlayNext = onPlayNext,
                    onAddToQueue = onAddToQueue,
                    onRequestLocalScan = onRequestLocalScan,
                    onSelectionStarted = { track, index ->
                        isSongSelectionMode = true
                        selectedSongIds = setOf(track.id)
                        rippleVisibleIds = songsListState.layoutInfo.visibleItemsInfo
                            .map { it.key.toString() }.toSet()
                        rippleOriginIndex = index
                        rippleTrigger += 1
                    },
                    onToggleSelected = { id ->
                        selectedSongIds = if (id in selectedSongIds) {
                            selectedSongIds - id
                        } else {
                            selectedSongIds + id
                        }
                        if (selectedSongIds.isEmpty()) clearSongSelection()
                    },
                    onCancelSelection = { clearSongSelection() },
                    onSelectAll = { selectedSongIds = visibleTracks.map { it.id }.toSet() },
                    onAddSelection = {
                        val selected = visibleTracks.filter { it.id in selectedSongIds }
                        onAddTracksToQueue?.invoke(selected)
                        android.widget.Toast.makeText(
                            context,
                            String.format(str("toast_added_queue"), selected.size),
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                        clearSongSelection()
                    },
                    str = ::str,
                    miniPlayerVisible = miniPlayerVisible
                )

                LocalFilesSubTab.ALBUMS -> LocalAlbumsView(
                    albums = visibleAlbums,
                    gridState = albumsGridState,
                    isSelectionMode = isAlbumSelectionMode,
                    selectedIds = selectedAlbumIds,
                    rippleTrigger = rippleTrigger,
                    rippleOriginIndex = rippleOriginIndex,
                    rippleVisibleIds = rippleVisibleIds,
                    onSelectAlbum = onSelectAlbum,
                    onSelectionStarted = { albumId, index ->
                        isAlbumSelectionMode = true
                        selectedAlbumIds = setOf(albumId)
                        rippleVisibleIds = albumsGridState.layoutInfo.visibleItemsInfo
                            .map { it.key.toString() }.toSet()
                        rippleOriginIndex = index
                        rippleTrigger += 1
                    },
                    onToggleSelected = { id ->
                        selectedAlbumIds = if (id in selectedAlbumIds) {
                            selectedAlbumIds - id
                        } else {
                            selectedAlbumIds + id
                        }
                        if (selectedAlbumIds.isEmpty()) clearAlbumSelection()
                    },
                    onCancelSelection = { clearAlbumSelection() },
                    onSelectAll = { selectedAlbumIds = visibleAlbums.map { it.album.id }.toSet() },
                    onAddSelection = {
                        val tracks = visibleAlbums
                            .filter { it.album.id in selectedAlbumIds }
                            .flatMap { it.tracks }
                            .distinctBy { it.id }
                        onAddTracksToQueue?.invoke(tracks)
                        android.widget.Toast.makeText(
                            context,
                            String.format(str("toast_added_queue"), tracks.size),
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                        clearAlbumSelection()
                    },
                    onRequestLocalScan = onRequestLocalScan,
                    str = ::str,
                    miniPlayerVisible = miniPlayerVisible
                )

                LocalFilesSubTab.ARTISTS -> LocalArtistsView(
                    artists = visibleArtists,
                    gridState = artistsGridState,
                    isSelectionMode = isArtistSelectionMode,
                    selectedIds = selectedArtistIds,
                    rippleTrigger = rippleTrigger,
                    rippleOriginIndex = rippleOriginIndex,
                    rippleVisibleIds = rippleVisibleIds,
                    onSelectArtist = onSelectArtist,
                    onSelectionStarted = { artistId, index ->
                        isArtistSelectionMode = true
                        selectedArtistIds = setOf(artistId)
                        rippleVisibleIds = artistsGridState.layoutInfo.visibleItemsInfo
                            .map { it.key.toString() }.toSet()
                        rippleOriginIndex = index
                        rippleTrigger += 1
                    },
                    onToggleSelected = { id ->
                        selectedArtistIds = if (id in selectedArtistIds) {
                            selectedArtistIds - id
                        } else {
                            selectedArtistIds + id
                        }
                        if (selectedArtistIds.isEmpty()) clearArtistSelection()
                    },
                    onCancelSelection = { clearArtistSelection() },
                    onSelectAll = { selectedArtistIds = visibleArtists.map { it.artist.id }.toSet() },
                    onAddSelection = {
                        val tracks = visibleArtists
                            .filter { it.artist.id in selectedArtistIds }
                            .flatMap { it.tracks }
                            .distinctBy { it.id }
                        onAddTracksToQueue?.invoke(tracks)
                        android.widget.Toast.makeText(
                            context,
                            String.format(str("toast_added_queue"), tracks.size),
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                        clearArtistSelection()
                    },
                    onRequestLocalScan = onRequestLocalScan,
                    str = ::str,
                    miniPlayerVisible = miniPlayerVisible
                )
            }
        }
    }
}

@Composable
private fun LocalFoldersView(
    allFoldersWithMusic: List<LocalMusicFolder>,
    enabledFolders: List<LocalMusicFolder>,
    visibleFolders: List<LocalMusicFolder>,
    disabledLocalFolderIds: Set<String>,
    searchActive: Boolean,
    currentTrack: NaviromTrack?,
    isPlaying: Boolean,
    downloadStatuses: Map<String, DownloadStatus>,
    downloadProgresses: Map<String, Float>,
    favoriteIds: List<String>,
    isScanningLocalAudio: Boolean,
    onRequestLocalScan: () -> Unit,
    onGoToSettings: () -> Unit,
    onToggleLocalFolder: (String) -> Unit,
    onSelectAllLocalFolders: () -> Unit,
    onDeselectAllLocalFolders: () -> Unit,
    onTrackClick: (NaviromTrack, List<NaviromTrack>) -> Unit,
    onPlayAll: (List<NaviromTrack>) -> Unit,
    onShuffleAll: (List<NaviromTrack>) -> Unit,
    onPlayTracksNext: ((List<NaviromTrack>) -> Unit)?,
    onAddTracksToQueue: ((List<NaviromTrack>) -> Unit)?,
    onToggleFavorite: (String) -> Unit,
    onDownloadTrack: (NaviromTrack) -> Unit,
    onPlayNext: (NaviromTrack) -> Unit,
    onAddToQueue: (NaviromTrack) -> Unit,
    str: (String) -> String
) {
    val haptics = rememberNaviromHaptics()
    val context = LocalContext.current
    val allLocalSelected = remember(allFoldersWithMusic, disabledLocalFolderIds) {
        allFoldersWithMusic.none { disabledLocalFolderIds.contains(it.id) }
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize().testTag("local_files_tab_list")
    ) {
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f)
                ),
                modifier = Modifier.fillMaxWidth().testTag("local_device_music_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.SdStorage,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = str("local_music_folders_title"),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (enabledFolders.isNotEmpty()) {
                                String.format(
                                    str("local_folders_active"),
                                    enabledFolders.size,
                                    allFoldersWithMusic.size
                                ) + " • ${enabledFolders.sumOf { it.trackCount }} ${str("tracks_count")}"
                            } else {
                                str("local_music_folders_subtitle")
                            },
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                            color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (allFoldersWithMusic.isNotEmpty()) {
                            Button(
                                onClick = {
                                    haptics.click()
                                    if (allLocalSelected) onDeselectAllLocalFolders() else onSelectAllLocalFolders()
                                },
                                modifier = Modifier.size(36.dp),
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (allLocalSelected) Icons.Filled.Deselect else Icons.Filled.SelectAll,
                                            contentDescription = if (allLocalSelected) {
                                                str("deselect_all_local_folders")
                                            } else {
                                                str("select_all_local_folders")
                                            },
                                            tint = MaterialTheme.colorScheme.onTertiary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }

                        IconButton(
                            onClick = {
                                haptics.click()
                                onRequestLocalScan()
                            },
                            enabled = !isScanningLocalAudio,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                border = BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.3f)
                                ),
                                modifier = Modifier.size(32.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (isScanningLocalAudio) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(14.dp),
                                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                                            strokeWidth = 1.5.dp
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Filled.Refresh,
                                            contentDescription = if (enabledFolders.isEmpty()) {
                                                str("scan_device_folders")
                                            } else {
                                                str("rescan_device_folders")
                                            },
                                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (allFoldersWithMusic.isNotEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp, bottom = 2.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${str("local_folders_header")} (${visibleFolders.size})",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = String.format(
                                str("local_folders_active"),
                                enabledFolders.size,
                                allFoldersWithMusic.size
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                    TextButton(
                        onClick = {
                            haptics.click()
                            if (allLocalSelected) onDeselectAllLocalFolders() else onSelectAllLocalFolders()
                        },
                        modifier = Modifier
                            .align(Alignment.End)
                            .testTag("local_folders_bulk_selection"),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) {
                        Text(
                            text = str(if (allLocalSelected) "deselect_all_local_folders" else "select_all_local_folders"),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            items(visibleFolders, key = { "local_folder_${it.id}" }) { folder ->
                val isFolderEnabled = !disabledLocalFolderIds.contains(folder.id)
                var isExpanded by remember(folder.id) { mutableStateOf(false) }

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("local_folder_card_${folder.id.hashCode()}"),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isFolderEnabled) {
                            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.3f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f)
                        }
                    ),
                    border = if (isFolderEnabled) {
                        BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f))
                    } else {
                        BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                    }
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(58.dp)
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isFolderEnabled) {
                                    MaterialTheme.colorScheme.tertiary
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isFolderEnabled) {
                                            Icons.Filled.Folder
                                        } else {
                                            Icons.Outlined.FolderOff
                                        },
                                        contentDescription = null,
                                        tint = if (isFolderEnabled) {
                                            MaterialTheme.colorScheme.onTertiary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = folder.name,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (isFolderEnabled) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${folder.trackCount} ${str("tracks_count")} • " +
                                        if (folder.totalDurationSeconds >= 3600) {
                                            "${folder.totalDurationSeconds / 3600}h ${(folder.totalDurationSeconds % 3600) / 60}m"
                                        } else {
                                            "${folder.totalDurationSeconds / 60} min"
                                        },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            IconButton(
                                onClick = {
                                    haptics.click()
                                    if (!isFolderEnabled) onToggleLocalFolder(folder.id)
                                    onPlayAll(folder.tracks)
                                },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = str("local_folder_play_all"),
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            IconButton(
                                onClick = {
                                    haptics.click()
                                    isExpanded = !isExpanded
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                    contentDescription = if (isExpanded) {
                                        str("collapse")
                                    } else {
                                        str("expand")
                                    },
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        AnimatedVisibility(
                            visible = isExpanded,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    FilledTonalButton(
                                        onClick = {
                                            haptics.click()
                                            if (!isFolderEnabled) onToggleLocalFolder(folder.id)
                                            onShuffleAll(folder.tracks)
                                        },
                                        shape = CircleShape,
                                        modifier = Modifier.size(32.dp),
                                        colors = ButtonDefaults.filledTonalButtonColors(
                                            containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                                        ),
                                        contentPadding = PaddingValues(0.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.Shuffle,
                                            contentDescription = str("local_folder_shuffle"),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }

                                    FilledTonalButton(
                                        onClick = {
                                            haptics.click()
                                            if (!isFolderEnabled) onToggleLocalFolder(folder.id)
                                            onPlayTracksNext?.invoke(folder.tracks)
                                            android.widget.Toast.makeText(
                                                context,
                                                String.format(str("toast_added_next"), folder.tracks.size),
                                                android.widget.Toast.LENGTH_SHORT
                                            ).show()
                                        },
                                        shape = CircleShape,
                                        modifier = Modifier
                                            .size(32.dp)
                                            .testTag("local_folder_play_next_${folder.id.hashCode()}"),
                                        colors = ButtonDefaults.filledTonalButtonColors(
                                            containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.85f),
                                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                                        ),
                                        contentPadding = PaddingValues(0.dp)
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.PlaylistAdd,
                                            contentDescription = str("folder_play_next"),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }

                                    FilledTonalButton(
                                        onClick = {
                                            haptics.click()
                                            if (!isFolderEnabled) onToggleLocalFolder(folder.id)
                                            onAddTracksToQueue?.invoke(folder.tracks)
                                            android.widget.Toast.makeText(
                                                context,
                                                String.format(str("toast_added_queue"), folder.tracks.size),
                                                android.widget.Toast.LENGTH_SHORT
                                            ).show()
                                        },
                                        shape = CircleShape,
                                        modifier = Modifier
                                            .size(32.dp)
                                            .testTag("local_folder_add_to_queue_${folder.id.hashCode()}"),
                                        colors = ButtonDefaults.filledTonalButtonColors(
                                            containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.85f),
                                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                                        ),
                                        contentPadding = PaddingValues(0.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.QueueMusic,
                                            contentDescription = str("folder_add_to_queue"),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }

                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                )

                                folder.tracks.forEach { track ->
                                    TrackListItem(
                                        track = track,
                                        isPlaying = currentTrack?.id == track.id && isPlaying,
                                        isCurrentTrack = currentTrack?.id == track.id,
                                        downloadStatus = downloadStatuses[track.id]
                                            ?: DownloadStatus.NOT_DOWNLOADED,
                                        downloadProgress = downloadProgresses[track.id] ?: 0f,
                                        isFavorite = favoriteIds.contains(track.id),
                                        trackList = folder.tracks,
                                        onTrackClick = { onTrackClick(track, folder.tracks) },
                                        onToggleFavorite = { onToggleFavorite(track.id) },
                                        onDownloadClick = { onDownloadTrack(track) },
                                        onPlayNext = { onPlayNext(track) },
                                        onAddToQueue = { onAddToQueue(track) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else if (!searchActive || visibleFolders.isEmpty()) {
            item {
                LocalEmptyStateCard(
                    icon = Icons.Filled.FolderOff,
                    message = if (allFoldersWithMusic.isEmpty()) {
                        str("no_local_folders_found")
                    } else {
                        str("no_local_folders_enabled_in_settings")
                    },
                    actionLabel = if (allFoldersWithMusic.isEmpty()) {
                        str("scan_device_folders")
                    } else {
                        str("btn_open_settings_folders")
                    },
                    onAction = {
                        if (allFoldersWithMusic.isEmpty()) onRequestLocalScan() else onGoToSettings()
                    }
                )
            }
        }
    }
}

@Composable
private fun LocalSongsView(
    songs: List<NaviromTrack>,
    listState: androidx.compose.foundation.lazy.LazyListState,
    currentTrack: NaviromTrack?,
    isPlaying: Boolean,
    downloadStatuses: Map<String, DownloadStatus>,
    downloadProgresses: Map<String, Float>,
    favoriteIds: List<String>,
    isSelectionMode: Boolean,
    selectedIds: Set<String>,
    rippleTrigger: Long,
    rippleOriginIndex: Int,
    rippleVisibleIds: Set<String>,
    onTrackClick: (NaviromTrack, List<NaviromTrack>) -> Unit,
    onPlayAll: (List<NaviromTrack>) -> Unit,
    onShuffleAll: (List<NaviromTrack>) -> Unit,
    onSmartShuffle: ((List<NaviromTrack>?) -> Unit)?,
    onToggleFavorite: (String) -> Unit,
    onDownloadTrack: (NaviromTrack) -> Unit,
    onPlayNext: (NaviromTrack) -> Unit,
    onAddToQueue: (NaviromTrack) -> Unit,
    onRequestLocalScan: () -> Unit,
    onSelectionStarted: (NaviromTrack, Int) -> Unit,
    onToggleSelected: (String) -> Unit,
    onCancelSelection: () -> Unit,
    onSelectAll: () -> Unit,
    onAddSelection: () -> Unit,
    str: (String) -> String,
    miniPlayerVisible: Boolean
) {
    val haptics = rememberNaviromHaptics()

    Box(modifier = Modifier.fillMaxSize()) {
        if (songs.isEmpty()) {
            LocalEmptyStateCard(
                icon = Icons.Filled.LibraryMusic,
                message = str("local_no_songs"),
                actionLabel = str("scan_device_folders"),
                onAction = onRequestLocalScan,
                modifier = Modifier.align(Alignment.Center)
            )
        } else {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 80.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxSize().testTag("local_songs_list_view")
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${songs.size} ${str("subtab_songs").lowercase()}",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = { onPlayAll(songs) },
                                shape = CircleShape,
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier.size(38.dp).testTag("songs_play_all_btn")
                            ) {
                                Icon(
                                    Icons.Filled.PlayArrow,
                                    contentDescription = str("btn_play_all"),
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            FilledTonalButton(
                                onClick = { onShuffleAll(songs) },
                                shape = CircleShape,
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier.size(38.dp).testTag("songs_shuffle_all_btn")
                            ) {
                                Icon(
                                    Icons.Filled.Shuffle,
                                    contentDescription = str("btn_shuffle"),
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            FilledTonalButton(
                                onClick = {
                                    haptics.click()
                                    if (onSmartShuffle != null) {
                                        onSmartShuffle(songs)
                                    } else {
                                        onShuffleAll(songs)
                                    }
                                },
                                shape = CircleShape,
                                contentPadding = PaddingValues(0.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                modifier = Modifier.size(38.dp).testTag("songs_smart_shuffle_btn")
                            ) {
                                Icon(
                                    Icons.Filled.AutoAwesome,
                                    contentDescription = str("smart_shuffle"),
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }

                itemsIndexed(songs, key = { _, track -> track.id }) { index, track ->
                    TrackListItem(
                        track = track,
                        isPlaying = isPlaying,
                        isCurrentTrack = currentTrack?.id == track.id,
                        downloadStatus = downloadStatuses[track.id] ?: DownloadStatus.NOT_DOWNLOADED,
                        downloadProgress = downloadProgresses[track.id],
                        isFavorite = favoriteIds.contains(track.id),
                        showCoverArt = true,
                        trackList = songs,
                        onTrackClick = {
                            if (isSelectionMode) {
                                onToggleSelected(track.id)
                            } else {
                                onTrackClick(track, songs)
                            }
                        },
                        onToggleFavorite = { onToggleFavorite(track.id) },
                        onDownloadClick = { onDownloadTrack(track) },
                        onPlayNext = { onPlayNext(track) },
                        onAddToQueue = { onAddToQueue(track) },
                        onLongClick = {
                            if (!isSelectionMode) onSelectionStarted(track, index)
                        },
                        isSelectionMode = isSelectionMode,
                        isSelected = track.id in selectedIds,
                        rippleTrigger = rippleTrigger,
                        rippleOriginIndex = rippleOriginIndex,
                        itemIndex = index,
                        rippleVisible = track.id in rippleVisibleIds,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                }
            }
        }

        if (isSelectionMode) {
            SelectionActionBar(
                count = selectedIds.size,
                allSelected = songs.isNotEmpty() && selectedIds.containsAll(songs.map { it.id }),
                onCancel = onCancelSelection,
                onSelectAll = onSelectAll,
                onAdd = onAddSelection,
                str = str,
                miniPlayerVisible = miniPlayerVisible,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}

@Composable
private fun LocalAlbumsView(
    albums: List<com.labix.navirom.ui.util.LocalAlbumGroup>,
    gridState: androidx.compose.foundation.lazy.grid.LazyGridState,
    isSelectionMode: Boolean,
    selectedIds: Set<String>,
    rippleTrigger: Long,
    rippleOriginIndex: Int,
    rippleVisibleIds: Set<String>,
    onSelectAlbum: (String) -> Unit,
    onSelectionStarted: (String, Int) -> Unit,
    onToggleSelected: (String) -> Unit,
    onCancelSelection: () -> Unit,
    onSelectAll: () -> Unit,
    onAddSelection: () -> Unit,
    onRequestLocalScan: () -> Unit,
    str: (String) -> String,
    miniPlayerVisible: Boolean
) {
    val haptics = rememberNaviromHaptics()

    Box(modifier = Modifier.fillMaxSize()) {
        if (albums.isEmpty()) {
            LocalEmptyStateCard(
                icon = Icons.Filled.Album,
                message = str("local_no_albums"),
                actionLabel = str("scan_device_folders"),
                onAction = onRequestLocalScan,
                modifier = Modifier.align(Alignment.Center)
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 160.dp),
                state = gridState,
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 80.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize().testTag("local_albums_grid_view")
            ) {
                itemsIndexed(albums, key = { _, group -> group.album.id }) { index, group ->
                    AlbumCard(
                        album = group.album,
                        onClick = {
                            if (isSelectionMode) {
                                onToggleSelected(group.album.id)
                            } else {
                                haptics.click()
                                onSelectAlbum(group.album.id)
                            }
                        },
                        onLongClick = {
                            if (!isSelectionMode) onSelectionStarted(group.album.id, index)
                        },
                        isSelectionMode = isSelectionMode,
                        isSelected = group.album.id in selectedIds,
                        rippleTrigger = rippleTrigger,
                        rippleOriginIndex = rippleOriginIndex,
                        itemIndex = index,
                        rippleVisible = group.album.id in rippleVisibleIds
                    )
                }
            }
        }

        if (isSelectionMode) {
            SelectionActionBar(
                count = selectedIds.size,
                allSelected = albums.isNotEmpty() &&
                    selectedIds.containsAll(albums.map { it.album.id }),
                onCancel = onCancelSelection,
                onSelectAll = onSelectAll,
                onAdd = onAddSelection,
                str = str,
                miniPlayerVisible = miniPlayerVisible,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}

@Composable
private fun LocalArtistsView(
    artists: List<com.labix.navirom.ui.util.LocalArtistGroup>,
    gridState: androidx.compose.foundation.lazy.grid.LazyGridState,
    isSelectionMode: Boolean,
    selectedIds: Set<String>,
    rippleTrigger: Long,
    rippleOriginIndex: Int,
    rippleVisibleIds: Set<String>,
    onSelectArtist: (String) -> Unit,
    onSelectionStarted: (String, Int) -> Unit,
    onToggleSelected: (String) -> Unit,
    onCancelSelection: () -> Unit,
    onSelectAll: () -> Unit,
    onAddSelection: () -> Unit,
    onRequestLocalScan: () -> Unit,
    str: (String) -> String,
    miniPlayerVisible: Boolean
) {
    val haptics = rememberNaviromHaptics()

    Box(modifier = Modifier.fillMaxSize()) {
        if (artists.isEmpty()) {
            LocalEmptyStateCard(
                icon = Icons.Filled.Person,
                message = str("local_no_artists"),
                actionLabel = str("scan_device_folders"),
                onAction = onRequestLocalScan,
                modifier = Modifier.align(Alignment.Center)
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 140.dp),
                state = gridState,
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 80.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize().testTag("local_artists_grid_view")
            ) {
                itemsIndexed(artists, key = { _, group -> group.artist.id }) { index, group ->
                    ArtistCard(
                        artist = group.artist,
                        onClick = {
                            if (isSelectionMode) {
                                onToggleSelected(group.artist.id)
                            } else {
                                haptics.click()
                                onSelectArtist(group.artist.id)
                            }
                        },
                        onLongClick = {
                            if (!isSelectionMode) onSelectionStarted(group.artist.id, index)
                        },
                        isSelectionMode = isSelectionMode,
                        isSelected = group.artist.id in selectedIds,
                        rippleTrigger = rippleTrigger,
                        rippleOriginIndex = rippleOriginIndex,
                        itemIndex = index,
                        rippleVisible = group.artist.id in rippleVisibleIds
                    )
                }
            }
        }

        if (isSelectionMode) {
            SelectionActionBar(
                count = selectedIds.size,
                allSelected = artists.isNotEmpty() &&
                    selectedIds.containsAll(artists.map { it.artist.id }),
                onCancel = onCancelSelection,
                onSelectAll = onSelectAll,
                onAdd = onAddSelection,
                str = str,
                miniPlayerVisible = miniPlayerVisible,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}

@Composable
private fun LocalEmptyStateCard(
    icon: ImageVector,
    message: String,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(36.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            TextButton(onClick = onAction) {
                Text(actionLabel)
            }
        }
    }
}
