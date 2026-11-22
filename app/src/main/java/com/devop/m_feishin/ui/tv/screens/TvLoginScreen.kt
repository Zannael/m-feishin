@file:OptIn(androidx.tv.material3.ExperimentalTvMaterial3Api::class)

package com.devop.m_feishin.ui.tv.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.*
import com.devop.m_feishin.R
import com.devop.m_feishin.domain.model.ServerType
import com.devop.m_feishin.ui.screens.login.LoginViewModel
import com.devop.m_feishin.ui.tv.TvActionButton
import com.devop.m_feishin.ui.tv.TvColors
import com.devop.m_feishin.ui.tv.dpadLeavesTextField
import kotlinx.coroutines.android.awaitFrame

@Composable
fun TvLoginScreen(onLoginSuccess: () -> Unit, viewModel: LoginViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val focusManager = LocalFocusManager.current
    // Start on the server type, not a text field: focusing a field pops the on-screen keyboard.
    val typeFocus = remember { FocusRequester() }

    LaunchedEffect(state.loginSuccess) { if (state.loginSuccess) onLoginSuccess() }

    Row(Modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).fillMaxHeight().padding(64.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            androidx.compose.foundation.Image(
                painter = painterResource(R.drawable.tv_logo),
                contentDescription = null,
                modifier = Modifier.size(120.dp),
            )
            Spacer(Modifier.height(24.dp))
            Text("m-feishin", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold, color = TvColors.Text)
            Spacer(Modifier.height(8.dp))
            Text(
                "Connect to your Navidrome, Jellyfin or Subsonic server.\nUse the remote to move between fields; press OK to type.",
                style = MaterialTheme.typography.bodyLarge,
                color = TvColors.TextDim,
            )
        }
        Column(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .padding(top = 64.dp, bottom = 64.dp, end = 64.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Server type", style = MaterialTheme.typography.titleSmall, color = TvColors.TextDim)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ServerType.entries.forEach { type ->
                    FilterChip(
                        selected = state.serverType == type,
                        onClick = { viewModel.setServerType(type) },
                        modifier = if (type == state.serverType) Modifier.focusRequester(typeFocus) else Modifier,
                    ) { Text(type.name.lowercase().replaceFirstChar { it.uppercase() }) }
                }
            }
            TvField(
                value = state.serverUrl,
                onValueChange = viewModel::setServerUrl,
                label = "Server URL (http://192.168.1.10:4533)",
                keyboardType = KeyboardType.Uri,
                error = state.urlError,
                onNext = { focusManager.moveFocus(FocusDirection.Down) },
            )
            TvField(
                value = state.username,
                onValueChange = viewModel::setUsername,
                label = "Username",
                onNext = { focusManager.moveFocus(FocusDirection.Down) },
            )
            TvField(
                value = state.password,
                onValueChange = viewModel::setPassword,
                label = "Password",
                keyboardType = KeyboardType.Password,
                isPassword = true,
                imeAction = ImeAction.Done,
                onNext = { focusManager.moveFocus(FocusDirection.Down) },
            )
            state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                TvActionButton(
                    if (state.isLoading) "Connecting…" else "Connect",
                    Icons.AutoMirrored.Filled.Login,
                    { if (!state.isLoading) viewModel.login() },
                    primary = true,
                )
            }
        }
    }
    LaunchedEffect(Unit) { awaitFrame(); runCatching { typeFocus.requestFocus() } }
}

@Composable
private fun TvField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    isPassword: Boolean = false,
    error: String? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { androidx.compose.material3.Text(label) },
        singleLine = true,
        isError = error != null,
        supportingText = error?.let { { androidx.compose.material3.Text(it) } },
        visualTransformation = if (isPassword) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
        keyboardActions = KeyboardActions(onNext = { onNext() }, onDone = { onNext() }),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = TvColors.Primary,
            focusedTextColor = TvColors.Text,
            unfocusedTextColor = TvColors.Text,
        ),
        modifier = modifier.fillMaxWidth().dpadLeavesTextField(),
    )
}
