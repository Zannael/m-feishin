package com.devop.m_feishin.ui.tv

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devop.m_feishin.data.api.controller.ApiController
import com.devop.m_feishin.domain.model.Song
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

/** One-shot song fetches behind TV "Play" buttons on cards and heroes. */
@HiltViewModel
class TvActionsViewModel @Inject constructor(
    private val apiController: ApiController,
) : ViewModel() {

    fun albumSongs(albumId: String, onResult: (List<Song>) -> Unit) = load("album songs", onResult) {
        apiController.getRepository().getAlbumDetail(albumId).songs.orEmpty()
    }

    fun playlistSongs(playlistId: String, onResult: (List<Song>) -> Unit) = load("playlist songs", onResult) {
        apiController.getRepository().getPlaylistSongs(playlistId).items
    }

    fun randomSongs(limit: Int, onResult: (List<Song>) -> Unit) = load("random songs", onResult) {
        apiController.getRepository().getRandomSongs(limit)
    }

    private fun load(what: String, onResult: (List<Song>) -> Unit, block: suspend () -> List<Song>) {
        viewModelScope.launch {
            runCatching { block() }
                .onSuccess { if (it.isNotEmpty()) onResult(it) }
                .onFailure { Log.w(TAG, "$what failed", it) }
        }
    }

    private companion object {
        const val TAG = "M-TvActions"
    }
}
