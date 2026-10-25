package com.devop.m_feishin.ui.screens.albums

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devop.m_feishin.data.api.controller.ApiController
import com.devop.m_feishin.domain.model.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AlbumListUiState(
    val albums: List<Album> = emptyList(),
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val error: String? = null,
    val sortBy: AlbumListSort = AlbumListSort.NAME,
    val sortOrder: SortOrder = SortOrder.ASC,
    val totalCount: Int? = null,
    val searchTerm: String = "",
)

data class AlbumDetailUiState(
    val album: Album? = null,
    val isLoading: Boolean = false,
    val error: String? = null,
)

@HiltViewModel
class AlbumViewModel @Inject constructor(
    private val apiController: ApiController,
) : ViewModel() {

    private val _listState = MutableStateFlow(AlbumListUiState(isLoading = true))
    val listState: StateFlow<AlbumListUiState> = _listState.asStateFlow()

    private val _detailState = MutableStateFlow(AlbumDetailUiState())
    val detailState: StateFlow<AlbumDetailUiState> = _detailState.asStateFlow()

    private var currentPage = 0
    private val pageSize = 50

    init { loadAlbums() }

    fun loadAlbums(reset: Boolean = true) {
        if (reset) {
            currentPage = 0
            _listState.update { it.copy(isLoading = true, error = null) }
        } else {
            _listState.update { it.copy(isLoadingMore = true) }
        }
        viewModelScope.launch {
            runCatching {
                val state = _listState.value
                val response = apiController.getRepository().getAlbumList(
                    AlbumListQuery(
                        sortBy = state.sortBy,
                        sortOrder = state.sortOrder,
                        limit = pageSize,
                        startIndex = currentPage * pageSize,
                        searchTerm = state.searchTerm.ifEmpty { null },
                    )
                )
                val albums = if (reset) response.items else _listState.value.albums + response.items
                _listState.update { it.copy(
                    albums = albums,
                    isLoading = false,
                    isLoadingMore = false,
                    totalCount = response.totalRecordCount,
                ) }
                currentPage++
            }.onFailure { e ->
                _listState.update { it.copy(isLoading = false, isLoadingMore = false, error = e.message) }
            }
        }
    }

    fun loadMore() {
        val state = _listState.value
        if (state.isLoadingMore) return
        val total = state.totalCount
        if (total != null && state.albums.size >= total) return
        loadAlbums(reset = false)
    }

    fun setSortBy(sort: AlbumListSort) {
        _listState.update { it.copy(sortBy = sort) }
        loadAlbums()
    }

    fun setSortOrder(order: SortOrder) {
        _listState.update { it.copy(sortOrder = order) }
        loadAlbums()
    }

    fun setSearchTerm(term: String) {
        _listState.update { it.copy(searchTerm = term) }
        loadAlbums()
    }

    // Load once per back-stack entry so returning to the screen keeps its content and scroll;
    // refresh / retry call the load function directly.
    private var loadedAlbumId: String? = null

    fun ensureAlbumDetail(id: String) {
        if (id == loadedAlbumId && _detailState.value.error == null) return
        loadedAlbumId = id
        loadAlbumDetail(id)
    }

    fun loadAlbumDetail(id: String) {
        _detailState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            runCatching {
                val album = apiController.getRepository().getAlbumDetail(id)
                _detailState.update { it.copy(album = album, isLoading = false) }
            }.onFailure { e ->
                _detailState.update { it.copy(isLoading = false, error = e.message) }
            }
        }
    }

    fun loadAlbumSongs(id: String, onResult: (Result<List<Song>>) -> Unit) {
        viewModelScope.launch {
            val result = runCatching {
                apiController.getRepository().getAlbumDetail(id).songs ?: emptyList()
            }
            onResult(result)
        }
    }

    fun toggleFavorite(album: Album) {
        viewModelScope.launch {
            runCatching {
                val repo = apiController.getRepository()
                if (album.userFavorite) repo.deleteFavorite(listOf(album.id), LibraryItem.ALBUM)
                else repo.createFavorite(listOf(album.id), LibraryItem.ALBUM)
            }
        }
    }
}
