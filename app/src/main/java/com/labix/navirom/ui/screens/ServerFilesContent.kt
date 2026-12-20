package com.labix.navirom.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.labix.navirom.data.api.PagedListState
import com.labix.navirom.data.api.ServerAlbumSort
import com.labix.navirom.data.api.ServerLibraryBrowseState
import com.labix.navirom.data.api.ServerLibraryCategory
import com.labix.navirom.data.model.DownloadStatus
import com.labix.navirom.data.model.NaviromAlbum
import com.labix.navirom.data.model.NaviromArtist
import com.labix.navirom.data.model.NaviromTrack
import com.labix.navirom.ui.AppLanguage
import com.labix.navirom.ui.NaviromStrings
import com.labix.navirom.ui.components.TrackListItem
import com.labix.navirom.ui.components.SongAlbumCover

@Composable
fun ServerFilesContent(
    state: ServerLibraryBrowseState,
    appLanguage: AppLanguage,
    currentTrack: NaviromTrack?,
    isPlaying: Boolean,
    downloadStatuses: Map<String, DownloadStatus>,
    downloadProgresses: Map<String, Float>,
    favoriteIds: List<String>,
    miniPlayerVisible: Boolean,
    allowGlobalAlbumSort: Boolean,
    onOpen: (ServerLibraryCategory, String, ServerAlbumSort) -> Unit,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
    onTrackClick: (NaviromTrack, List<NaviromTrack>) -> Unit,
    onSelectAlbum: (String) -> Unit,
    onSelectArtist: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onDownloadTrack: (NaviromTrack) -> Unit,
    onPlayNext: (NaviromTrack) -> Unit,
    onAddToQueue: (NaviromTrack) -> Unit,
    onAddAlbumsToQueue: ((List<String>, (Int) -> Unit) -> Unit)?,
    onAddArtistsToQueue: ((List<String>, (Int) -> Unit) -> Unit)?,
    modifier: Modifier = Modifier
) {
    fun str(key: String) = NaviromStrings.get(key, appLanguage)
    var query by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()
    LaunchedEffect(state.category, state.query) {
        if (state.query != query.trim()) query = state.query
    }
    LaunchedEffect(state.category, state.query) { listState.scrollToItem(0) }
    LaunchedEffect(state.category, state.query, listState.firstVisibleItemIndex, listState.layoutInfo.totalItemsCount) {
        val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
        if (state.currentListSize() > 0 && lastVisible >= state.currentListSize() - 8) onLoadMore()
    }
    Column(modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it; onOpen(state.category, it, state.albumSort) },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            singleLine = true,
            label = { Text(str("search_hint")) }
        )
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(ServerLibraryCategory.SONGS, ServerLibraryCategory.ALBUMS, ServerLibraryCategory.ARTISTS).forEach { category ->
                val selected = state.category == category
                val label = when (category) {
                    ServerLibraryCategory.SONGS -> str("subtab_songs")
                    ServerLibraryCategory.ALBUMS -> str("subtab_albums")
                    ServerLibraryCategory.ARTISTS -> str("subtab_artists")
                }
                if (selected) Button(onClick = { onOpen(category, query, state.albumSort) }) { Text(label) }
                else OutlinedButton(onClick = { onOpen(category, query, state.albumSort) }) { Text(label) }
            }
        }
        if (allowGlobalAlbumSort && state.category == ServerLibraryCategory.ALBUMS && query.isBlank()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.End) {
                OutlinedButton(onClick = {
                    val next = if (state.albumSort == ServerAlbumSort.NAME) ServerAlbumSort.ARTIST else ServerAlbumSort.NAME
                    onOpen(state.category, query, next)
                }) {
                    Text(str(if (state.albumSort == ServerAlbumSort.NAME) "server_sort_name" else "server_sort_artist"))
                }
            }
        }
        if (query.isNotBlank() && query.trim().length < 2) {
            Text(str("server_search_minimum"), Modifier.padding(horizontal = 20.dp, vertical = 8.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val tracks = state.songs.items
        val list = state.currentPage()
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = if (miniPlayerVisible) 112.dp else 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when (state.category) {
                ServerLibraryCategory.SONGS -> items(state.songs.items, key = { it.id }) { track ->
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
                ServerLibraryCategory.ALBUMS -> items(state.albums.items, key = { it.id }) { album ->
                    ServerEntityRow(
                        title = album.name,
                        subtitle = album.artist,
                        coverUrl = album.coverArtUrl,
                        contentDescription = album.name,
                        isAlbum = true,
                        language = appLanguage,
                        onClick = { onSelectAlbum(album.id) },
                        onQueue = { onAddAlbumsToQueue?.invoke(listOf(album.id)) {} }
                    )
                }
                ServerLibraryCategory.ARTISTS -> items(state.artists.items, key = { it.id }) { artist ->
                    ServerEntityRow(
                        title = artist.name,
                        subtitle = "${artist.albumCount} ${str("subtab_albums").lowercase()}",
                        coverUrl = artist.coverArtUrl,
                        contentDescription = artist.name,
                        isAlbum = false,
                        language = appLanguage,
                        onClick = { onSelectArtist(artist.id) },
                        onQueue = { onAddArtistsToQueue?.invoke(listOf(artist.id)) {} }
                    )
                }
            }
            if (list.isLoading && list.items.isEmpty()) item { CircularProgressIndicator(Modifier.padding(24.dp).align(Alignment.CenterHorizontally)) }
            if (list.error != null) item {
                Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(list.error, color = MaterialTheme.colorScheme.error)
                    OutlinedButton(onClick = onRetry) { Text(str("connection_retry")) }
                }
            }
            if (!list.isLoading && list.error == null && list.items.isEmpty() && !(query.isNotBlank() && query.trim().length < 2)) {
                item { Text(str(if (query.isBlank()) "server_library_empty" else "search_no_results_generic"), Modifier.fillMaxWidth().padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            if (list.isLoadingMore) item { CircularProgressIndicator(Modifier.padding(16.dp).align(Alignment.CenterHorizontally)) }
            if (list.items.isNotEmpty() && !list.hasMore && !list.isLoadingMore) item { Spacer(Modifier.height(4.dp)) }
        }
    }
}

private fun ServerLibraryBrowseState.currentListSize() = currentPage().items.size

private fun ServerLibraryBrowseState.currentPage(): PagedListState<out Any> = when (category) {
    ServerLibraryCategory.SONGS -> songs
    ServerLibraryCategory.ALBUMS -> albums
    ServerLibraryCategory.ARTISTS -> artists
}

@Composable
private fun ServerEntityRow(
    title: String,
    subtitle: String,
    coverUrl: String,
    contentDescription: String,
    isAlbum: Boolean,
    language: AppLanguage,
    onClick: () -> Unit,
    onQueue: () -> Unit
) {
    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            SongAlbumCover(
                coverArtUrl = coverUrl,
                contentDescription = contentDescription,
                isAlbum = isAlbum,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.size(56.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            OutlinedButton(onClick = onQueue) { Text(NaviromStrings.get("server_queue", language)) }
        }
    }
}
