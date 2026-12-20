package com.labix.navirom.ui.screens

import androidx.activity.compose.BackHandler
import java.util.Calendar
import androidx.compose.animation.*
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.labix.navirom.data.model.*
import com.labix.navirom.data.local.LocalMusicFolder
import com.labix.navirom.ui.AppLanguage
import com.labix.navirom.ui.LibrarySubTab
import com.labix.navirom.ui.NaviromStrings
import com.labix.navirom.ui.SongSortOrder
import com.labix.navirom.ui.components.ActionButtonGroup
import com.labix.navirom.ui.components.AlbumCard
import com.labix.navirom.ui.components.DualAudioPlayButton
import com.labix.navirom.ui.components.ArtistCard
import com.labix.navirom.ui.components.SleekFeatureCard
import com.labix.navirom.ui.components.SongAlbumCover
import com.labix.navirom.ui.components.TrackListItem
import com.labix.navirom.ui.util.LocalFilesSubTab
import com.labix.navirom.ui.util.LocalSortOrder
import com.labix.navirom.ui.util.defaultSortOrder
import com.labix.navirom.ui.util.normalizeSearchText
import com.labix.navirom.ui.util.rememberNaviromHaptics
import com.labix.navirom.ui.util.searchAndRank
import com.labix.navirom.ui.util.sortOptions
import com.labix.ui.theme.*
import com.labix.navirom.ui.layout.CardMaxWidth

import com.labix.navirom.ui.components.ArtistDetailView
import com.labix.ui.theme.PoppinsFamily
import com.labix.navirom.data.api.ServerLibraryBrowseState
import com.labix.navirom.data.api.ServerLibraryCategory
import com.labix.navirom.data.api.ServerAlbumSort

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    subTab: LibrarySubTab,
    onSubTabSelected: (LibrarySubTab) -> Unit,
    albums: List<NaviromAlbum>,
    artists: List<NaviromArtist>,
    quickMixTracks: List<NaviromTrack>,
    recentlyPlayedTracks: List<NaviromTrack> = emptyList(),
    librarySongs: List<NaviromTrack> = emptyList(),
    songSortOrder: SongSortOrder = SongSortOrder.NAME,
    isSongSortReversed: Boolean = false,
    onSetSongSortOrder: (SongSortOrder) -> Unit = {},
    newestAlbums: List<NaviromAlbum> = emptyList(),
    mostPlayedAlbums: List<NaviromAlbum> = emptyList(),
    randomAlbums: List<NaviromAlbum> = emptyList(),
    onRefreshRandomAlbums: () -> Unit = {},
    profileName: String = "",
    newestTracks: List<NaviromTrack> = emptyList(),
    selectedAlbumId: String?,
    selectedAlbumTracks: List<NaviromTrack>,
    currentTrack: NaviromTrack?,
    isPlaying: Boolean,
    downloadStatuses: Map<String, DownloadStatus>,
    downloadProgresses: Map<String, Float>,
    favoriteIds: List<String>,
    favoriteTracks: List<NaviromTrack> = emptyList(),
    appLanguage: AppLanguage,
    musicFolders: List<com.labix.navirom.data.api.dto.MusicFolderDto> = emptyList(),
    selectedMusicFolderId: String? = null,
    selectedMusicFolderIds: Set<String> = emptySet(),
    onSelectMusicFolder: (String?) -> Unit = {},
    onToggleMusicFolder: (String) -> Unit = {},
    onSelectAllMusicFolders: () -> Unit = {},
    onSyncLibrary: () -> Unit = {},
    onSelectAlbum: (String?) -> Unit,
    onTrackClick: (NaviromTrack, List<NaviromTrack>) -> Unit,
    onPlayAll: (List<NaviromTrack>) -> Unit,
    onShuffleAll: (List<NaviromTrack>) -> Unit,
    onSmartShuffle: ((List<NaviromTrack>?) -> Unit)? = null,
    onPlayTracksNext: ((List<NaviromTrack>) -> Unit)? = null,
    onAddTracksToQueue: ((List<NaviromTrack>) -> Unit)? = null,
    onAddAlbumsToQueue: ((List<String>, (Int) -> Unit) -> Unit)? = null,
    onAddArtistsToQueue: ((List<String>, (Int) -> Unit) -> Unit)? = null,
    miniPlayerVisible: Boolean = false,
    onDownloadTracks: (List<NaviromTrack>) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onDownloadTrack: (NaviromTrack) -> Unit,
    onPlayNext: (NaviromTrack) -> Unit,
    onAddToQueue: (NaviromTrack) -> Unit,
    onGoToSettings: () -> Unit = {},
    onScanNetwork: () -> Unit = {},
    onOpenSidebar: () -> Unit = {},
    onOpenNfcStickers: () -> Unit = {},
    selectedArtistId: String? = null,
    currentArtist: NaviromArtist? = null,
    currentArtistAlbums: List<NaviromAlbum> = emptyList(),
    currentArtistSongs: List<NaviromTrack> = emptyList(),
    isLoadingArtistDetails: Boolean = false,
    onSelectArtist: (String?) -> Unit = {},
    localTracks: List<NaviromTrack> = emptyList(),
    localFolders: List<LocalMusicFolder> = emptyList(),
    disabledLocalFolderIds: Set<String> = emptySet(),
    onToggleLocalFolder: (String) -> Unit = {},
    onSetLocalFolderEnabled: (String, Boolean) -> Unit = { _, _ -> },
    onSelectAllLocalFolders: () -> Unit = {},
    onDeselectAllLocalFolders: () -> Unit = {},
    isScanningLocalAudio: Boolean = false,
    onScanLocalAudio: () -> Unit = {},
    serverLibraryState: ServerLibraryBrowseState = ServerLibraryBrowseState(),
    combinedServerSearchState: ServerLibraryBrowseState = ServerLibraryBrowseState(),
    onOpenServerLibrary: (ServerLibraryCategory, String, ServerAlbumSort) -> Unit = { _, _, _ -> },
    onLoadMoreServerLibrary: () -> Unit = {},
    onRetryServerLibrary: () -> Unit = {},
    onSearchCombinedServerSongs: (String) -> Unit = {},
    onLoadMoreCombinedServerSongs: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    fun str(key: String): String = NaviromStrings.get(key, appLanguage)
    val haptics = rememberNaviromHaptics()
    val context = androidx.compose.ui.platform.LocalContext.current

    val permissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            onScanLocalAudio()
        }
    }

    val requestLocalPermission = {
        val perm = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            android.Manifest.permission.READ_MEDIA_AUDIO
        } else {
            android.Manifest.permission.READ_EXTERNAL_STORAGE
        }
        val hasPerm = androidx.core.content.ContextCompat.checkSelfPermission(
            context,
            perm
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED

        if (hasPerm) {
            onScanLocalAudio()
        } else {
            permissionLauncher.launch(perm)
        }
    }

    var showFolderSwitcherDialog by remember { mutableStateOf(false) }

    val focusManager = LocalFocusManager.current
    var localSearchQuery by rememberSaveable { mutableStateOf("") }
    var isLocalSearchExpanded by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = isLocalSearchExpanded && subTab == LibrarySubTab.LIBRARIES) {
        isLocalSearchExpanded = false
        focusManager.clearFocus()
    }
    var localSubTab by rememberSaveable { mutableStateOf(LocalFilesSubTab.FOLDERS) }
    LaunchedEffect(subTab) {
        if (subTab != LibrarySubTab.LIBRARIES) {
            isLocalSearchExpanded = false
            focusManager.clearFocus()
        }
    }
    LaunchedEffect(subTab, selectedMusicFolderIds, serverLibraryState.category, serverLibraryState.query) {
        if (subTab == LibrarySubTab.SERVER) {
            onOpenServerLibrary(serverLibraryState.category, serverLibraryState.query, serverLibraryState.albumSort)
        }
    }
    LaunchedEffect(subTab, localSearchQuery, selectedMusicFolderIds) {
        if (subTab == LibrarySubTab.OVERVIEW || subTab == LibrarySubTab.QUICK_MIX) {
            onSearchCombinedServerSongs(localSearchQuery)
        } else {
            onSearchCombinedServerSongs("")
        }
    }
    var localFolderSort by rememberSaveable { mutableStateOf(LocalFilesSubTab.FOLDERS.defaultSortOrder()) }
    var localSongSort by rememberSaveable { mutableStateOf(LocalFilesSubTab.SONGS.defaultSortOrder()) }
    var localAlbumSort by rememberSaveable { mutableStateOf(LocalFilesSubTab.ALBUMS.defaultSortOrder()) }
    var localArtistSort by rememberSaveable { mutableStateOf(LocalFilesSubTab.ARTISTS.defaultSortOrder()) }
    val activeLocalFolderCount = remember(localFolders, disabledLocalFolderIds) {
        localFolders.count { it.tracks.isNotEmpty() && !disabledLocalFolderIds.contains(it.id) }
    }
    val activeLocalSort = when (localSubTab) {
        LocalFilesSubTab.FOLDERS -> localFolderSort
        LocalFilesSubTab.SONGS -> localSongSort
        LocalFilesSubTab.ALBUMS -> localAlbumSort
        LocalFilesSubTab.ARTISTS -> localArtistSort
    }
    fun setActiveLocalSort(order: LocalSortOrder) {
        when (localSubTab) {
            LocalFilesSubTab.FOLDERS -> localFolderSort = order
            LocalFilesSubTab.SONGS -> localSongSort = order
            LocalFilesSubTab.ALBUMS -> localAlbumSort = order
            LocalFilesSubTab.ARTISTS -> localArtistSort = order
        }
    }

    // Hoisted above the album/artist detail branches so the scroll position of the
    // library lists survives opening a detail view and coming back.
    val overviewListState = rememberLazyListState()
    val newestListState = rememberLazyListState()

    // If an album is selected, show the Album Detail view (placed before artist detail view to allow navigating from artist -> album)
    if (selectedAlbumId != null) {
        val selectedAlbum = currentArtistAlbums.find { it.id == selectedAlbumId }
            ?: albums.find { it.id == selectedAlbumId }
            ?: newestAlbums.find { it.id == selectedAlbumId }
            ?: if (selectedAlbumTracks.isNotEmpty()) {
                NaviromAlbum(
                    id = selectedAlbumId,
                    name = selectedAlbumTracks.first().album,
                    artist = selectedAlbumTracks.first().artist,
                    artistId = selectedAlbumTracks.first().artistId,
                    coverArt = selectedAlbumTracks.first().coverArtId,
                    coverArtUrl = selectedAlbumTracks.first().coverArtUrl,
                    songCount = selectedAlbumTracks.size,
                    durationSeconds = selectedAlbumTracks.sumOf { it.durationSeconds }
                )
            } else null

        AlbumDetailView(
            album = selectedAlbum,
            tracks = selectedAlbumTracks,
            currentTrack = currentTrack,
            isPlaying = isPlaying,
            downloadStatuses = downloadStatuses,
            downloadProgresses = downloadProgresses,
            favoriteIds = favoriteIds,
            appLanguage = appLanguage,
            onBack = { onSelectAlbum(null) },
            onTrackClick = { track -> onTrackClick(track, selectedAlbumTracks) },
            onPlayAll = { onPlayAll(selectedAlbumTracks) },
            onShuffleAll = { onShuffleAll(selectedAlbumTracks) },
            onSmartShuffle = { if (onSmartShuffle != null) onSmartShuffle(selectedAlbumTracks) else onShuffleAll(selectedAlbumTracks) },
            onPlayTracksNext = {
                onPlayTracksNext?.invoke(selectedAlbumTracks)
                android.widget.Toast.makeText(context, String.format(str("toast_added_next"), selectedAlbumTracks.size), android.widget.Toast.LENGTH_SHORT).show()
            },
            onAddTracksToQueue = {
                onAddTracksToQueue?.invoke(selectedAlbumTracks)
                android.widget.Toast.makeText(context, String.format(str("toast_added_queue"), selectedAlbumTracks.size), android.widget.Toast.LENGTH_SHORT).show()
            },
            onDownloadAlbum = { onDownloadTracks(selectedAlbumTracks) },
            onToggleFavorite = onToggleFavorite,
            onDownloadTrack = onDownloadTrack,
            onPlayNext = onPlayNext,
            onAddToQueue = onAddToQueue,
            modifier = modifier
        )
        return
    }

    // If an artist is selected, show the Artist Detail view
    if (selectedArtistId != null) {
        ArtistDetailView(
            artist = currentArtist,
            albums = currentArtistAlbums,
            songs = currentArtistSongs,
            isLoading = isLoadingArtistDetails,
            currentTrack = currentTrack,
            isPlaying = isPlaying,
            downloadStatuses = downloadStatuses,
            downloadProgresses = downloadProgresses,
            favoriteIds = favoriteIds,
            appLanguage = appLanguage,
            onBack = { onSelectArtist(null) },
            onSelectAlbum = onSelectAlbum,
            onTrackClick = { track -> onTrackClick(track, currentArtistSongs) },
            onPlayAllSongs = { onPlayAll(currentArtistSongs) },
            onShuffleAllSongs = { onShuffleAll(currentArtistSongs) },
            onSmartShuffleSongs = {
                if (onSmartShuffle != null) {
                    onSmartShuffle(currentArtistSongs)
                } else {
                    onShuffleAll(currentArtistSongs)
                }
            },
            onPlayAllSongsNext = {
                onPlayTracksNext?.invoke(currentArtistSongs)
                android.widget.Toast.makeText(context, String.format(str("toast_added_next"), currentArtistSongs.size), android.widget.Toast.LENGTH_SHORT).show()
            },
            onAddAllSongsToQueue = {
                onAddTracksToQueue?.invoke(currentArtistSongs)
                android.widget.Toast.makeText(context, String.format(str("toast_added_queue"), currentArtistSongs.size), android.widget.Toast.LENGTH_SHORT).show()
            },
            onToggleFavorite = onToggleFavorite,
            onDownloadTrack = onDownloadTrack,
            onPlayNext = onPlayNext,
            onAddToQueue = onAddToQueue,
            modifier = modifier
        )
        return
    }

    val hasLocalMusic = localTracks.isNotEmpty() || librarySongs.isNotEmpty() || localFolders.isNotEmpty()
    val hasServerMusic = albums.isNotEmpty() || artists.isNotEmpty() || quickMixTracks.isNotEmpty() || musicFolders.isNotEmpty()

    if (!hasLocalMusic && !hasServerMusic && subTab != LibrarySubTab.SERVER) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth().padding(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Filled.MusicOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = str("empty_library_title"),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = str("empty_library_desc"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = onScanLocalAudio,
                            shape = CircleShape,
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Filled.FolderOpen, contentDescription = str("scan_local_audio"), modifier = Modifier.size(24.dp))
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        OutlinedButton(
                            onClick = onGoToSettings,
                            shape = CircleShape,
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Filled.Settings, contentDescription = str("btn_connect_server"), modifier = Modifier.size(24.dp))
                        }
                    }
                }
            }
        }
        return
    }

    fun scopeSongs(tracks: List<NaviromTrack>): List<NaviromTrack> = tracks.distinctBy { it.id }
    fun albumMatchesSource(@Suppress("UNUSED_PARAMETER") album: NaviromAlbum): Boolean = true

    val isAllLibrariesSelected = selectedMusicFolderIds.isEmpty() || (musicFolders.isNotEmpty() && selectedMusicFolderIds.size >= musicFolders.size)

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .testTag("library_screen")
        ) {
            // 1. Time-of-day greeting header with profile name & search toggle
            GreetingHeader(
                profileName = profileName,
                appLanguage = appLanguage,
                showSortButton = subTab != LibrarySubTab.SERVER,
                sortOptions = localSubTab.sortOptions(),
                selectedSortOrder = activeLocalSort,
                onSortSelected = ::setActiveLocalSort,
                showSearchButton = subTab != LibrarySubTab.SERVER,
                searchQuery = localSearchQuery,
                onSearchQueryChange = {
                    localSearchQuery = it
                    if (subTab == LibrarySubTab.OVERVIEW || subTab == LibrarySubTab.QUICK_MIX) {
                        onSearchCombinedServerSongs(it)
                    }
                },
                isSearchExpanded = isLocalSearchExpanded,
                onSearchExpandedChange = { isLocalSearchExpanded = it }
            )

            Spacer(modifier = Modifier.height(2.dp))

            // 3. Editorial Minimalist SubTabs (Inspired by ELOME navigation)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                EditorialSubTabItem(
                    title = str("subtab_overview"),
                    isSelected = subTab == LibrarySubTab.OVERVIEW,
                    onClick = { onSubTabSelected(LibrarySubTab.OVERVIEW) },
                    testTag = "tab_overview"
                )
                EditorialSubTabItem(
                    title = "${str("subtab_local_folders")}${if (activeLocalFolderCount > 0) " ($activeLocalFolderCount)" else ""}",
                    isSelected = subTab == LibrarySubTab.LIBRARIES,
                    onClick = { onSubTabSelected(LibrarySubTab.LIBRARIES) },
                    testTag = "tab_local_files"
                )
                EditorialSubTabItem(
                    title = "Server",
                    isSelected = subTab == LibrarySubTab.SERVER,
                    onClick = { onSubTabSelected(LibrarySubTab.SERVER) },
                    testTag = "tab_server"
                )
                EditorialSubTabItem(
                    title = str("subtab_quick_mix"),
                    isSelected = subTab == LibrarySubTab.QUICK_MIX,
                    onClick = { onSubTabSelected(LibrarySubTab.QUICK_MIX) },
                    testTag = "tab_quick_mix"
                )
            }

            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant
            )

            Spacer(modifier = Modifier.height(6.dp))

            AnimatedContent(
                targetState = subTab,
                transitionSpec = {
                    val forward = targetState.ordinal > initialState.ordinal
                    (fadeIn(animationSpec = tween(200)) +
                        slideInHorizontally(animationSpec = tween(200)) { width -> if (forward) width / 6 else -width / 6 })
                        .togetherWith(
                            fadeOut(animationSpec = tween(150)) +
                            slideOutHorizontally(animationSpec = tween(150)) { width -> if (forward) -width / 6 else width / 6 }
                        )
                },
                label = "LibrarySubTabAnimatedTransition",
                modifier = Modifier.fillMaxSize()
            ) { activeSubTab ->
                when (activeSubTab) {
                    LibrarySubTab.OVERVIEW -> {
                    if (localSearchQuery.isNotBlank()) {
                        CombinedLibrarySearchContent(
                            query = localSearchQuery,
                            appLanguage = appLanguage,
                            localTracks = localTracks,
                            serverState = combinedServerSearchState,
                            currentTrack = currentTrack,
                            isPlaying = isPlaying,
                            downloadStatuses = downloadStatuses,
                            downloadProgresses = downloadProgresses,
                            favoriteIds = favoriteIds,
                            miniPlayerVisible = miniPlayerVisible,
                            onLoadMore = onLoadMoreCombinedServerSongs,
                            onTrackClick = onTrackClick,
                            onToggleFavorite = onToggleFavorite,
                            onDownloadTrack = onDownloadTrack,
                            onPlayNext = onPlayNext,
                            onAddToQueue = onAddToQueue
                        )
                    } else {
                    // Overview Dashboard with the 4 requested groups:
                    // 1. Recent Played Songs
                    // 2. Recent Added (Albums & Tracks)
                    // 3. Most Played (Albums)
                    // 4. Random from Library (Albums)
                    val effectiveNewAlbums = (if (newestAlbums.isNotEmpty()) newestAlbums else albums).filter(::albumMatchesSource).take(12)
                    val effectiveMostPlayed = (if (mostPlayedAlbums.isNotEmpty()) mostPlayedAlbums else albums).filter(::albumMatchesSource).take(12)
                    val effectiveRandom = (if (randomAlbums.isNotEmpty()) randomAlbums else albums.shuffled()).filter(::albumMatchesSource).take(12)
                    val overviewRecentTracks = scopeSongs(recentlyPlayedTracks)

                    LazyColumn(
                        state = overviewListState,
                        contentPadding = PaddingValues(top = 4.dp, bottom = 80.dp),
                        verticalArrangement = Arrangement.spacedBy(20.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("library_overview_list")
                    ) {
                        // Group 1: 'Recent Played' Songs
                        item {
                            Column {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Filled.History,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                        Column {
                                            Text(
                                                text = str("recently_played_title"),
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = str("recently_played_subtitle"),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }

                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                if (overviewRecentTracks.isNotEmpty()) {
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 16.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        items(overviewRecentTracks.take(15), key = { "overview_recent_${it.id}" }) { track ->
                                            val isThisPlaying = currentTrack?.id == track.id
                                            Surface(
                                                onClick = { onTrackClick(track, overviewRecentTracks) },
                                                shape = RoundedCornerShape(16.dp),
                                                color = if (isThisPlaying) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                                modifier = Modifier.width(135.dp)
                                            ) {
                                                Column(modifier = Modifier.padding(10.dp)) {
                                                    Box {
                                                        SongAlbumCover(
                                                            coverArtUrl = track.coverArtUrl,
                                                            contentDescription = track.title,
                                                            isAlbum = false,
                                                            shape = RoundedCornerShape(12.dp),
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .height(115.dp)
                                                        )
                                                        if (isThisPlaying && isPlaying) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .matchParentSize()
                                                                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.4f), RoundedCornerShape(12.dp)),
                                                                contentAlignment = Alignment.Center
                                                            ) {
                                                                Icon(
                                                                    imageVector = Icons.Filled.PlayArrow,
                                                                    contentDescription = null,
                                                                    tint = Color.White,
                                                                    modifier = Modifier.size(28.dp)
                                                                )
                                                            }
                                                        }
                                                    }
                                                    Spacer(modifier = Modifier.height(8.dp))
                                                    Text(
                                                        text = track.title,
                                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                                        color = if (isThisPlaying) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = track.artist,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = if (isThisPlaying) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    // Clean empty state card for Recent
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(16.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.History,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(48.dp)
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = str("empty_recent_title"),
                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = str("empty_recent_desc"),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Group 2: 'Recent Added' (Albums & Music)
                        if (effectiveNewAlbums.isNotEmpty()) {
                            item {
                                Column {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = MaterialTheme.colorScheme.secondaryContainer,
                                                modifier = Modifier.size(48.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.Filled.FiberNew,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                            }
                                            Column {
                                                Text(
                                                    text = str("recently_added_title"),
                                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = str("recently_added_subtitle"),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }

                                    }

                                    Spacer(modifier = Modifier.height(10.dp))

                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 16.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        items(effectiveNewAlbums.take(12), key = { "overview_new_${it.id}" }) { album ->
                                            Box(modifier = Modifier.width(145.dp)) {
                                                AlbumCard(
                                                    album = album,
                                                    onClick = { onSelectAlbum(album.id) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Group 3: 'Most Played' (Top Albums)
                        if (effectiveMostPlayed.isNotEmpty()) {
                            item {
                                Column {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                                modifier = Modifier.size(48.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.Filled.TrendingUp,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                            Column {
                                                Text(
                                                    text = str("most_played_title"),
                                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = str("most_played_subtitle"),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))

                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 16.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        items(effectiveMostPlayed.take(12), key = { "overview_most_played_${it.id}" }) { album ->
                                            Box(modifier = Modifier.width(145.dp)) {
                                                AlbumCard(
                                                    album = album,
                                                    onClick = { onSelectAlbum(album.id) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Group 4: 'Random from Library' (Alben)
                        if (effectiveRandom.isNotEmpty()) {
                            item {
                                Column {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = MaterialTheme.colorScheme.primaryContainer,
                                                modifier = Modifier.size(48.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Casino,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                            Column {
                                                Text(
                                                    text = str("random_albums_title"),
                                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = str("random_albums_subtitle"),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }

                                        IconButton(
                                            onClick = onRefreshRandomAlbums,
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Refresh,
                                                contentDescription = str("btn_refresh_random"),
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))

                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 16.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        items(effectiveRandom.take(12), key = { "overview_random_${it.id}" }) { album ->
                                            Box(modifier = Modifier.width(145.dp)) {
                                                AlbumCard(
                                                    album = album,
                                                    onClick = { onSelectAlbum(album.id) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Local Songs in Overview
                        if (localTracks.isNotEmpty()) {
                            item {
                                Column {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = MaterialTheme.colorScheme.primaryContainer,
                                                modifier = Modifier.size(48.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.Filled.FolderOpen,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                            Column {
                                                Text(
                                                    text = str("local_music_tab"),
                                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = "${localTracks.size} ${str("songs_count_suffix")}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }

                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            FilledTonalButton(
                                                onClick = { onPlayAll(localTracks) },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                                shape = RoundedCornerShape(12.dp)
                                            ) {
                                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(str("btn_play_all"), style = MaterialTheme.typography.labelSmall)
                                            }
                                            IconButton(
                                                onClick = { onShuffleAll(localTracks) },
                                                modifier = Modifier.size(48.dp)
                                            ) {
                                                Icon(Icons.Filled.Shuffle, contentDescription = str("btn_shuffle_all"), tint = MaterialTheme.colorScheme.primary)
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))

                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 16.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        items(localTracks.take(15), key = { "overview_local_${it.id}" }) { track ->
                                            val isThisPlaying = currentTrack?.id == track.id
                                            Surface(
                                                onClick = { onTrackClick(track, localTracks) },
                                                shape = RoundedCornerShape(16.dp),
                                                color = if (isThisPlaying) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                                modifier = Modifier.width(135.dp)
                                            ) {
                                                Column(modifier = Modifier.padding(10.dp)) {
                                                    Box {
                                                        SongAlbumCover(
                                                            coverArtUrl = track.coverArtUrl,
                                                            contentDescription = track.title,
                                                            isAlbum = false,
                                                            shape = RoundedCornerShape(12.dp),
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .height(115.dp)
                                                        )
                                                        if (isThisPlaying && isPlaying) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .matchParentSize()
                                                                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.4f), RoundedCornerShape(12.dp)),
                                                                contentAlignment = Alignment.Center
                                                            ) {
                                                                Icon(
                                                                    imageVector = Icons.Filled.PlayArrow,
                                                                    contentDescription = null,
                                                                    tint = Color.White,
                                                                    modifier = Modifier.size(28.dp)
                                                                )
                                                            }
                                                        }
                                                    }
                                                    Spacer(modifier = Modifier.height(8.dp))
                                                    Text(
                                                        text = track.title,
                                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                                        color = if (isThisPlaying) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = track.artist,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = if (isThisPlaying) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    }
                }
                LibrarySubTab.LIBRARIES -> {
                    LocalFilesContent(
                        subTab = localSubTab,
                        onSubTabSelected = { localSubTab = it },
                        sortOrder = activeLocalSort,
                        searchQuery = localSearchQuery,
                        onSearchQueryChange = { localSearchQuery = it },
                        localTracks = localTracks,
                        localFolders = localFolders,
                        disabledLocalFolderIds = disabledLocalFolderIds,
                        currentTrack = currentTrack,
                        isPlaying = isPlaying,
                        downloadStatuses = downloadStatuses,
                        downloadProgresses = downloadProgresses,
                        favoriteIds = favoriteIds,
                        appLanguage = appLanguage,
                        miniPlayerVisible = miniPlayerVisible,
                        isScanningLocalAudio = isScanningLocalAudio,
                        onRequestLocalScan = requestLocalPermission,
                        onGoToSettings = onGoToSettings,
                        onToggleLocalFolder = onToggleLocalFolder,
                        onSelectAllLocalFolders = onSelectAllLocalFolders,
                        onDeselectAllLocalFolders = onDeselectAllLocalFolders,
                        onSelectAlbum = onSelectAlbum,
                        onSelectArtist = onSelectArtist,
                        onTrackClick = onTrackClick,
                        onPlayAll = onPlayAll,
                        onShuffleAll = onShuffleAll,
                        onSmartShuffle = onSmartShuffle,
                        onPlayTracksNext = onPlayTracksNext,
                        onAddTracksToQueue = onAddTracksToQueue,
                        onToggleFavorite = onToggleFavorite,
                        onDownloadTrack = onDownloadTrack,
                        onPlayNext = onPlayNext,
                        onAddToQueue = onAddToQueue,
                        onOpenNfcStickers = onOpenNfcStickers
                    )
                }
                LibrarySubTab.SERVER -> {
                    ServerFilesContent(
                        state = serverLibraryState,
                        appLanguage = appLanguage,
                        currentTrack = currentTrack,
                        isPlaying = isPlaying,
                        downloadStatuses = downloadStatuses,
                        downloadProgresses = downloadProgresses,
                        favoriteIds = favoriteIds,
                        miniPlayerVisible = miniPlayerVisible,
                        allowGlobalAlbumSort = selectedMusicFolderIds.size <= 1 || "__ALL__" in selectedMusicFolderIds,
                        onOpen = onOpenServerLibrary,
                        onLoadMore = onLoadMoreServerLibrary,
                        onRetry = onRetryServerLibrary,
                        onTrackClick = onTrackClick,
                        onSelectAlbum = { onSelectAlbum(it) },
                        onSelectArtist = onSelectArtist,
                        onToggleFavorite = onToggleFavorite,
                        onDownloadTrack = onDownloadTrack,
                        onPlayNext = onPlayNext,
                        onAddToQueue = onAddToQueue,
                        onAddAlbumsToQueue = onAddAlbumsToQueue,
                        onAddArtistsToQueue = onAddArtistsToQueue
                    )
                }
                LibrarySubTab.RECENT -> {
                    val scopedRecent = searchAndRank(scopeSongs(recentlyPlayedTracks), localSearchQuery) { t ->
                        listOf(normalizeSearchText(t.title), normalizeSearchText(t.artist), normalizeSearchText(t.album))
                    }
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 80.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize().testTag("recent_tracks_list")
                    ) {
                        item {
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                                modifier = Modifier.fillMaxWidth().widthIn(max = CardMaxWidth)
                            ) {
                                Column(modifier = Modifier.padding(20.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Filled.History,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                        Column {
                                            Text(
                                                text = str("recently_played_title"),
                                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                            Text(
                                                text = str("recently_played_subtitle"),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                            )
                                        }
                                    }

                                    if (scopedRecent.isNotEmpty()) {
                                        Spacer(modifier = Modifier.height(16.dp))
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Button(
                                                onClick = { onPlayAll(scopedRecent) },
                                                shape = CircleShape,
                                                contentPadding = PaddingValues(0.dp),
                                                modifier = Modifier.size(48.dp)
                                            ) {
                                                Icon(Icons.Filled.PlayArrow, contentDescription = str("play_all"), modifier = Modifier.size(20.dp))
                                            }
                                            FilledTonalButton(
                                                onClick = { onShuffleAll(scopedRecent) },
                                                shape = CircleShape,
                                                contentPadding = PaddingValues(0.dp),
                                                modifier = Modifier.size(48.dp)
                                            ) {
                                                Icon(Icons.Filled.Shuffle, contentDescription = str("shuffle_all"), modifier = Modifier.size(20.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (scopedRecent.isEmpty()) {
                            item {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(
                                            imageVector = Icons.Outlined.History,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(48.dp)
                                        )
                                        Spacer(modifier = Modifier.height(12.dp))
                                        Text(
                                            text = str("empty_recent_title"),
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = str("empty_recent_desc"),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        } else {
                            items(scopedRecent, key = { it.id }) { track ->
                                TrackListItem(
                                    track = track,
                                    isPlaying = isPlaying,
                                    isCurrentTrack = currentTrack?.id == track.id,
                                    downloadStatus = downloadStatuses[track.id] ?: DownloadStatus.NOT_DOWNLOADED,
                                    downloadProgress = downloadProgresses[track.id],
                                    isFavorite = favoriteIds.contains(track.id),
                                    trackList = scopedRecent,
                                    onTrackClick = { onTrackClick(track, scopedRecent) },
                                    onToggleFavorite = { onToggleFavorite(track.id) },
                                    onDownloadClick = { onDownloadTrack(track) },
                                    onPlayNext = { onPlayNext(track) },
                                    onAddToQueue = { onAddToQueue(track) }
                                )
                            }
                        }
                    }
                }
            LibrarySubTab.NEWEST -> {
                val effectiveNewAlbums = (if (newestAlbums.isNotEmpty()) newestAlbums else albums).filter(::albumMatchesSource).take(12)
                val effectiveNewTracks = searchAndRank(
                    scopeSongs(if (newestTracks.isNotEmpty()) newestTracks else quickMixTracks.take(20)),
                    localSearchQuery
                ) { t ->
                    listOf(normalizeSearchText(t.title), normalizeSearchText(t.artist), normalizeSearchText(t.album))
                }

                LazyColumn(
                    state = newestListState,
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 80.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxSize().testTag("newly_added_list")
                ) {
                    // Hero Banner for Newly Added
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer
                            ),
                            modifier = Modifier.fillMaxWidth().widthIn(max = CardMaxWidth)
                        ) {
                            Column(modifier = Modifier.padding(20.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Filled.FiberNew,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }
                                    Column {
                                        Text(
                                            text = str("newly_added_title"),
                                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        Text(
                                            text = str("newly_added_subtitle"),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(16.dp))

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Button(
                                        onClick = {
                                            if (effectiveNewTracks.isNotEmpty()) onPlayAll(effectiveNewTracks)
                                        },
                                        shape = CircleShape,
                                        contentPadding = PaddingValues(0.dp),
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.Filled.PlayArrow, contentDescription = str("play_all"), modifier = Modifier.size(20.dp))
                                    }

                                    FilledTonalButton(
                                        onClick = {
                                            if (effectiveNewTracks.isNotEmpty()) onShuffleAll(effectiveNewTracks)
                                        },
                                        shape = CircleShape,
                                        contentPadding = PaddingValues(0.dp),
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.Filled.Shuffle, contentDescription = str("shuffle_all"), modifier = Modifier.size(20.dp))
                                    }
                                }
                            }
                        }
                    }

                    // Newly Added Albums Section
                    if (effectiveNewAlbums.isNotEmpty()) {
                        item {
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = str("newly_added_albums"),
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${effectiveNewAlbums.size} ${str("subtab_albums").lowercase()}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    effectiveNewAlbums.forEach { album ->
                                        Box(modifier = Modifier.width(150.dp)) {
                                            AlbumCard(
                                                album = album,
                                                onClick = { onSelectAlbum(album.id) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Removed Recently Played block from here since it's above the tabs now

                    // Newly Added Tracks Section
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = str("newly_added_tracks"),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${effectiveNewTracks.size} ${str("tracks_count")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    items(effectiveNewTracks, key = { it.id }) { track ->
                        TrackListItem(
                            track = track,
                            isPlaying = isPlaying,
                            isCurrentTrack = currentTrack?.id == track.id,
                            downloadStatus = downloadStatuses[track.id] ?: DownloadStatus.NOT_DOWNLOADED,
                            downloadProgress = downloadProgresses[track.id],
                            isFavorite = favoriteIds.contains(track.id),
                            trackList = effectiveNewTracks,
                            onTrackClick = { onTrackClick(track, effectiveNewTracks) },
                            onToggleFavorite = { onToggleFavorite(track.id) },
                            onDownloadClick = { onDownloadTrack(track) },
                            onPlayNext = { onPlayNext(track) },
                            onAddToQueue = { onAddToQueue(track) }
                        )
                    }
                }
            }

            LibrarySubTab.GENRES,
            LibrarySubTab.QUICK_MIX -> {
                val scopedQuickMix = searchAndRank(
                    scopeSongs(quickMixTracks + localTracks + combinedServerSearchState.songs.items),
                    localSearchQuery
                ) { t ->
                    listOf(normalizeSearchText(t.title), normalizeSearchText(t.artist), normalizeSearchText(t.album))
                }
                val localTrackIds = remember(localTracks) { localTracks.mapTo(mutableSetOf()) { it.id } }
                val isDark = LocalDsColors.current.isDark
                val quickMixListState = rememberLazyListState()
                LaunchedEffect(localSearchQuery, quickMixListState.firstVisibleItemIndex, quickMixListState.layoutInfo.totalItemsCount) {
                    val lastVisible = quickMixListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                    if (localSearchQuery.trim().length >= 2 && combinedServerSearchState.songs.hasMore && scopedQuickMix.isNotEmpty() && lastVisible >= scopedQuickMix.size - 8) {
                        onLoadMoreCombinedServerSongs()
                    }
                }
                LazyColumn(
                    state = quickMixListState,
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 80.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    // Sleek 2x2 Quick Actions / Discover Grid
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(modifier = Modifier.weight(1f)) {
                                    SleekFeatureCard(
                                        title = str("deck_liked"),
                                        subtitle = "${favoriteIds.size} ${str("deck_liked_sub")}",
                                        icon = Icons.Filled.Favorite,
                                        iconBgColor = if (isDark) SleekPillLikedBgDark else SleekPillLikedBg,
                                        iconColor = SleekPillLikedIcon,
                                        onClick = {
                                            if (favoriteTracks.isNotEmpty()) {
                                                onPlayAll(favoriteTracks)
                                            } else {
                                                val favTracks = scopedQuickMix.filter { favoriteIds.contains(it.id) }
                                                if (favTracks.isNotEmpty()) onPlayAll(favTracks) else onPlayAll(scopedQuickMix)
                                            }
                                        }
                                    )
                                }
                                Box(modifier = Modifier.weight(1f)) {
                                    SleekFeatureCard(
                                        title = str("smart_shuffle"),
                                        subtitle = str("smart_shuffle_desc"),
                                        icon = Icons.Filled.AutoAwesome,
                                        iconBgColor = if (isDark) SleekPillMixBgDark else SleekPillMixBg,
                                        iconColor = SleekPillMixIcon,
                                        onClick = {
                                            if (onSmartShuffle != null) {
                                                onSmartShuffle(null)
                                            } else {
                                                onShuffleAll(scopedQuickMix)
                                            }
                                        }
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(modifier = Modifier.weight(1f)) {
                                    SleekFeatureCard(
                                        title = str("deck_shuffle"),
                                        subtitle = str("deck_shuffle_sub"),
                                        icon = Icons.Filled.Shuffle,
                                        iconBgColor = if (isDark) SleekPillFlashbackBgDark else SleekPillFlashbackBg,
                                        iconColor = SleekPillFlashbackIcon,
                                        onClick = { onShuffleAll(scopedQuickMix) }
                                    )
                                }
                                Box(modifier = Modifier.weight(1f)) {
                                    SleekFeatureCard(
                                        title = str("subtab_albums"),
                                        subtitle = "$activeLocalFolderCount ${str("subtab_albums").lowercase()}",
                                        icon = Icons.Filled.Album,
                                        iconBgColor = if (isDark) SleekPillDiscoverBgDark else SleekPillDiscoverBg,
                                        iconColor = SleekPillDiscoverIcon,
                                        onClick = {
                                            localSubTab = LocalFilesSubTab.ALBUMS
                                            onSubTabSelected(LibrarySubTab.LIBRARIES)
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Quick Mix Track List Section Header
                    item {
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = str("subtab_quick_mix"),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = (-0.3).sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            FilledTonalButton(
                                onClick = { onPlayAll(scopedQuickMix) },
                                shape = RoundedCornerShape(20.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(str("btn_play_all"), style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }

                    // Track items
                    if (localSearchQuery.trim().length == 1) {
                        item {
                            Text(
                                str("server_search_minimum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                    items(scopedQuickMix, key = { it.id }) { track ->
                        Column {
                            Text(
                                str(if (track.id in localTrackIds) "source_local" else "source_server"),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 12.dp)
                            )
                            TrackListItem(
                                track = track,
                                isPlaying = isPlaying,
                                isCurrentTrack = currentTrack?.id == track.id,
                                downloadStatus = downloadStatuses[track.id] ?: DownloadStatus.NOT_DOWNLOADED,
                                downloadProgress = downloadProgresses[track.id],
                                isFavorite = favoriteIds.contains(track.id),
                                trackList = scopedQuickMix,
                                onTrackClick = { onTrackClick(track, scopedQuickMix) },
                                onToggleFavorite = { onToggleFavorite(track.id) },
                                onDownloadClick = { onDownloadTrack(track) },
                                onPlayNext = { onPlayNext(track) },
                                onAddToQueue = { onAddToQueue(track) }
                            )
                        }
                    }
                    if (combinedServerSearchState.songs.isLoadingMore) {
                        item { CircularProgressIndicator(Modifier.padding(16.dp)) }
                    }
                    if (combinedServerSearchState.songs.error != null) {
                        item {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                                Text(combinedServerSearchState.songs.error.orEmpty(), color = MaterialTheme.colorScheme.error)
                                TextButton(onClick = onLoadMoreCombinedServerSongs) { Text(str("connection_retry")) }
                            }
                        }
                    }
                }
            }
        }
    }
    }

    // Folder Switcher Dialog
        if (showFolderSwitcherDialog) {
            AlertDialog(
                onDismissRequest = { showFolderSwitcherDialog = false },
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.FolderSpecial,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = str("switch_library_prompt"),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                },
                text = {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = str("server_libraries_desc"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        // All Libraries option
                        val isAllSelectedInDialog = selectedMusicFolderIds.isEmpty() || (musicFolders.isNotEmpty() && selectedMusicFolderIds.size >= musicFolders.size)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isAllSelectedInDialog) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            onClick = {
                                onSelectAllMusicFolders()
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AllInclusive,
                                        contentDescription = null,
                                        tint = if (isAllSelectedInDialog) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = str("all_libraries_title"),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (isAllSelectedInDialog) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Checkbox(
                                    checked = isAllSelectedInDialog,
                                    onCheckedChange = { onSelectAllMusicFolders() }
                                )
                            }
                        }

                        // Specific Music Folders
                        musicFolders.forEach { folder ->
                            val isChecked = !isAllSelectedInDialog && selectedMusicFolderIds.contains(folder.id)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isChecked) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                onClick = {
                                    onSelectMusicFolder(folder.id)
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Folder,
                                            contentDescription = null,
                                            tint = if (isChecked) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Column {
                                            Text(
                                                text = folder.name,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                                color = if (isChecked) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "ID: ${folder.id}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isChecked) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f) else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Checkbox(
                                        checked = isChecked,
                                        onCheckedChange = { onToggleMusicFolder(folder.id) }
                                    )
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showFolderSwitcherDialog = false }) {
                        Text("Close")
                    }
                }
            )
        }

        // Animated Sidebar Drawer for Libraries on HomeScreen has been moved to NaviromApp
    }
}

@Composable
fun AlbumDetailView(
    album: NaviromAlbum?,
    tracks: List<NaviromTrack>,
    currentTrack: NaviromTrack?,
    isPlaying: Boolean,
    downloadStatuses: Map<String, DownloadStatus>,
    downloadProgresses: Map<String, Float>,
    favoriteIds: List<String>,
    appLanguage: AppLanguage,
    onBack: () -> Unit,
    onTrackClick: (NaviromTrack) -> Unit,
    onPlayAll: () -> Unit,
    onShuffleAll: () -> Unit,
    onSmartShuffle: (() -> Unit)? = null,
    onPlayTracksNext: (() -> Unit)? = null,
    onAddTracksToQueue: (() -> Unit)? = null,
    onDownloadAlbum: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onDownloadTrack: (NaviromTrack) -> Unit,
    onPlayNext: (NaviromTrack) -> Unit,
    onAddToQueue: (NaviromTrack) -> Unit,
    modifier: Modifier = Modifier
) {
    fun str(key: String): String = NaviromStrings.get(key, appLanguage)
    val haptics = rememberNaviromHaptics()
    BackHandler(enabled = true) { onBack() }

    val totalSeconds = remember(tracks) { tracks.sumOf { it.durationSeconds } }
    val totalDurationFormatted = remember(totalSeconds) {
        val min = totalSeconds / 60
        val sec = totalSeconds % 60
        "${min}m ${sec}s"
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                var dragX = 0f
                var dragY = 0f
                detectDragGestures(
                    onDragStart = { dragX = 0f; dragY = 0f },
                    onDrag = { change, dragAmount ->
                        dragX += dragAmount.x
                        dragY += dragAmount.y
                    },
                    onDragEnd = {
                        if (dragX > 75f && kotlin.math.abs(dragX) > kotlin.math.abs(dragY) * 1.2f) {
                            haptics.toggle()
                            onBack()
                        }
                    }
                )
            }
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("album_detail_view")
        ) {
        // Back Button & Top Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("album_back_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.ArrowBack,
                        contentDescription = NaviromStrings.get("cd_back", appLanguage),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = album?.name ?: str("subtab_albums"),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Album Header Card
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SongAlbumCover(
                    coverArtUrl = album?.coverArtUrl,
                    contentDescription = album?.name,
                    isAlbum = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.size(110.dp)
                )

                Spacer(modifier = Modifier.width(16.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = album?.name ?: "Album",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = album?.artist ?: "Artist",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${tracks.size} Songs • $totalDurationFormatted" + (if (album?.year != null) " • ${album.year}" else ""),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Action Buttons Row (Play, Shuffle, Download)
        item {
            ActionButtonGroup {
                DualAudioPlayButton(
                    text = str("btn_play_all"),
                    icon = Icons.Filled.PlayArrow,
                    onClickPlayer1 = onPlayAll,
                    tracks = tracks,
                    testTag = "album_play_all"
                )

                DualAudioPlayButton(
                    text = str("btn_shuffle"),
                    icon = Icons.Filled.Shuffle,
                    onClickPlayer1 = onShuffleAll,
                    tracks = remember(tracks) { tracks.shuffled() },
                    isTonal = true,
                    testTag = "album_shuffle_all"
                )

                DualAudioPlayButton(
                    text = str("smart_shuffle"),
                    icon = Icons.Filled.AutoAwesome,
                    onClickPlayer1 = {
                        if (onSmartShuffle != null) {
                            onSmartShuffle()
                        } else {
                            onShuffleAll()
                        }
                    },
                    tracks = tracks,
                    isTonal = true,
                    testTag = "album_smart_shuffle_all"
                )

                FilledTonalButton(
                    onClick = {
                        haptics.click()
                        onPlayTracksNext?.invoke()
                    },
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier.testTag("album_play_next_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = str("btn_play_next"), modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(str("btn_play_next"))
                }

                FilledTonalButton(
                    onClick = {
                        haptics.click()
                        onAddTracksToQueue?.invoke()
                    },
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier.testTag("album_add_to_queue_btn")
                ) {
                    Icon(Icons.Filled.QueueMusic, contentDescription = str("btn_add_to_queue"), modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(str("btn_add_to_queue"))
                }

                OutlinedButton(
                    onClick = onDownloadAlbum,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier.testTag("album_download_btn")
                ) {
                    Icon(Icons.Filled.Download, contentDescription = str("btn_download"), modifier = Modifier.size(20.dp))
                }
            }
        }

        // Tracklist
        items(tracks, key = { it.id }) { track ->
            val index = tracks.indexOf(track) + 1
            TrackListItem(
                track = track,
                isPlaying = isPlaying,
                isCurrentTrack = currentTrack?.id == track.id,
                downloadStatus = downloadStatuses[track.id] ?: DownloadStatus.NOT_DOWNLOADED,
                downloadProgress = downloadProgresses[track.id],
                isFavorite = favoriteIds.contains(track.id),
                showCoverArt = false,
                trackIndex = index,
                trackList = tracks,
                onTrackClick = { onTrackClick(track) },
                onToggleFavorite = { onToggleFavorite(track.id) },
                onDownloadClick = { onDownloadTrack(track) },
                onPlayNext = { onPlayNext(track) },
                onAddToQueue = { onAddToQueue(track) },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
            )
        }
    }
    }
}

@Composable
private fun CombinedLibrarySearchContent(
    query: String,
    appLanguage: AppLanguage,
    localTracks: List<NaviromTrack>,
    serverState: ServerLibraryBrowseState,
    currentTrack: NaviromTrack?,
    isPlaying: Boolean,
    downloadStatuses: Map<String, DownloadStatus>,
    downloadProgresses: Map<String, Float>,
    favoriteIds: List<String>,
    miniPlayerVisible: Boolean,
    onLoadMore: () -> Unit,
    onTrackClick: (NaviromTrack, List<NaviromTrack>) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onDownloadTrack: (NaviromTrack) -> Unit,
    onPlayNext: (NaviromTrack) -> Unit,
    onAddToQueue: (NaviromTrack) -> Unit
) {
    val localMatches = remember(localTracks, query) {
        searchAndRank(localTracks, query) { track ->
            listOf(normalizeSearchText(track.title), normalizeSearchText(track.artist), normalizeSearchText(track.album))
        }
    }
    val tracks = remember(localMatches, serverState.songs.items) {
        (localMatches + serverState.songs.items).distinctBy { it.id }
    }
    val localIds = remember(localMatches) { localMatches.mapTo(mutableSetOf()) { it.id } }
    val listState = rememberLazyListState()
    LaunchedEffect(query, listState.firstVisibleItemIndex, listState.layoutInfo.totalItemsCount) {
        val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
        if (serverState.songs.hasMore && tracks.isNotEmpty() && lastVisible >= tracks.size - 8) onLoadMore()
    }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = if (miniPlayerVisible) 112.dp else 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (query.trim().length in 1 until 2) item {
            Text(NaviromStrings.get("server_search_minimum", appLanguage), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(tracks, key = { "combined_${it.id}" }) { track ->
            Column {
                Text(
                    if (track.id in localIds) "Local file" else "Server",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 12.dp, top = 2.dp)
                )
                TrackListItem(
                    track = track,
                    isPlaying = isPlaying && currentTrack?.id == track.id,
                    isCurrentTrack = currentTrack?.id == track.id,
                    downloadStatus = downloadStatuses[track.id] ?: DownloadStatus.NOT_DOWNLOADED,
                    downloadProgress = downloadProgresses[track.id],
                    isFavorite = track.id in favoriteIds,
                    onTrackClick = { onTrackClick(track, tracks) },
                    onToggleFavorite = { onToggleFavorite(track.id) },
                    onDownloadClick = { onDownloadTrack(track) },
                    onPlayNext = { onPlayNext(track) },
                    onAddToQueue = { onAddToQueue(track) },
                    trackList = tracks
                )
            }
        }
        if (serverState.songs.isLoading && tracks.isEmpty()) item {
            CircularProgressIndicator(Modifier.padding(24.dp))
        }
        if (serverState.songs.error != null) item {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(serverState.songs.error.orEmpty(), color = MaterialTheme.colorScheme.error)
                TextButton(onClick = onLoadMore) { Text(NaviromStrings.get("connection_retry", appLanguage)) }
            }
        }
        if (!serverState.songs.isLoading && tracks.isEmpty() && query.trim().length >= 2) item {
            Text(NaviromStrings.get("search_no_results_generic", appLanguage), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (serverState.songs.isLoadingMore) item { CircularProgressIndicator(Modifier.padding(16.dp)) }
    }
}

@Composable
private fun GreetingHeader(
    profileName: String,
    appLanguage: AppLanguage,
    showSortButton: Boolean = false,
    sortOptions: List<LocalSortOrder> = emptyList(),
    selectedSortOrder: LocalSortOrder = LocalSortOrder.NAME_ASC,
    onSortSelected: (LocalSortOrder) -> Unit = {},
    showSearchButton: Boolean = false,
    searchQuery: String = "",
    onSearchQueryChange: (String) -> Unit = {},
    isSearchExpanded: Boolean = false,
    onSearchExpandedChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    fun str(key: String): String = NaviromStrings.get(key, appLanguage)
    var isSortMenuExpanded by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    var searchHadFocus by remember { mutableStateOf(false) }

    val currentHour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    val greetingKey = when (currentHour) {
        in 5..11 -> "greeting_morning"
        in 12..17 -> "greeting_afternoon"
        in 18..22 -> "greeting_evening"
        else -> "greeting_night"
    }

    val greetingPrefix = str(greetingKey)
    val displayName = if (profileName.isNotBlank()) profileName.trim() else str("profile_default_name")
    val greetingText = "$greetingPrefix, $displayName"
    val isSearchActive = searchQuery.isNotBlank()

    LaunchedEffect(isSearchExpanded) {
        if (isSearchExpanded) {
            searchHadFocus = false
            focusRequester.requestFocus()
        }
    }

    // Collapse when leaving Local Files so the greeting returns.
    LaunchedEffect(showSearchButton) {
        if (!showSearchButton) {
            onSearchExpandedChange(false)
            searchHadFocus = false
            focusManager.clearFocus()
        }
    }

    Surface(
        color = Color.Transparent,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .testTag("library_greeting_header")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            if (isSearchExpanded && showSearchButton) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = {
                        Text(str("local_files_search_hint"), style = MaterialTheme.typography.bodyMedium)
                    },
                    leadingIcon = {
                        Icon(Icons.Filled.Search, contentDescription = str("local_files_search_hint"))
                    },
                    trailingIcon = {
                        IconButton(
                            onClick = {
                                if (searchQuery.isNotEmpty()) {
                                    onSearchQueryChange("")
                                } else {
                                    onSearchExpandedChange(false)
                                    focusManager.clearFocus()
                                }
                            }
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = str("exit_dialog_cancel"))
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                        .heightIn(min = 48.dp)
                        .focusRequester(focusRequester)
                        .onFocusChanged { state ->
                            if (state.isFocused) {
                                searchHadFocus = true
                            } else if (searchHadFocus) {
                                onSearchExpandedChange(false)
                                searchHadFocus = false
                            }
                        }
                        .testTag("local_files_search_field")
                )
            } else {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = greetingText,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontFamily = PoppinsFamily,
                            fontWeight = FontWeight.Normal,
                            letterSpacing = 0.5.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = str("greeting_subtitle"),
                        style = MaterialTheme.typography.bodySmall.copy(letterSpacing = 0.4.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showSearchButton && !isSearchExpanded) {
                    Surface(
                        shape = androidx.compose.foundation.shape.CircleShape,
                        color = if (isSearchActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (isSearchActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        onClick = { onSearchExpandedChange(true) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("greeting_search_toggle")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = str("local_files_search_hint"),
                                tint = if (isSearchActive) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                if (showSortButton) {
                    Box {
                        Surface(
                            shape = androidx.compose.foundation.shape.CircleShape,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant
                            ),
                            onClick = { isSortMenuExpanded = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("greeting_sort_toggle")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Sort,
                                    contentDescription = str("sort_control"),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        DropdownMenu(
                            expanded = isSortMenuExpanded,
                            onDismissRequest = { isSortMenuExpanded = false }
                        ) {
                            sortOptions.forEach { order ->
                                DropdownMenuItem(
                                    text = { Text(str(order.labelKey)) },
                                    onClick = {
                                        onSortSelected(order)
                                        isSortMenuExpanded = false
                                    },
                                    trailingIcon = {
                                        if (order == selectedSortOrder) {
                                            Icon(
                                                imageVector = Icons.Filled.Check,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    },
                                    modifier = Modifier.testTag("sort_option_${order.name.lowercase()}")
                                )
                            }
                        }
                    }
                }

            }
        }
    }
}

@Composable
internal fun EditorialSubTabItem(
    title: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Column(
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 6.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.Start
    ) {
        Text(
            text = title,
            style = if (isSelected) {
                MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.3.sp
                )
            } else {
                MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.Normal,
                    letterSpacing = 0.2.sp
                )
            },
            color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .height(1.5.dp)
                .width(28.dp)
                .background(if (isSelected) MaterialTheme.colorScheme.onSurface else Color.Transparent)
        )
    }
}

/** Bottom action bar shown while long-press multi-select is active in Albums or Songs. */
@Composable
internal fun SelectionActionBar(
    count: Int,
    allSelected: Boolean,
    onCancel: () -> Unit,
    onSelectAll: () -> Unit,
    onAdd: () -> Unit,
    str: (String) -> String,
    miniPlayerVisible: Boolean = false,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            // The persistent mini-player is drawn on top of the library content, so
            // lift the action bar clear of it instead of hiding it underneath.
            .then(if (miniPlayerVisible) Modifier.padding(bottom = 84.dp) else Modifier),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shadowElevation = 8.dp,
        tonalElevation = 3.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onCancel) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = str("exit_dialog_cancel")
                )
            }
            Text(
                text = String.format(str("selection_count"), count),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp)
            )
            IconButton(onClick = onSelectAll, enabled = !allSelected) {
                Icon(
                    imageVector = Icons.Filled.SelectAll,
                    contentDescription = str("select_all_libraries"),
                    tint = if (allSelected) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f) else MaterialTheme.colorScheme.primary
                )
            }
            Button(
                onClick = onAdd,
                enabled = count > 0,
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 14.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.PlaylistAdd,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(str("add_to_queue"))
            }
        }
    }
}
