package com.github.chsxthwik.gochat.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.chsxthwik.gochat.UiState
import com.github.chsxthwik.gochat.ui.components.GoBrandMark
import com.github.chsxthwik.gochat.ui.components.GoField
import com.github.chsxthwik.gochat.ui.theme.GoColors
import com.github.chsxthwik.gochat.ui.theme.GoShape
import com.github.chsxthwik.gochat.ui.theme.GoType

@Composable
fun OnboardingScreen(ui: UiState, onConnect: (String) -> Unit) {
    var key by remember { mutableStateOf("") }
    var reveal by remember { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current
    val canConnect = key.isNotBlank() && !ui.connecting

    Column(
        Modifier
            .fillMaxSize()
            .background(GoColors.Bg)
            .systemBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 32.dp),
    ) {
        Spacer(Modifier.height(48.dp))
        GoBrandMark(52.dp)
        Spacer(Modifier.height(28.dp))
        Text("Welcome to GoChat", style = GoType.Display)
        Spacer(Modifier.height(10.dp))
        Text(
            "Chat with the OpenCode Go models from your phone. Connect once with your API key.",
            style = GoType.BodyDim,
        )
        Spacer(Modifier.height(36.dp))

        Text("API key", style = GoType.CaptionStrong)
        Spacer(Modifier.height(8.dp))
        GoField(
            value = key,
            onValueChange = { key = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = "Paste your key",
            textStyle = GoType.Mono,
            singleLine = true,
            isError = ui.connectError != null,
            trailing = {
                IconButton(onClick = { reveal = !reveal }) {
                    Icon(
                        if (reveal) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        if (reveal) "Hide key" else "Show key",
                    )
                }
            },
            visualTransformation = if (reveal) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
                imeAction = ImeAction.Done,
                keyboardType = KeyboardType.Password,
                autoCorrectEnabled = false,
            ),
            keyboardActions = KeyboardActions(onDone = { if (canConnect) onConnect(key) }),
        )

        ui.connectError?.let {
            Spacer(Modifier.height(8.dp))
            Text(
                it, style = GoType.BodySmall.copy(color = GoColors.Error),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }

        Spacer(Modifier.height(16.dp))
        Button(
            onClick = { onConnect(key) },
            enabled = canConnect,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(GoShape.M),
            colors = ButtonDefaults.buttonColors(
                containerColor = GoColors.Accent, contentColor = GoColors.OnAccent,
                disabledContainerColor = GoColors.SurfaceHigh,
                disabledContentColor = if (ui.connecting) GoColors.Accent else GoColors.TextFaint,
            ),
        ) {
            if (ui.connecting) CircularProgressIndicator(Modifier.size(20.dp), color = GoColors.Accent, strokeWidth = 2.dp)
            else Text("Connect", style = GoType.Label.copy(fontSize = 16.sp, color = LocalContentColor.current))
        }

        Spacer(Modifier.height(8.dp))
        TextButton(
            onClick = { uriHandler.openUri("https://opencode.ai/zen") },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Get an API key", style = GoType.Label.copy(color = GoColors.TextDim))
            Spacer(Modifier.width(6.dp))
            Icon(Icons.AutoMirrored.Filled.OpenInNew, null, tint = GoColors.TextFaint, modifier = Modifier.size(14.dp))
        }

        Spacer(Modifier.height(40.dp))
        Row(verticalAlignment = Alignment.Top) {
            Icon(Icons.Default.Lock, null, tint = GoColors.TextFaint, modifier = Modifier.padding(top = 1.dp).size(14.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                "Your key is encrypted with the Android Keystore and only sent to the gateway. Chats stay on this device.",
                style = GoType.Caption,
            )
        }
    }
}
