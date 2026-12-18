package com.github.chsxthwik.gochat.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.chsxthwik.gochat.ChatViewModel
import com.github.chsxthwik.gochat.UiState
import com.github.chsxthwik.gochat.data.*
import com.github.chsxthwik.gochat.ui.components.GoDialog
import com.github.chsxthwik.gochat.ui.components.GoField
import com.github.chsxthwik.gochat.ui.components.GoIconButton
import com.github.chsxthwik.gochat.ui.components.GoSheetAction
import com.github.chsxthwik.gochat.ui.components.GoSheetHeader
import com.github.chsxthwik.gochat.ui.theme.GoColors
import com.github.chsxthwik.gochat.ui.theme.GoShape
import com.github.chsxthwik.gochat.ui.theme.GoType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val ATTACHMENT_JSON = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }

/** Starters fill the composer; they are prefixes the user finishes, not canned prompts. */
private val STARTERS = listOf(
    "Review this code for bugs:\n\n",
    "Explain this error:\n\n",
    "Summarize in five bullets:\n\n",
)

private const val MAX_TEXT_BYTES = 64_000
private const val MAX_IMAGE_EDGE = 1400

/** Display name from the provider, or null when it doesn't expose one. */
private fun displayName(ctx: Context, uri: Uri): String? =
    runCatching {
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()?.takeIf { it.isNotBlank() }

/** Reads at most [MAX_TEXT_BYTES]; refuses files that look binary. Runs on IO. */
private suspend fun readTextAttachment(ctx: Context, uri: Uri): Result<Attachment> = withContext(Dispatchers.IO) {
    runCatching {
        val name = displayName(ctx, uri) ?: "file.txt"
        val bytes = ctx.contentResolver.openInputStream(uri)?.use { input ->
            val buf = ByteArray(MAX_TEXT_BYTES)
            var n = 0
            while (n < buf.size) {
                val r = input.read(buf, n, buf.size - n)
                if (r < 0) break
                n += r
            }
            buf.copyOf(n)
        } ?: error("Couldn't open $name")
        require(bytes.none { it == 0.toByte() }) { "$name isn't a text file" }
        Attachment(name, "text/plain", text = String(bytes, Charsets.UTF_8).trimEnd('\uFFFD'))
    }
}

/** Downscales to [MAX_IMAGE_EDGE] and re-encodes as JPEG. Runs on IO. */
private suspend fun readImageAttachment(ctx: Context, uri: Uri): Result<Attachment> = withContext(Dispatchers.IO) {
    runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { "That image couldn't be read" }
        var sample = 1
        while (bounds.outWidth / sample > MAX_IMAGE_EDGE || bounds.outHeight / sample > MAX_IMAGE_EDGE) sample *= 2
        val bmp = ctx.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: error("That image couldn't be read")
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.JPEG, 82, out)
        bmp.recycle()
        val b64 = "data:image/jpeg;base64," + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        Attachment(displayName(ctx, uri) ?: "image.jpg", "image/jpeg", imageBase64 = b64)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ChatScreen(
    ui: UiState,
    vm: ChatViewModel,
    onOpenDrawer: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var input by remember { mutableStateOf("") }
    var attachments by remember { mutableStateOf(listOf<Attachment>()) }
    var modelSheet by remember { mutableStateOf(false) }
    var regenTarget by remember { mutableStateOf<MessageEntity?>(null) }
    var actionsFor by remember { mutableStateOf<MessageEntity?>(null) }
    var editing by remember { mutableStateOf<MessageEntity?>(null) }
    var editText by remember { mutableStateOf("") }
    var menuOpen by remember { mutableStateOf(false) }
    var promptDialog by remember { mutableStateOf(false) }
    var promptText by remember { mutableStateOf("") }
    var renameDialog by remember { mutableStateOf(false) }
    var renameText by remember { mutableStateOf("") }
    var chatSearch by remember { mutableStateOf<String?>(null) }
    var matchPos by remember { mutableIntStateOf(0) }
    val searchFocus = remember { FocusRequester() }
    val composerFocus = remember { FocusRequester() }

    val conv = ui.conversations.find { it.id == ui.currentId }
    val streaming = ui.sending
    val keyboard = LocalSoftwareKeyboardController.current
    val haptic = LocalHapticFeedback.current
    val snack = remember { SnackbarHostState() }
    fun toast(msg: String) = scope.launch { snack.showSnackbar(msg) }

    // drafts: restore once the chat's draft has loaded, persist after a typing pause
    LaunchedEffect(ui.currentId, ui.draftFor) {
        input = if (ui.draftFor != null && ui.draftFor == ui.currentId) ui.draft else ""
    }
    LaunchedEffect(input) {
        if (ui.draftFor == ui.currentId && input != ui.draft) { delay(350); vm.saveDraft(input) }
    }

    // day separators fold into the row list; search matches jump to display indices
    val displayItems = remember(ui.messages, ui.earlierCount) {
        buildList<ChatRowItem> {
            if (ui.earlierCount > 0) add(ChatRowItem.LoadEarlier)
            var lastDay = ""
            for (m in ui.messages) {
                val d = dayKey(m.createdAt)
                if (d != lastDay) { add(ChatRowItem.Day(dayLabel(d))); lastDay = d }
                add(ChatRowItem.Msg(m))
            }
        }
    }
    val displayIndexOf = remember(displayItems) {
        displayItems.mapIndexedNotNull { i, r -> (r as? ChatRowItem.Msg)?.let { it.m.id to i } }.toMap()
    }
    val searchMatches = remember(ui.messages, chatSearch) {
        val q = chatSearch?.trim().orEmpty()
        if (q.length < 2) emptyList() else ui.messages.filter { it.content.contains(q, true) }
    }
    val activeMatchId = searchMatches.getOrNull(matchPos)?.id
    LaunchedEffect(searchMatches) { matchPos = (searchMatches.size - 1).coerceAtLeast(0) }
    LaunchedEffect(chatSearch != null) {
        if (chatSearch != null) { searchFocus.requestFocus(); vm.loadAllHistory() }
    }
    LaunchedEffect(ui.pendingChatSearch) {
        ui.pendingChatSearch?.let { chatSearch = it; vm.consumePendingSearch() }
    }
    LaunchedEffect(activeMatchId) {
        val i = activeMatchId?.let { displayIndexOf[it] }
        if (i != null) listState.animateScrollToItem(i)
    }

    fun addAttachment(result: Result<Attachment>) {
        result.onSuccess { attachments = attachments + it }
            .onFailure { toast(it.message?.takeIf { m -> m.length < 80 } ?: "Couldn't attach that file") }
    }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch { addAttachment(readImageAttachment(ctx, uri)) }
    }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch { addAttachment(readTextAttachment(ctx, uri)) }
    }

    // follow the bottom of the conversation while a reply streams, until the user scrolls up
    val showThinking = ui.thinking && ui.agentTasks.none { it.status == AgentTaskStatus.RUNNING.name }
    val rowCount = displayItems.size + if (showThinking) 1 else 0
    var followBottom by remember { mutableStateOf(true) }
    LaunchedEffect(listState) {
        listState.interactionSource.interactions.collect {
            when (it) {
                is DragInteraction.Start -> followBottom = false
                is DragInteraction.Stop, is DragInteraction.Cancel -> if (!listState.canScrollForward) followBottom = true
            }
        }
    }
    LaunchedEffect(listState) {
        snapshotFlow { listState.canScrollForward }.collect { if (!it) followBottom = true }
    }
    suspend fun scrollToBottom() {
        if (rowCount == 0) return
        listState.scrollToItem(rowCount - 1)
        val info = listState.layoutInfo
        val last = info.visibleItemsInfo.lastOrNull() ?: return
        val overflow = last.offset + last.size - (info.viewportEndOffset - info.afterContentPadding)
        if (overflow > 0) listState.scrollBy(overflow.toFloat())
    }
    LaunchedEffect(ui.currentId) { followBottom = true }
    LaunchedEffect(rowCount, ui.streamingText.length, ui.currentId) {
        if (followBottom && chatSearch == null) scrollToBottom()
    }
    BackHandler(enabled = chatSearch != null) { chatSearch = null; matchPos = 0 }

    Box(Modifier.fillMaxSize().background(GoColors.Bg)) {
    Column(Modifier.fillMaxSize().imePadding()) {
        // ── top bar ──────────────────────────────────────────────
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onOpenDrawer) { Icon(Icons.Default.Menu, "Chats", tint = GoColors.TextDim) }
            if (chatSearch != null) {
                GoField(
                    value = chatSearch!!,
                    onValueChange = { chatSearch = it },
                    modifier = Modifier.weight(1f).focusRequester(searchFocus),
                    placeholder = "Search this chat",
                    singleLine = true,
                    textStyle = GoType.BodyDim.copy(color = GoColors.Text),
                    container = GoColors.Surface,
                )
                if ((chatSearch ?: "").trim().length >= 2) {
                    Text(
                        if (searchMatches.isEmpty()) "0 of 0" else "${matchPos + 1} of ${searchMatches.size}",
                        style = GoType.CaptionStrong,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                    IconButton(
                        onClick = { if (matchPos > 0) matchPos-- },
                        enabled = matchPos > 0,
                    ) { Icon(Icons.Default.KeyboardArrowUp, "Previous match", tint = if (matchPos > 0) GoColors.TextDim else GoColors.TextFaint) }
                    IconButton(
                        onClick = { if (matchPos < searchMatches.size - 1) matchPos++ },
                        enabled = matchPos < searchMatches.size - 1,
                    ) { Icon(Icons.Default.KeyboardArrowDown, "Next match", tint = if (matchPos < searchMatches.size - 1) GoColors.TextDim else GoColors.TextFaint) }
                }
                IconButton(onClick = { chatSearch = null; matchPos = 0 }) { Icon(Icons.Default.Close, "Close search", tint = GoColors.TextDim) }
            } else {
            Column(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(GoShape.S))
                    .clickable(onClickLabel = "Change model") { modelSheet = true }
                    .padding(horizontal = 4.dp, vertical = 2.dp),
            ) {
                Text(
                    conv?.title ?: "GoChat",
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = GoType.Title,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        ui.model.ifBlank { "Choose a model" },
                        style = GoType.MonoDim.copy(color = GoColors.Accent, fontSize = 12.sp),
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Icon(Icons.Default.KeyboardArrowDown, null, tint = GoColors.TextFaint, modifier = Modifier.size(16.dp))
                    if (ui.contextTokens > 0) {
                        val tok = if (ui.contextTokens >= 1000) "${"%.1f".format(ui.contextTokens / 1000f)}k" else "${ui.contextTokens}"
                        Text(
                            " $tok tokens" + if (ui.contextDropped > 0) " · ${ui.contextDropped} not sent" else "",
                            style = GoType.Caption, maxLines = 1,
                        )
                    }
                }
            }
            IconButton(onClick = { chatSearch = "" }) { Icon(Icons.Default.Search, "Search this chat", tint = GoColors.TextDim) }
            IconButton(onClick = { menuOpen = true }) { Icon(Icons.Default.MoreVert, "More options", tint = GoColors.TextDim) }
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text("Chat instructions") },
                    leadingIcon = { Icon(Icons.Default.Edit, null) },
                    trailingIcon = {
                        if (conv?.systemPrompt?.isNotBlank() == true)
                            Box(Modifier.size(6.dp).background(GoColors.Accent, CircleShape))
                    },
                    onClick = { menuOpen = false; promptText = conv?.systemPrompt.orEmpty(); promptDialog = true },
                )
                DropdownMenuItem(
                    text = { Text("Rename") },
                    leadingIcon = { Icon(Icons.Default.DriveFileRenameOutline, null) },
                    onClick = { menuOpen = false; renameText = conv?.title.orEmpty(); renameDialog = true },
                )
                DropdownMenuItem(
                    text = { Text("Export chat") },
                    leadingIcon = { Icon(Icons.Default.Share, null) },
                    onClick = {
                        menuOpen = false
                        ui.currentId?.let { id ->
                            vm.exportChat(id) { md ->
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"; putExtra(Intent.EXTRA_TEXT, md)
                                }
                                ctx.startActivity(Intent.createChooser(send, "Share chat"))
                            }
                        }
                    },
                )
                DropdownMenuItem(
                    text = { Text("Settings") },
                    leadingIcon = { Icon(Icons.Default.Settings, null) },
                    onClick = { menuOpen = false; onOpenSettings() },
                )
            }
        }

        if (promptDialog) {
            GoDialog(
                title = "Chat instructions",
                message = "Used for this chat instead of your default instructions.",
                onDismiss = { promptDialog = false },
                actions = {
                    if (conv?.systemPrompt?.isNotBlank() == true) {
                        TextButton(onClick = { vm.setChatSystemPrompt(""); promptDialog = false }) { Text("Clear", color = GoColors.Error) }
                        Spacer(Modifier.weight(1f))
                    }
                    TextButton(onClick = { promptDialog = false }) { Text("Cancel", color = GoColors.TextDim) }
                    TextButton(onClick = { vm.setChatSystemPrompt(promptText); promptDialog = false }) { Text("Save", color = GoColors.Accent) }
                },
            ) {
                GoField(
                    value = promptText,
                    onValueChange = { promptText = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = "Answer in short paragraphs. Show code first.",
                    minLines = 4, maxLines = 8,
                    textStyle = GoType.BodyDim.copy(color = GoColors.Text),
                    keyboardOptions = KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Sentences),
                )
            }
        }

        if (renameDialog) {
            GoDialog(
                title = "Rename chat",
                onDismiss = { renameDialog = false },
                actions = {
                    TextButton(onClick = { renameDialog = false }) { Text("Cancel", color = GoColors.TextDim) }
                    TextButton(
                        onClick = { ui.currentId?.let { vm.renameChat(it, renameText) }; renameDialog = false },
                        enabled = renameText.isNotBlank(),
                    ) { Text("Save", color = if (renameText.isNotBlank()) GoColors.Accent else GoColors.TextFaint) }
                },
            ) {
                GoField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                )
            }
        }

        val topScrolled by remember {
            derivedStateOf {
                listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 8
            }
        }
        AnimatedVisibility(visible = topScrolled) {
            HorizontalDivider(color = GoColors.Line)
        }
        AnimatedVisibility(visible = ui.offline) {
            Row(
                Modifier.fillMaxWidth().background(GoColors.WarnSoft).padding(vertical = 5.dp),
                horizontalArrangement = Arrangement.Center,
            ) {
Text("You're offline. Messages won't send until you reconnect.", style = GoType.Caption.copy(color = GoColors.Warn))
            }
        }

        // ── messages ─────────────────────────────────────────────
        Box(Modifier.weight(1f)) {
            if (ui.messages.isEmpty() && !streaming) {
                EmptyState(
                    model = ui.model,
                    onPickModel = { modelSheet = true },
                    onStarter = { s ->
                        input = s
                        scope.launch { delay(50); composerFocus.requestFocus(); keyboard?.show() }
                    },
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(
                        displayItems,
                        key = { row ->
                            when (row) {
                                ChatRowItem.LoadEarlier -> "load-earlier"
                                is ChatRowItem.Day -> "day-" + row.label
                                is ChatRowItem.Msg -> row.m.id
                            }
                        },
                        contentType = { row ->
                            when (row) {
                                ChatRowItem.LoadEarlier -> 0
                                is ChatRowItem.Day -> 1
                                is ChatRowItem.Msg -> 2
                            }
                        },
                    ) { row ->
                        when (row) {
                            ChatRowItem.LoadEarlier -> Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                Text(
                                    "Show ${minOf(ui.earlierCount, 60)} earlier messages",
                                    style = GoType.Label.copy(fontSize = 13.sp, color = GoColors.TextDim),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(GoShape.Pill))
                                        .background(GoColors.Surface)
                                        .clickable(role = Role.Button) { vm.loadEarlier() }
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                )
                            }
                            is ChatRowItem.Day -> DaySeparator(row.label)
                            is ChatRowItem.Msg -> {
                                val m = row.m
                                val task = ui.agentTasks.find { it.assistantMessageId == m.id }
                                Box(
                                    Modifier
                                        .animateItem()
                                        .then(
                                            if (m.id == activeMatchId) {
                                                Modifier.background(GoColors.AccentSoft, RoundedCornerShape(GoShape.M))
                                            } else Modifier,
                                        ),
                                ) {
                                    MessageRow(
                                        m = m,
                                        isStreaming = m.id == ui.streamingId,
                                        streamText = if (m.id == ui.streamingId) ui.streamingText else "",
                                        task = task,
                                        steps = task?.let { ui.agentSteps[it.id] }.orEmpty(),
                                        onActions = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); actionsFor = m },
                                        onRetry = { vm.regenerate(m.id) },
                                        onCopied = { toast("Copied") },
                                        onApprove = { task?.let { vm.approvePlan(it.id) } },
                                        onReject = { task?.let { vm.rejectPlan(it.id) } },
                                        onResume = { task?.let { vm.resumeAgent(it.id) } },
                                        onCancelAgent = { vm.stop() },
                                    )
                                }
                            }
                        }
                    }
                    if (showThinking) item(key = "thinking") { ThinkingDots() }
                }
            }

            // shown once the user has scrolled away from the latest message
            val canScrollDown by remember { derivedStateOf { listState.canScrollForward } }
            if (!followBottom && canScrollDown) {
                Surface(
                    onClick = { followBottom = true; scope.launch { scrollToBottom() } },
                    shape = CircleShape,
                    color = GoColors.SurfaceTop,
                    contentColor = GoColors.Text,
                    shadowElevation = 6.dp,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp).size(40.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.KeyboardArrowDown, "Jump to latest", modifier = Modifier.size(22.dp))
                    }
                }
            }
        }

        // ── composer ─────────────────────────────────────────────
        val canSend = input.isNotBlank() || attachments.isNotEmpty()
        val modelVision = ui.models.find { it.id == ui.model }?.vision ?: GoCatalog.supportsVision(ui.model)
        var addMenu by remember { mutableStateOf(false) }
        Surface(
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 10.dp, end = 10.dp, top = 4.dp, bottom = 10.dp),
            shape = RoundedCornerShape(26.dp),
            color = GoColors.Surface,
        ) {
            Column {
                if (ui.agentMode || attachments.isNotEmpty()) {
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = 12.dp, end = 12.dp, top = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (ui.agentMode) {
                            ComposerChip(
                                icon = Icons.Default.Checklist, label = "Agent", accent = true,
                                removeLabel = "Turn off agent mode", onRemove = { vm.setAgentMode(false) },
                            )
                        }
                        attachments.forEachIndexed { i, a ->
                            ComposerChip(
                                icon = if (a.imageBase64 != null) Icons.Default.Image else Icons.Default.Description,
                                label = a.name, accent = false,
                                removeLabel = "Remove ${a.name}",
                                onRemove = { attachments = attachments.toMutableList().also { it.removeAt(i) } },
                            )
                        }
                    }
                }
                Row(Modifier.padding(4.dp), verticalAlignment = Alignment.Bottom) {
                    Box {
                        IconButton(onClick = { addMenu = true }) {
                            Icon(Icons.Default.Add, "Attach or switch mode", tint = GoColors.TextDim, modifier = Modifier.size(22.dp))
                        }
                        DropdownMenu(expanded = addMenu, onDismissRequest = { addMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("Attach file") },
                                leadingIcon = { Icon(Icons.Default.AttachFile, null) },
                                onClick = { addMenu = false; filePicker.launch(arrayOf("text/*", "application/json", "application/xml", "*/*")) },
                            )
                            if (modelVision) {
                                DropdownMenuItem(
                                    text = { Text("Attach image") },
                                    leadingIcon = { Icon(Icons.Default.Image, null) },
                                    onClick = { addMenu = false; imagePicker.launch("image/*") },
                                )
                            }
                            HorizontalDivider(color = GoColors.Line)
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text("Agent mode")
                                        Text("Plan, run steps, verify", style = GoType.Caption)
                                    }
                                },
                                leadingIcon = { Icon(Icons.Default.Checklist, null) },
                                trailingIcon = {
                                    Switch(
                                        checked = ui.agentMode, onCheckedChange = null,
                                        modifier = Modifier.scale(0.8f),
                                        colors = SwitchDefaults.colors(checkedTrackColor = GoColors.Accent, checkedThumbColor = GoColors.OnAccent),
                                    )
                                },
                                onClick = { addMenu = false; vm.setAgentMode(!ui.agentMode) },
                            )
                        }
                    }
                    TextField(
                        value = input,
                        onValueChange = { input = it },
                        modifier = Modifier.weight(1f).focusRequester(composerFocus),
                        placeholder = {
                            Text(
                                if (ui.agentMode) "Describe the task" else "Message",
                                style = GoType.Body.copy(color = GoColors.TextFaint),
                            )
                        },
                        textStyle = GoType.Body,
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = androidx.compose.ui.graphics.Color.Transparent,
                            unfocusedContainerColor = androidx.compose.ui.graphics.Color.Transparent,
                            disabledContainerColor = androidx.compose.ui.graphics.Color.Transparent,
                            focusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                            unfocusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                            cursorColor = GoColors.Accent,
                        ),
                        maxLines = 6,
                        keyboardOptions = KeyboardOptions(
                            imeAction = ImeAction.Default,
                            capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Sentences,
                        ),
                    )
                    Box(Modifier.padding(bottom = 6.dp, end = 4.dp)) {
                        if (streaming) {
                            FilledIconButton(
                                onClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); vm.stop() },
                                modifier = Modifier.size(40.dp),
                                colors = IconButtonDefaults.filledIconButtonColors(containerColor = GoColors.SurfaceTop),
                            ) { Icon(Icons.Default.Stop, "Stop reply", tint = GoColors.Text, modifier = Modifier.size(18.dp)) }
                        } else {
                            FilledIconButton(
                                onClick = {
                                    if (canSend) {
                                        vm.send(input, attachments)
                                        input = ""; attachments = emptyList(); followBottom = true
                                    }
                                },
                                enabled = canSend,
                                modifier = Modifier.size(40.dp),
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor = GoColors.Accent,
                                    contentColor = GoColors.OnAccent,
                                    disabledContainerColor = GoColors.SurfaceHigh,
                                    disabledContentColor = GoColors.TextFaint,
                                ),
                            ) { Icon(Icons.Default.ArrowUpward, "Send", modifier = Modifier.size(20.dp)) }
                        }
                    }
                }
            }
        }
    }

    SnackbarHost(
        hostState = snack,
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .imePadding()
            .navigationBarsPadding()
            .padding(bottom = 84.dp, start = 16.dp, end = 16.dp),
    ) { data ->
        Snackbar(
            data,
            shape = RoundedCornerShape(12.dp),
            containerColor = GoColors.SurfaceHigh,
            contentColor = GoColors.Text,
            actionColor = GoColors.Accent,
        )
    }
    }

    // ── model picker ─────────────────────────────────────────────
    if (modelSheet) {
        ModalBottomSheet(
            onDismissRequest = { modelSheet = false; regenTarget = null },
            containerColor = GoColors.Surface,
            dragHandle = { BottomSheetDefaults.DragHandle(color = GoColors.LineStrong) },
        ) {
            Column(Modifier.padding(bottom = 16.dp)) {
                GoSheetHeader(
                    if (regenTarget != null) "Retry with another model" else "Choose a model",
                    if (regenTarget != null) "The reply is generated again with the model you pick." else null,
                )
                var q by remember(modelSheet) { mutableStateOf("") }
                GoField(
                    value = q,
                    onValueChange = { q = it },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    placeholder = "Search ${ui.models.size} models",
                    textStyle = GoType.BodyDim.copy(color = GoColors.Text),
                    leading = { Icon(Icons.Default.Search, null, modifier = Modifier.size(20.dp)) },
                    singleLine = true,
                )
                val groups = ui.models
                    .filter { q.isBlank() || it.id.contains(q.trim(), ignoreCase = true) }
                    .groupBy { it.id.substringBefore('-') }
                if (groups.isEmpty()) {
                    Text(
                        if (ui.models.isEmpty()) "No models loaded yet. Check your connection and refresh in Settings."
                        else "No model matches \u201c${q.trim()}\u201d.",
                        style = GoType.BodySmall,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
                    )
                }
                LazyColumn(Modifier.heightIn(max = 440.dp)) {
                    groups.forEach { (family, models) ->
                        item(key = "h-$family") {
                            Text(
                                family.uppercase(), style = GoType.Overline,
                                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 14.dp, bottom = 4.dp),
                            )
                        }
                        items(models, key = { it.id }) { m ->
                            val selected = m.id == ui.model
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp)
                                    .clip(RoundedCornerShape(GoShape.M))
                                    .background(if (selected) GoColors.SurfaceHigh else GoColors.Surface)
                                    .clickable(role = Role.Button) {
                                        regenTarget?.let { vm.regenerate(it.id, m.id) } ?: vm.selectModel(m.id)
                                        regenTarget = null; modelSheet = false
                                    }
                                    .padding(horizontal = 16.dp, vertical = 13.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(m.id, style = GoType.Mono, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (m.vision) {
                                    Text(
                                        "Images", style = GoType.CaptionStrong,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(GoShape.Xs))
                                            .background(GoColors.SurfaceTop)
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                                if (selected) {
                                    Spacer(Modifier.width(10.dp))
                                    Icon(Icons.Default.Check, "Selected", tint = GoColors.Accent, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // ── message actions sheet ────────────────────────────────────
    if (actionsFor != null) {
        val m = actionsFor!!
        val clipboard = LocalClipboardManager.current
        val isUserMsg = m.role == "user"
        ModalBottomSheet(
            onDismissRequest = { actionsFor = null },
            containerColor = GoColors.Surface,
            dragHandle = { BottomSheetDefaults.DragHandle(color = GoColors.LineStrong) },
        ) {
            Column(Modifier.padding(bottom = 24.dp)) {
                GoSheetHeader(
                    if (isUserMsg) "Your message" else m.model.ifBlank { "Reply" },
                    m.content.lineSequence()
                        .map { it.trim().trimStart('#', '>', '-', '*', ' ').replace("`", "").replace("**", "") }
                        .firstOrNull { it.isNotBlank() && !it.startsWith("```") }?.take(120),
                )
                GoSheetAction(Icons.Default.ContentCopy, "Copy") {
                    clipboard.setText(AnnotatedString(m.content)); actionsFor = null; toast("Copied")
                }
                GoSheetAction(Icons.Default.Share, "Share") {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"; putExtra(Intent.EXTRA_TEXT, m.content)
                    }
                    ctx.startActivity(Intent.createChooser(send, "Share")); actionsFor = null
                }
                GoSheetAction(Icons.Default.FormatQuote, "Quote in reply") {
                    val excerpt = m.content.trim().lines().take(4).joinToString("\n").take(280)
                    input = "> " + excerpt.replace("\n", "\n> ") + "\n\n" + input
                    actionsFor = null
                    scope.launch { delay(80); composerFocus.requestFocus(); keyboard?.show() }
                }
                if (isUserMsg && !streaming) {
                    GoSheetAction(Icons.Default.Edit, "Edit and resend") {
                        editing = m; editText = m.content; actionsFor = null
                    }
                }
                if (!isUserMsg && !streaming) {
                    GoSheetAction(Icons.Default.Refresh, "Regenerate") {
                        vm.regenerate(m.id); actionsFor = null
                    }
                    GoSheetAction(Icons.Default.SwapHoriz, "Retry with another model") {
                        regenTarget = m; modelSheet = true; actionsFor = null
                    }
                }
                if (m.status == "DONE") {
                    GoSheetAction(Icons.Default.CallSplit, "Branch into a new chat") {
                        vm.forkFrom(m.id); actionsFor = null
                    }
                }
                if (!streaming) {
                    HorizontalDivider(Modifier.padding(vertical = 4.dp), color = GoColors.Line)
                    GoSheetAction(Icons.Default.Delete, "Delete this and everything after", GoColors.Error) {
                        vm.deleteFromHere(m.id); actionsFor = null
                    }
                }
            }
        }
    }

    editing?.let { e ->
        GoDialog(
            title = "Edit message",
            message = "Replies after this message are replaced.",
            onDismiss = { editing = null },
            actions = {
                TextButton(onClick = { editing = null }) { Text("Cancel", color = GoColors.TextDim) }
                TextButton(
                    onClick = { vm.editAndResend(e.id, editText); editing = null },
                    enabled = editText.isNotBlank() && !streaming,
                ) { Text("Resend", color = if (editText.isNotBlank()) GoColors.Accent else GoColors.TextFaint) }
            },
        ) {
            GoField(
                value = editText,
                onValueChange = { editText = it },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3, maxLines = 10,
                textStyle = GoType.BodyDim.copy(color = GoColors.Text),
            )
        }
    }
}

@Composable
private fun ComposerChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    accent: Boolean,
    removeLabel: String,
    onRemove: () -> Unit,
) {
    val fg = if (accent) GoColors.Accent else GoColors.TextDim
    Row(
        Modifier
            .clip(RoundedCornerShape(GoShape.S))
            .background(if (accent) GoColors.AccentSoft else GoColors.SurfaceHigh)
            .padding(start = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = fg, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, style = GoType.CaptionStrong.copy(color = fg, fontSize = 13.sp), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 160.dp))
        Box(
            Modifier
                .size(32.dp)
                .clickable(role = Role.Button, onClickLabel = removeLabel, onClick = onRemove)
                .semantics { contentDescription = removeLabel },
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Default.Close, null, tint = fg, modifier = Modifier.size(14.dp)) }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun MessageRow(
    m: MessageEntity,
    isStreaming: Boolean,
    streamText: String,
    task: AgentTask?,
    steps: List<AgentStep>,
    onActions: () -> Unit,
    onRetry: () -> Unit,
    onCopied: () -> Unit,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    onResume: () -> Unit,
    onCancelAgent: () -> Unit,
) {
    val isUser = m.role == "user"
    val clipboard = LocalClipboardManager.current
    var expandRun by remember(m.id) { mutableStateOf(false) }
    var viewingImage by remember { mutableStateOf<Pair<Bitmap, String>?>(null) }
    viewingImage?.let { (bmp, name) ->
        BasicAlertDialog(onDismissRequest = { viewingImage = null }) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = GoColors.Bg,
            ) {
                Column {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            name, style = GoType.MonoDim, maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(start = 10.dp),
                        )
                        GoIconButton(Icons.Default.Close, "close", onClick = { viewingImage = null }, size = 18)
                    }
                    androidx.compose.foundation.Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = name,
                        contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                    )
                }
            }
        }
    }
    Column(Modifier.fillMaxWidth()) {
        if (isUser) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Column(
                    Modifier
                        .padding(start = 48.dp)
                        .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 6.dp))
                        .background(GoColors.UserBubble)
                        .combinedClickable(onClick = {}, onLongClickLabel = "Message options", onLongClick = onActions)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    val atts = remember(m.attachmentsJson) {
                        runCatching {
                            ATTACHMENT_JSON.decodeFromString<List<Attachment>>(m.attachmentsJson)
                        }.getOrDefault(emptyList())
                    }
                    atts.forEach { a ->
                        val image by produceState<Bitmap?>(null, a.imageBase64) {
                            value = a.imageBase64?.let { raw ->
                                withContext(Dispatchers.Default) {
                                    runCatching {
                                        val bytes = Base64.decode(raw.substringAfter(','), Base64.DEFAULT)
                                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                                    }.getOrNull()
                                }
                            }
                        }
                        val bmp = image
                        if (bmp != null) {
                            androidx.compose.foundation.Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = a.name,
                                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                modifier = Modifier
                                    .padding(bottom = 6.dp)
                                    .sizeIn(maxWidth = 240.dp, maxHeight = 280.dp)
                                    .clip(RoundedCornerShape(GoShape.M))
                                    .clickable { viewingImage = bmp to a.name },
                            )
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 4.dp)) {
                                Icon(
                                    if (a.imageBase64 != null) Icons.Default.Image else Icons.Default.Description,
                                    null, tint = GoColors.TextDim, modifier = Modifier.size(15.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(a.name, style = GoType.CaptionStrong.copy(fontSize = 13.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    if (m.content.isNotBlank()) {
                        SelectionContainer { Text(m.content, style = GoType.Body) }
                    }
                }
            }
        } else {
            // assistant: flat full-width reply, no card chrome
            Column(
                Modifier
                    .fillMaxWidth()
                    .combinedClickable(onClick = {}, onLongClickLabel = "Reply options", onLongClick = onActions)
                    .semantics { if (isStreaming) liveRegion = LiveRegionMode.Polite }
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                if (task != null) {
                    if (task.status != AgentTaskStatus.DONE.name) {
                        AgentTimeline(task, steps, onApprove, onReject, onResume, onCancelAgent)
                        Spacer(Modifier.height(6.dp))
                    } else if (steps.isNotEmpty()) {
                        RunSummary(task, steps.size, expandRun) { expandRun = !expandRun }
                        if (expandRun) {
                            Spacer(Modifier.height(6.dp))
                            AgentTimeline(task, steps, onApprove, onReject, onResume, onCancelAgent)
                        }
                        Spacer(Modifier.height(4.dp))
                    }
                }
                when (m.status) {
                    "ERROR" -> {
                        if (task == null || task.status != AgentTaskStatus.FAILED.name) {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(GoShape.M))
                                    .background(GoColors.ErrorSoft)
                                    .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Default.ErrorOutline, null, tint = GoColors.Error, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    if (m.content.isBlank()) "Couldn't get a reply." else m.content,
                                    style = GoType.BodySmall.copy(color = GoColors.Text),
                                    modifier = Modifier.weight(1f).padding(vertical = 6.dp),
                                )
                                TextButton(onClick = onRetry) { Text("Retry", color = GoColors.Error) }
                            }
                        }
                    }
                    else -> {
                        val text = if (isStreaming) streamText else m.content
                        val showText = text.isNotBlank() &&
                            (task == null || task.phase == AgentPhase.REPORT.name || task.status == AgentTaskStatus.DONE.name)
                        if (showText) MarkdownText(text, onCopied = { onCopied() })
                        if (m.status == "INTERRUPTED") RetryChip("Stopped. Retry", onRetry)
                    }
                }
                if (!isStreaming && m.status != "ERROR" && m.content.isNotBlank()) {
                    Row(
                        Modifier.offset(x = (-12).dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MetaAction(Icons.Default.ContentCopy, "Copy reply") {
                            clipboard.setText(AnnotatedString(m.content)); onCopied()
                        }
                        MetaAction(Icons.Default.Refresh, "Regenerate", onRetry)
                        MetaAction(Icons.Default.MoreHoriz, "More actions", onActions)
                        Text(
                            buildString {
                                append(formatStamp(m.createdAt))
                                if (m.tokensOut > 0) append(" · ${m.tokensOut} tokens")
                                if (m.latencyMs > 0) append(" · ${"%.1f".format(m.latencyMs / 1000f)}s")
                            },
                            style = GoType.Caption,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RetryChip(label: String, onRetry: () -> Unit) {
    Row(
        Modifier
            .padding(top = 8.dp)
            .clip(RoundedCornerShape(GoShape.Pill))
            .background(GoColors.Surface)
            .clickable(role = Role.Button, onClick = onRetry)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Default.Refresh, null, tint = GoColors.TextDim, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, style = GoType.Label.copy(fontSize = 13.sp, color = GoColors.TextDim))
    }
}

@Composable
private fun MetaAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    IconButton(onClick = onClick, modifier = Modifier.size(40.dp)) {
        Icon(icon, label, tint = GoColors.TextFaint, modifier = Modifier.size(17.dp))
    }
}

@Composable
private fun ThinkingDots() {
    val infinite = rememberInfiniteTransition(label = "dots")
    Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        repeat(3) { i ->
            val alpha by infinite.animateFloat(
                initialValue = 0.25f, targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(600, delayMillis = i * 180, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "d$i",
            )
            Box(Modifier.size(7.dp).alpha(alpha).background(GoColors.TextDim, CircleShape))
        }
    }
}

@Composable
private fun EmptyState(model: String, onPickModel: () -> Unit, onStarter: (String) -> Unit) {
    // bottom-anchored near the composer, scrollable when the keyboard leaves little room
    BoxWithConstraints(Modifier.fillMaxSize()) {
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .heightIn(min = maxHeight)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.Bottom,
    ) {
        Text("Model", style = GoType.Overline, modifier = Modifier.padding(start = 4.dp))
        Spacer(Modifier.height(6.dp))
        Row(
            Modifier
                .clip(RoundedCornerShape(GoShape.Pill))
                .background(GoColors.Surface)
                .clickable(role = Role.Button, onClickLabel = "Change model", onClick = onPickModel)
                .padding(start = 14.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(model.ifBlank { "Choose a model" }, style = GoType.Mono)
            Spacer(Modifier.width(4.dp))
            Icon(Icons.Default.KeyboardArrowDown, null, tint = GoColors.TextDim, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.height(28.dp))
        Text("Start with", style = GoType.Overline, modifier = Modifier.padding(start = 4.dp))
        Spacer(Modifier.height(8.dp))
        Column(Modifier.clip(RoundedCornerShape(GoShape.L)).background(GoColors.Surface)) {
            STARTERS.forEachIndexed { i, s ->
                if (i > 0) HorizontalDivider(Modifier.padding(start = 16.dp), color = GoColors.Line)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Button) { onStarter(s) }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(s.trim().removeSuffix(":"), style = GoType.Label.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Normal), modifier = Modifier.weight(1f))
                    Icon(Icons.Default.NorthEast, null, tint = GoColors.TextFaint, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
    }
}

private fun formatStamp(ts: Long): String =
    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(ts))

private sealed interface ChatRowItem {
    data object LoadEarlier : ChatRowItem
    data class Day(val label: String) : ChatRowItem
    data class Msg(val m: MessageEntity) : ChatRowItem
}

@Composable
private fun DaySeparator(label: String) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(Modifier.weight(1f))
        Text(label, style = GoType.CaptionStrong.copy(color = GoColors.TextFaint), modifier = Modifier.padding(vertical = 6.dp))
        Spacer(Modifier.weight(1f))
    }
}

private val DAY_FMT = SimpleDateFormat("yyyy-MM-dd", Locale.US)

private fun dayKey(ts: Long): String = DAY_FMT.format(Date(ts))

private fun dayLabel(key: String): String {
    val now = System.currentTimeMillis()
    if (key == dayKey(now)) return "Today"
    if (key == dayKey(now - 86_400_000)) return "Yesterday"
    return runCatching {
        val d = DAY_FMT.parse(key)!!
        val thisYear = SimpleDateFormat("yyyy", Locale.US).format(Date(now))
        SimpleDateFormat(if (key.take(4) == thisYear) "EEE, MMM d" else "MMM d, yyyy", Locale.getDefault()).format(d)
    }.getOrDefault(key)
}
