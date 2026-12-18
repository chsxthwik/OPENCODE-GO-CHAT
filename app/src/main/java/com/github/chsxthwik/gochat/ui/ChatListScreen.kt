package com.github.chsxthwik.gochat.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.chsxthwik.gochat.data.Conversation
import com.github.chsxthwik.gochat.ui.components.GoBrandMark
import com.github.chsxthwik.gochat.ui.components.GoDialog
import com.github.chsxthwik.gochat.ui.components.GoField
import com.github.chsxthwik.gochat.ui.components.GoSectionLabel
import com.github.chsxthwik.gochat.ui.components.GoSheetAction
import com.github.chsxthwik.gochat.ui.components.GoSheetHeader
import com.github.chsxthwik.gochat.ui.theme.GoShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import com.github.chsxthwik.gochat.ui.theme.GoColors
import com.github.chsxthwik.gochat.ui.theme.GoType
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ChatListScreen(
    conversations: List<Conversation>,
    currentId: String?,
    onOpen: (String, String?) -> Unit,
    onNew: () -> Unit,
    onRename: (String, String) -> Unit,
    onDelete: (String) -> Unit,
    onUndoDelete: () -> Unit,
    onPin: (String, Boolean) -> Unit,
    onArchive: (String, Boolean) -> Unit,
    searchMessages: suspend (String) -> List<String>,
    onSettings: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    var query by remember { mutableStateOf("") }
    var menuFor by remember { mutableStateOf<Conversation?>(null) }
    var renaming by remember { mutableStateOf<Conversation?>(null) }
    var renameText by remember { mutableStateOf("") }
    var deleting by remember { mutableStateOf<Conversation?>(null) }
    var showArchived by remember { mutableStateOf(false) }
    var msgMatches by remember { mutableStateOf<Set<String>?>(null) }
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(query) {
        msgMatches = if (query.trim().length >= 3) searchMessages(query.trim()).toSet() else null
    }

    val shown = remember(conversations, query, msgMatches, showArchived) {
        val active = if (showArchived) conversations else conversations.filter { it.archived == 0 }
        if (query.isBlank()) active
        else active.filter { it.title.contains(query, true) || msgMatches?.contains(it.id) == true }
    }
    val deepLink = query.trim().takeIf { it.length >= 3 }
    val archivedCount = conversations.count { it.archived != 0 }

    Box(Modifier.fillMaxSize().background(GoColors.Bg)) {
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GoBrandMark(28.dp)
            Spacer(Modifier.width(10.dp))
            Text("GoChat", style = GoType.Title, modifier = Modifier.weight(1f))
            IconButton(onClick = onSettings) { Icon(Icons.Default.Settings, "Settings", tint = GoColors.TextDim) }
        }

        GoField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            placeholder = "Search",
            textStyle = GoType.BodyDim.copy(color = GoColors.Text),
            leading = { Icon(Icons.Default.Search, null, modifier = Modifier.size(20.dp)) },
            trailing = {
                if (query.isNotEmpty()) IconButton(onClick = { query = "" }) {
                    Icon(Icons.Default.Close, "Clear search", modifier = Modifier.size(18.dp))
                }
            },
            singleLine = true,
            container = GoColors.Surface,
        )

        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(GoShape.M))
                .clickable(role = Role.Button, onClick = onNew)
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(28.dp).clip(RoundedCornerShape(GoShape.S)).background(GoColors.AccentSoft),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Default.Add, null, tint = GoColors.Accent, modifier = Modifier.size(18.dp)) }
            Spacer(Modifier.width(12.dp))
            Text("New chat", style = GoType.Label)
        }

        if (shown.isEmpty() && (archivedCount == 0 || query.isNotBlank())) {
            Column(
                Modifier.fillMaxWidth().weight(1f).padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    if (query.isBlank()) "No chats yet" else "Nothing matches \u201c${query.trim()}\u201d",
                    style = GoType.Label.copy(color = GoColors.TextDim),
                )
                if (query.isBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text("Chats are stored on this device only.", style = GoType.BodySmall.copy(color = GoColors.TextFaint))
                }
            }
        }
        LazyColumn(Modifier.fillMaxSize()) {
            val pinned = shown.filter { it.pinned != 0 }
            val rest = shown.filter { it.pinned == 0 }
            if (pinned.isNotEmpty()) {
                item { GoSectionLabel("Pinned") }
            }
            items(pinned, key = { it.id }) { conv ->
                ChatRow(conv, currentId, haptic, { id -> onOpen(id, deepLink) }, onMenu = { menuFor = conv })
            }
            if (pinned.isNotEmpty() && rest.isNotEmpty()) {
                item { GoSectionLabel("Recent") }
            }
            items(rest, key = { it.id }) { conv ->
                ChatRow(conv, currentId, haptic, { id -> onOpen(id, deepLink) }, onMenu = { menuFor = conv })
            }
            if (archivedCount > 0 && query.isBlank()) {
                item {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .clip(RoundedCornerShape(GoShape.M))
                            .clickable(role = Role.Button) { showArchived = !showArchived }
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Default.Archive, null, tint = GoColors.TextFaint, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(12.dp))
                        Text("Archived", style = GoType.BodyDim, modifier = Modifier.weight(1f))
                        Text(
                            if (showArchived) "Hide" else "$archivedCount",
                            style = GoType.CaptionStrong,
                        )
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
    SnackbarHost(snack, Modifier.align(Alignment.BottomCenter).padding(12.dp))
    }

    if (menuFor != null) {
        val c = menuFor!!
        ModalBottomSheet(
            onDismissRequest = { menuFor = null },
            containerColor = GoColors.Surface,
            dragHandle = { BottomSheetDefaults.DragHandle(color = GoColors.LineStrong) },
        ) {
            Column(Modifier.padding(bottom = 24.dp)) {
                GoSheetHeader(c.title, "${formatTime(c.updatedAt)} · ${c.model}")
                GoSheetAction(Icons.Default.Edit, "Rename") { renaming = c; renameText = c.title; menuFor = null }
                GoSheetAction(Icons.Default.PushPin, if (c.pinned != 0) "Unpin" else "Pin") {
                    onPin(c.id, c.pinned == 0); menuFor = null
                }
                GoSheetAction(
                    if (c.archived != 0) Icons.Default.Unarchive else Icons.Default.Archive,
                    if (c.archived != 0) "Unarchive" else "Archive",
                ) { onArchive(c.id, c.archived == 0); menuFor = null }
                GoSheetAction(Icons.Default.Delete, "Delete", GoColors.Error) { deleting = c; menuFor = null }
            }
        }
    }

    deleting?.let { d ->
        GoDialog(
            title = "Delete chat?",
            message = "\u201c${d.title}\u201d and its messages will be removed from this device.",
            onDismiss = { deleting = null },
            actions = {
                TextButton(onClick = { deleting = null }) { Text("Cancel", color = GoColors.TextDim) }
                TextButton(onClick = {
                    onDelete(d.id); deleting = null
                    scope.launch {
                        val r = snack.showSnackbar("Chat deleted", actionLabel = "Undo", duration = SnackbarDuration.Short)
                        if (r == SnackbarResult.ActionPerformed) onUndoDelete()
                    }
                }) { Text("Delete", color = GoColors.Error) }
            },
        )
    }

    renaming?.let { r ->
        GoDialog(
            title = "Rename chat",
            onDismiss = { renaming = null },
            actions = {
                TextButton(onClick = { renaming = null }) { Text("Cancel", color = GoColors.TextDim) }
                TextButton(
                    onClick = { onRename(r.id, renameText); renaming = null },
                    enabled = renameText.isNotBlank(),
                ) { Text("Save", color = if (renameText.isNotBlank()) GoColors.Accent else GoColors.TextFaint) }
            },
        ) {
            GoField(
                value = renameText,
                onValueChange = { renameText = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatRow(
    conv: Conversation,
    currentId: String?,
    haptic: androidx.compose.ui.hapticfeedback.HapticFeedback,
    onOpen: (String) -> Unit,
    onMenu: (Conversation) -> Unit,
) {
    val active = conv.id == currentId
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 1.dp)
            .clip(RoundedCornerShape(GoShape.M))
            .background(if (active) GoColors.Surface else GoColors.Bg)
            .combinedClickable(
                onClickLabel = "Open chat",
                onLongClickLabel = "Chat options",
                onClick = { onOpen(conv.id) },
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onMenu(conv)
                },
            )
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                conv.title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = GoType.Label.copy(
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (active) GoColors.Text else GoColors.Text.copy(alpha = 0.86f),
                ),
            )
            Spacer(Modifier.height(2.dp))
            Text(
                formatTime(conv.updatedAt) + "  ·  " + conv.model,
                style = GoType.Caption,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (conv.pinned != 0) {
            Spacer(Modifier.width(8.dp))
            Icon(Icons.Default.PushPin, "Pinned", tint = GoColors.TextFaint, modifier = Modifier.size(14.dp))
        }
    }
}

/** Time for today, weekday within the week, date otherwise. */
private fun formatTime(ts: Long): String {
    val then = Calendar.getInstance().apply { timeInMillis = ts }
    val now = Calendar.getInstance()
    val sameYear = then.get(Calendar.YEAR) == now.get(Calendar.YEAR)
    val dayDiff = now.get(Calendar.DAY_OF_YEAR) - then.get(Calendar.DAY_OF_YEAR)
    val pattern = when {
        sameYear && dayDiff == 0 -> "HH:mm"
        sameYear && dayDiff in 1..6 -> "EEE"
        sameYear -> "MMM d"
        else -> "MMM d, yyyy"
    }
    return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(ts))
}
