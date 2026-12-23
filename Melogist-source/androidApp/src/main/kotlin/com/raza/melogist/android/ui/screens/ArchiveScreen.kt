/*
 * Melogist (C) 2026 — Internet Archive (archive.org) source
 * Licensed under GPL-3.0
 */

package com.raza.melogist.android.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.raza.melogist.android.playback.LocalPlayerConnection
import com.raza.melogist.android.ui.screens.settings.SettingsSubScreen
import com.raza.melogist.shared.api.archive.ArchiveAlbum
import com.raza.melogist.shared.api.archive.ArchiveTrack
import com.raza.melogist.shared.api.archive.InternetArchiveClient
import com.raza.melogist.shared.generated.resources.Res
import com.raza.melogist.shared.generated.resources.archive_empty
import com.raza.melogist.shared.generated.resources.archive_error
import com.raza.melogist.shared.generated.resources.archive_loading
import com.raza.melogist.shared.generated.resources.archive_no_audio
import com.raza.melogist.shared.generated.resources.archive_no_results
import com.raza.melogist.shared.generated.resources.archive_play_all
import com.raza.melogist.shared.generated.resources.archive_search_action
import com.raza.melogist.shared.generated.resources.archive_search_hint
import com.raza.melogist.shared.generated.resources.archive_subtitle
import com.raza.melogist.shared.generated.resources.archive_title
import com.raza.melogist.shared.generated.resources.archive_tracks
import com.raza.melogist.shared.ui.components.images.AsyncImage
import com.raza.melogist.shared.ui.icons.MelogistIcons
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/**
 * Free audio from archive.org: search items, list their audio files and play them through the
 * normal player. Archive song ids are prefixed so the stream resolver returns a direct URL.
 */
@Composable
fun ArchiveScreen(onNavigateBack: () -> Unit) {
    val playerConnection = LocalPlayerConnection.current
    val scope = rememberCoroutineScope()

    var query by remember { mutableStateOf("") }
    var albums by remember { mutableStateOf<List<ArchiveAlbum>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var searched by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }

    var openAlbum by remember { mutableStateOf<ArchiveAlbum?>(null) }
    var tracks by remember { mutableStateOf<List<ArchiveTrack>>(emptyList()) }
    var tracksLoading by remember { mutableStateOf(false) }
    var tracksFailed by remember { mutableStateOf(false) }

    fun runSearch() {
        val term = query.trim()
        if (term.isEmpty() || searching) return
        searching = true
        searched = true
        failed = false
        openAlbum = null
        scope.launch {
            val result = runCatching { InternetArchiveClient.search(term) }
            albums = result.getOrDefault(emptyList())
            failed = result.isFailure
            searching = false
        }
    }

    fun openTracks(album: ArchiveAlbum) {
        openAlbum = album
        tracks = emptyList()
        tracksLoading = true
        tracksFailed = false
        scope.launch {
            val result = runCatching { InternetArchiveClient.tracks(album.identifier) }
            tracks = result.getOrDefault(emptyList())
            tracksFailed = result.isFailure
            tracksLoading = false
        }
    }

    fun play(list: List<ArchiveTrack>, index: Int) {
        if (list.isEmpty()) return
        val songs = list.map { it.song }
        playerConnection?.playQueue(
            songs,
            index.coerceIn(0, songs.lastIndex),
            openAlbum?.title,
            finite = true,
            songsOnly = true,
        )
    }

    SettingsSubScreen(
        title = stringResource(Res.string.archive_title),
        onNavigateBack = onNavigateBack,
        contentScrollable = false,
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    placeholder = { Text(stringResource(Res.string.archive_search_hint)) },
                    leadingIcon = { Icon(MelogistIcons.Outlined.Search, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { runSearch() }),
                    shape = RoundedCornerShape(16.dp),
                )
                Button(onClick = { runSearch() }, enabled = !searching && query.isNotBlank()) {
                    Text(stringResource(Res.string.archive_search_action))
                }
            }

            Text(
                text = stringResource(Res.string.archive_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 8.dp),
            )

            val selected = openAlbum
            if (selected == null) {
                when {
                    searching -> ArchiveProgress(stringResource(Res.string.archive_loading))
                    failed -> ArchiveMessage(stringResource(Res.string.archive_error))
                    searched && albums.isEmpty() -> ArchiveMessage(stringResource(Res.string.archive_no_results))
                    albums.isEmpty() -> ArchiveMessage(stringResource(Res.string.archive_empty))
                    else ->
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            items(albums, key = { it.identifier }) { album ->
                                ArchiveAlbumRow(album = album, onClick = { openTracks(album) })
                            }
                        }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AsyncImage(
                        url = selected.coverUrl,
                        modifier = Modifier.size(64.dp).clip(RoundedCornerShape(12.dp)),
                        shape = RoundedCornerShape(12.dp),
                        contentDescription = null,
                    )
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = selected.title,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = listOfNotNull(selected.creator.takeIf { it.isNotBlank() }, selected.year).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (tracks.isNotEmpty()) {
                    Button(
                        onClick = { play(tracks, 0) },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Icon(MelogistIcons.Outlined.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(Res.string.archive_play_all))
                    }
                    Text(
                        text = "${stringResource(Res.string.archive_tracks)} · ${tracks.size}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    )
                }

                when {
                    tracksLoading -> ArchiveProgress(stringResource(Res.string.archive_loading))
                    tracksFailed -> ArchiveMessage(stringResource(Res.string.archive_error))
                    tracks.isEmpty() -> ArchiveMessage(stringResource(Res.string.archive_no_audio))
                    else ->
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            items(tracks, key = { it.song.id }) { track ->
                                val index = tracks.indexOf(track)
                                ArchiveTrackRow(
                                    track = track,
                                    onClick = { play(tracks, index) },
                                )
                            }
                        }
                }
            }
        }
    }
}

@Composable
private fun ArchiveAlbumRow(album: ArchiveAlbum, onClick: () -> Unit) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClick = onClick)
                .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AsyncImage(
            url = album.coverUrl,
            modifier = Modifier.size(56.dp).clip(RoundedCornerShape(10.dp)),
            shape = RoundedCornerShape(10.dp),
            contentDescription = null,
        )
        Column(Modifier.weight(1f)) {
            Text(
                text = album.title,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = listOfNotNull(album.creator.takeIf { it.isNotBlank() }, album.year).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = MelogistIcons.Outlined.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ArchiveTrackRow(track: ArchiveTrack, onClick: () -> Unit) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = MelogistIcons.Outlined.MusicNote,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp),
        )
        Column(Modifier.weight(1f)) {
            Text(
                text = track.song.title,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = track.song.artists.joinToString { it.name },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        track.song.duration?.let { seconds ->
            Text(
                text = formatArchiveDuration(seconds),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ArchiveProgress(label: String) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CircularProgressIndicator()
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ArchiveMessage(message: String) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun formatArchiveDuration(seconds: Long): String {
    val total = seconds.coerceAtLeast(0L)
    val hours = total / 3600
    val minutes = (total % 3600) / 60
    val secs = total % 60
    return if (hours > 0) {
        "$hours:${minutes.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}"
    } else {
        "$minutes:${secs.toString().padStart(2, '0')}"
    }
}
