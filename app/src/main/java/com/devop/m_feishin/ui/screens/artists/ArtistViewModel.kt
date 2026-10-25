package com.devop.m_feishin.ui.screens.artists

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devop.m_feishin.data.api.controller.ApiController
import com.devop.m_feishin.domain.model.*
import dagger.hilt.android.lifecycle.HiltViewModel
import android.util.Log
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ArtistListUiState(
    val artists: List<AlbumArtist> = emptyList(),
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val error: String? = null,
    val totalCount: Int? = null,
    val searchTerm: String = "",
    val isAlbumArtist: Boolean = true,
)

data class ArtistDetailUiState(
    val artistId: String? = null,
    val artist: AlbumArtist? = null,
    val albums: List<Album> = emptyList(),
    val topSongs: List<Song> = emptyList(),
    val allSongs: List<Song> = emptyList(),
    /** Artist header; sections below load independently and fill in as they arrive. */
    val isLoading: Boolean = false,
    val isLoadingAlbums: Boolean = false,
    val isLoadingTopSongs: Boolean = false,
    val isLoadingAllSongs: Boolean = false,
    val error: String? = null,
)

@HiltViewModel
class ArtistViewModel @Inject constructor(
    private val apiController: ApiController,
) : ViewModel() {

    private val _listState = MutableStateFlow(ArtistListUiState(isLoading = true))
    val listState: StateFlow<ArtistListUiState> = _listState.asStateFlow()

    private val _detailState = MutableStateFlow(ArtistDetailUiState())
    val detailState: StateFlow<ArtistDetailUiState> = _detailState.asStateFlow()

    private var currentPage = 0
    private val pageSize = 50
    private var listInitialized = false
    private var detailJob: Job? = null

    // Load once per back-stack entry so returning to the screen keeps its content and scroll;
    // pull-to-refresh / retry call the load functions directly.
    fun initList(isAlbumArtist: Boolean) {
        if (listInitialized && _listState.value.error == null) return
        listInitialized = true
        _listState.update { it.copy(isAlbumArtist = isAlbumArtist, isLoading = true) }
        loadArtists()
    }

    fun loadArtists(reset: Boolean = true) {
        if (reset) {
            currentPage = 0
            _listState.update { it.copy(isLoading = true, error = null) }
        } else {
            _listState.update { it.copy(isLoadingMore = true) }
        }
        viewModelScope.launch {
            runCatching {
                val state = _listState.value
                val response = if (state.isAlbumArtist) {
                    apiController.getRepository().getAlbumArtistList(
                        AlbumArtistListQuery(limit = pageSize, startIndex = currentPage * pageSize,
                            searchTerm = state.searchTerm.ifEmpty { null })
                    )
                } else {
                    apiController.getRepository().getArtistList(
                        ArtistListQuery(limit = pageSize, startIndex = currentPage * pageSize,
                            searchTerm = state.searchTerm.ifEmpty { null })
                    )
                }
                val artists = if (reset) response.items else _listState.value.artists + response.items
                _listState.update { it.copy(artists = artists, isLoading = false, isLoadingMore = false, totalCount = response.totalRecordCount) }
                currentPage++
            }.onFailure { e ->
                _listState.update { it.copy(isLoading = false, isLoadingMore = false, error = e.message) }
            }
        }
    }

    fun loadMore() {
        if (_listState.value.isLoadingMore) return
        val total = _listState.value.totalCount
        if (total != null && _listState.value.artists.size >= total) return
        loadArtists(reset = false)
    }

    fun setSearchTerm(term: String) {
        _listState.update { it.copy(searchTerm = term) }
        loadArtists()
    }

    fun ensureArtistDetail(id: String) {
        val state = _detailState.value
        if (state.artistId == id && state.error == null) return
        loadArtistDetail(id)
    }

    fun loadArtistDetail(id: String) {
        detailJob?.cancel()
        _detailState.value = ArtistDetailUiState(
            artistId = id,
            isLoading = true,
            isLoadingAlbums = true,
            isLoadingTopSongs = true,
            isLoadingAllSongs = true,
        )
        detailJob = viewModelScope.launch {
            val repo = runCatching { apiController.getRepository() }.getOrElse { e ->
                _detailState.update { it.copy(isLoading = false, error = e.message) }
                return@launch
            }
            // Albums and songs don't depend on the artist detail, so fetch everything in parallel
            // instead of making the whole screen wait for the slowest request.
            launch {
                val albums = runCatching {
                    repo.getAlbumList(AlbumListQuery(
                        sortBy = AlbumListSort.RELEASE_DATE,
                        sortOrder = SortOrder.DESC,
                        limit = 200,
                        startIndex = 0,
                        artistIds = listOf(id),
                    )).items
                }.onFailure { Log.w(TAG, "artist albums failed", it) }.getOrDefault(emptyList())
                _detailState.update { it.copy(albums = albums, isLoadingAlbums = false) }
            }
            launch {
                val songs = runCatching {
                    repo.getSongList(SongListQuery(
                        sortBy = SongListSort.ALBUM,
                        sortOrder = SortOrder.ASC,
                        limit = 1000,
                        startIndex = 0,
                        albumArtistIds = listOf(id),
                    )).items
                }.onFailure { Log.w(TAG, "artist songs failed", it) }.getOrDefault(emptyList())
                _detailState.update { it.copy(allSongs = songs, isLoadingAllSongs = false) }
            }
            val artist = runCatching { repo.getAlbumArtistDetail(id) }.getOrElse { e ->
                _detailState.update { it.copy(isLoading = false, isLoadingTopSongs = false, error = e.message) }
                return@launch
            }
            _detailState.update { it.copy(artist = artist, isLoading = false) }
            val topSongs = runCatching { repo.getAlbumArtistTopSongs(id, artist.name, 20) }
                .onFailure { Log.w(TAG, "artist top songs failed", it) }.getOrDefault(emptyList())
            _detailState.update { it.copy(topSongs = topSongs, isLoadingTopSongs = false) }
        }
    }

    fun loadAlbumSongs(albumId: String, onResult: (List<Song>) -> Unit) {
        viewModelScope.launch {
            runCatching { apiController.getRepository().getAlbumDetail(albumId).songs.orEmpty() }
                .onSuccess(onResult)
                .onFailure { Log.w(TAG, "album songs failed", it) }
        }
    }

    fun toggleAlbumFavorite(album: Album) {
        viewModelScope.launch {
            runCatching {
                val repo = apiController.getRepository()
                if (album.userFavorite) repo.deleteFavorite(listOf(album.id), LibraryItem.ALBUM)
                else repo.createFavorite(listOf(album.id), LibraryItem.ALBUM)
            }.onSuccess {
                _detailState.update { state ->
                    state.copy(albums = state.albums.map {
                        if (it.id == album.id) it.copy(userFavorite = !album.userFavorite) else it
                    })
                }
            }
        }
    }

    fun loadTopSongsForArtist(artist: AlbumArtist, onResult: (Result<List<Song>>) -> Unit) {
        viewModelScope.launch {
            val result = runCatching {
                apiController.getRepository().getAlbumArtistTopSongs(artist.id, artist.name, 50)
            }
            onResult(result)
        }
    }
}

private const val TAG = "M-ArtistViewModel"
