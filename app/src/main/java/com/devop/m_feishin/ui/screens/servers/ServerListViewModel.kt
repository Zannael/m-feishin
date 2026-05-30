package com.devop.m_feishin.ui.screens.servers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devop.m_feishin.data.datastore.AuthPreferences
import com.devop.m_feishin.domain.model.ServerListItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ServerListViewModel @Inject constructor(
    private val authPreferences: AuthPreferences,
) : ViewModel() {
    val servers = authPreferences.serverList
    val currentServer = authPreferences.currentServer

    fun selectServer(server: ServerListItem) {
        viewModelScope.launch {
            // Re-auth would be needed for full switch; for now just set active
            // In practice the credential is stored per-server; simplified here
        }
    }

    fun deleteServer(id: String) {
        viewModelScope.launch {
            authPreferences.removeServer(id)
        }
    }
}
