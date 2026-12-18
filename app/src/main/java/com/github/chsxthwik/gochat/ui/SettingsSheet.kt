package com.github.chsxthwik.gochat.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.github.chsxthwik.gochat.UiState
import com.github.chsxthwik.gochat.data.DEFAULT_GATEWAY_BASE
import com.github.chsxthwik.gochat.ui.components.GoDialog
import com.github.chsxthwik.gochat.ui.components.GoField
import com.github.chsxthwik.gochat.ui.theme.GoColors
import com.github.chsxthwik.gochat.ui.theme.GoShape
import com.github.chsxthwik.gochat.ui.theme.GoType
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    ui: UiState,
    onSystemPrompt: (String) -> Unit,
    onTemperature: (Float) -> Unit,
    onContextLimit: (Int) -> Unit,
    onRefreshModels: () -> Unit,
    onDisconnect: () -> Unit,
    onGatewayBase: (String) -> Boolean,
    onGatewayReset: () -> Unit,
    onClose: () -> Unit,
) {
    var confirmDisconnect by remember { mutableStateOf(false) }
    val host = remember(ui.gatewayBase) { runCatching { java.net.URI(ui.gatewayBase).host }.getOrNull() ?: "gateway" }

    ModalBottomSheet(
        onDismissRequest = onClose,
        containerColor = GoColors.Bg,
        dragHandle = { BottomSheetDefaults.DragHandle(color = GoColors.LineStrong) },
    ) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 32.dp),
        ) {
            Text("Settings", style = GoType.Headline, modifier = Modifier.padding(start = 8.dp, bottom = 8.dp))

            // ── replies ──────────────────────────────────────────
            SettingsGroup("Replies") {
                Column(Modifier.padding(16.dp)) {
                    Text("Default instructions", style = GoType.Label)
                    Text("Sent with every chat unless the chat has its own.", style = GoType.BodySmall)
                    Spacer(Modifier.height(10.dp))
                    var prompt by remember(ui.systemPrompt) { mutableStateOf(ui.systemPrompt) }
                    GoField(
                        value = prompt,
                        onValueChange = { prompt = it; onSystemPrompt(it) },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = "Be concise. Prefer code over prose.",
                        textStyle = GoType.Body.copy(fontSize = GoType.BodyDim.fontSize),
                        minLines = 3, maxLines = 6,
                        container = GoColors.SurfaceTop,
                    )
                }
                GroupDivider()
                SliderRow(
                    title = "Temperature",
                    value = "%.2f".format(ui.temperature),
                    hint = "Lower is more focused, higher is more varied.",
                ) {
                    Slider(
                        value = ui.temperature,
                        onValueChange = { onTemperature((it * 20).roundToInt() / 20f) },
                        valueRange = 0f..2f,
                        colors = sliderColors(),
                    )
                }
                GroupDivider()
                SliderRow(
                    title = "Memory",
                    value = "${ui.contextLimit} messages",
                    hint = "Recent messages sent with each request. More context costs more.",
                ) {
                    Slider(
                        value = ui.contextLimit.toFloat(),
                        onValueChange = { onContextLimit(((it / 2).roundToInt() * 2).coerceIn(4, 60)) },
                        valueRange = 4f..60f,
                        colors = sliderColors(),
                    )
                }
            }

            // ── connection ───────────────────────────────────────
            SettingsGroup("Connection") {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Button, onClickLabel = "Refresh models", onClick = onRefreshModels)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Models", style = GoType.Label)
                        Text("${ui.models.size} available from $host", style = GoType.BodySmall)
                    }
                    Icon(Icons.Default.Refresh, null, tint = GoColors.TextDim, modifier = Modifier.size(20.dp))
                }
                GroupDivider()
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Gateway URL", style = GoType.Label, modifier = Modifier.weight(1f))
                        if (ui.gatewayBase.isNotBlank() && ui.gatewayBase != DEFAULT_GATEWAY_BASE) {
                            Text(
                                "Reset",
                                style = GoType.Label.copy(color = GoColors.Accent),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(GoShape.Xs))
                                    .clickable(role = Role.Button, onClick = onGatewayReset)
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    var gateway by remember(ui.gatewayBase) { mutableStateOf(ui.gatewayBase) }
                    var gatewayError by remember { mutableStateOf(false) }
                    GoField(
                        value = gateway,
                        onValueChange = { gateway = it; gatewayError = false },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        isError = gatewayError,
                        textStyle = GoType.MonoDim.copy(color = GoColors.Text),
                        container = GoColors.SurfaceTop,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done, autoCorrectEnabled = false),
                        trailing = {
                            if (gateway != ui.gatewayBase) {
                                TextButton(onClick = { gatewayError = !onGatewayBase(gateway) }) {
                                    Text("Save", style = GoType.Label.copy(color = GoColors.Accent))
                                }
                            }
                        },
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (gatewayError) "Use an https URL. Plain http works only for localhost and LAN addresses."
                        else "Plain http is only allowed for localhost and LAN addresses.",
                        style = GoType.BodySmall.copy(color = if (gatewayError) GoColors.Error else GoColors.TextFaint),
                    )
                }
            }

            // ── account ──────────────────────────────────────────
            SettingsGroup(null) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Button) { confirmDisconnect = true }
                        .padding(horizontal = 16.dp, vertical = 15.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, null, tint = GoColors.Error, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(14.dp))
                    Text("Disconnect API key", style = GoType.Label.copy(color = GoColors.Error))
                }
            }
        }
    }

    if (confirmDisconnect) {
        GoDialog(
            title = "Disconnect API key?",
            message = "The key is removed from this device. Your chats stay saved.",
            onDismiss = { confirmDisconnect = false },
            actions = {
                TextButton(onClick = { confirmDisconnect = false }) { Text("Cancel", color = GoColors.TextDim) }
                TextButton(onClick = { confirmDisconnect = false; onDisconnect() }) { Text("Disconnect", color = GoColors.Error) }
            },
        )
    }
}

@Composable
private fun SettingsGroup(title: String?, content: @Composable ColumnScope.() -> Unit) {
    Spacer(Modifier.height(16.dp))
    if (title != null) {
        Text(title, style = GoType.Overline, modifier = Modifier.padding(start = 8.dp, bottom = 8.dp))
    }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(GoShape.L))
            .background(GoColors.Surface),
        content = content,
    )
}

@Composable
private fun SliderRow(title: String, value: String, hint: String, slider: @Composable () -> Unit) {
    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = GoType.Label, modifier = Modifier.weight(1f))
            Text(value, style = GoType.CaptionStrong.copy(color = GoColors.Accent))
        }
        slider()
        Text(hint, style = GoType.BodySmall.copy(color = GoColors.TextFaint))
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun GroupDivider() = HorizontalDivider(Modifier.padding(start = 16.dp), thickness = 1.dp, color = GoColors.Line)

@Composable
private fun sliderColors() = SliderDefaults.colors(
    thumbColor = GoColors.Accent,
    activeTrackColor = GoColors.Accent,
    inactiveTrackColor = GoColors.SurfaceTop,
    activeTickColor = GoColors.Accent,
    inactiveTickColor = GoColors.SurfaceTop,
)
