package com.devop.m_feishin.ui.screens.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devop.m_feishin.data.api.controller.ApiController
import com.devop.m_feishin.data.datastore.AuthPreferences
import com.devop.m_feishin.domain.model.ServerListItem
import com.devop.m_feishin.domain.model.ServerType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

data class LoginUiState(
    val serverType: ServerType = ServerType.NAVIDROME,
    val serverUrl: String = "",
    val username: String = "",
    val password: String = "",
    val isLoading: Boolean = false,
    val error: String? = null,
    val urlError: String? = null,
    val loginSuccess: Boolean = false,
)

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val apiController: ApiController,
    private val authPreferences: AuthPreferences,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun setServerType(type: ServerType) = _uiState.update { it.copy(serverType = type, error = null) }
    fun setServerUrl(url: String) = _uiState.update { it.copy(serverUrl = url, urlError = null, error = null) }
    fun setUsername(u: String) = _uiState.update { it.copy(username = u, error = null) }
    fun setPassword(p: String) = _uiState.update { it.copy(password = p, error = null) }

    fun login() {
        val state = _uiState.value
        val url = state.serverUrl.trim().trimEnd('/')
        if (url.isEmpty()) {
            _uiState.update { it.copy(urlError = "Server URL is required") }
            return
        }
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            _uiState.update { it.copy(urlError = "URL must start with http:// or https://") }
            return
        }
        _uiState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            runCatching {
                val server = ServerListItem(
                    id = UUID.randomUUID().toString(),
                    name = extractServerName(url),
                    url = url,
                    username = state.username,
                    type = state.serverType,
                    userId = null, isAdmin = null, musicFolderId = null,
                    preferRemoteUrl = null, remoteUrl = null, savePassword = true, version = null,
                )
                val repo = apiController.buildRepository(server, state.password)
                val authResponse = repo.authenticate(url, state.username, state.password)
                val updatedServer = server.copy(
                    userId = authResponse.userId,
                    isAdmin = authResponse.isAdmin,
                )
                authPreferences.setCurrentServer(
                    server = updatedServer,
                    credential = authResponse.credential,
                    ndCredential = authResponse.ndCredential,
                )
                _uiState.update { it.copy(isLoading = false, loginSuccess = true) }
            }.onFailure { e ->
                _uiState.update { it.copy(isLoading = false, error = e.message ?: "Connection failed") }
            }
        }
    }

    private fun extractServerName(url: String): String {
        return try {
            val host = java.net.URL(url).host
            // An IP address (typical for a LAN server) has no meaningful first label.
            if (host.all { it.isDigit() || it == '.' || it == ':' }) return host
            host.replace("www.", "").split(".").firstOrNull()?.replaceFirstChar { it.uppercase() } ?: host
        } catch (e: Exception) {
            url
        }
    }
}
