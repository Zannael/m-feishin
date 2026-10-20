package com.devop.m_feishin.ui.screens.artists

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devop.m_feishin.data.api.controller.ApiController
import com.devop.m_feishin.domain.model.*
import dagger.hilt.android.lifecycle.HiltViewModel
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
    val artist: AlbumArtist? = null,
    val albums: List<Album> = emptyList(),
    val topSongs: List<Song> = emptyList(),
    val allSongs: List<Song> = emptyList(),
    val isLoading: Boolean = false,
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

    fun initList(isAlbumArtist: Boolean) {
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

    fun loadArtistDetail(id: String) {
        _detailState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            runCatching {
                val repo = apiController.getRepository()
                val artist = repo.getAlbumArtistDetail(id)
                val albums = repo.getAlbumList(AlbumListQuery(
                    sortBy = AlbumListSort.RELEASE_DATE,
                    sortOrder = SortOrder.DESC,
                    limit = 100,
                    startIndex = 0,
                    artistIds = listOf(id),
                )).items
                val topSongs = repo.getAlbumArtistTopSongs(id, artist.name, 10)
                val allSongs = repo.getSongList(SongListQuery(
                    sortBy = SongListSort.ALBUM,
                    sortOrder = SortOrder.ASC,
                    limit = 500,
                    startIndex = 0,
                    albumArtistIds = listOf(id),
                )).items
                _detailState.update { it.copy(artist = artist, albums = albums, topSongs = topSongs, allSongs = allSongs, isLoading = false) }
            }.onFailure { e ->
                _detailState.update { it.copy(isLoading = false, error = e.message) }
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
