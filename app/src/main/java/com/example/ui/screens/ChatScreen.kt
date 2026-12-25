package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.PostAdd
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.ConnectionState
import com.example.data.GenerationParams
import com.example.data.MessageRole
import com.example.data.PreviewBgMode
import com.example.data.PromptPresets
import com.example.data.PromptSuggestion
import com.example.data.ServerPresetType
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ServerProfileEntity
import com.example.data.local.SpriteEntity
import com.example.data.update.UpdateState
import com.example.ui.SpriteChatUiState
import com.example.ui.components.CompactUpdateBanner
import com.example.ui.components.PixelArtView
import com.example.ui.components.PromptComposer
import com.example.ui.theme.SilkscreenFontFamily
import com.example.ui.theme.StatusAmber
import java.io.File
import java.util.Locale

@Composable
fun ChatScreen(
    state: SpriteChatUiState,
    onSelectServer: (Long) -> Unit,
    onOpenHistory: () -> Unit,
    onNewChat: () -> Unit,
    onToggleTheme: () -> Unit,
    onCycleBgMode: () -> Unit,
    onGoToServers: () -> Unit,
    onPromptChange: (String) -> Unit,
    onApplySuggestion: (PromptSuggestion) -> Unit,
    onToggleParams: () -> Unit,
    onParamsChange: ((GenerationParams) -> GenerationParams) -> Unit,
    onPickReference: () -> Unit,
    onClearReference: () -> Unit,
    onSend: () -> Unit,
    onCancel: () -> Unit,
    onRetryMessage: (ChatMessageEntity) -> Unit,
    onEditMessage: (ChatMessageEntity) -> Unit,
    onDeleteMessage: (ChatMessageEntity) -> Unit,
    onInspectSprite: (SpriteEntity) -> Unit,
    onVariation: (SpriteEntity) -> Unit,
    onExportSprite: (SpriteEntity) -> Unit,
    onExportSpriteSheet: (List<SpriteEntity>) -> Unit,
    onShareSprite: (SpriteEntity) -> Unit,
    onCopiedMessage: (String) -> Unit,
    onUpdateAction: () -> Unit,
    onDismissUpdateBanner: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val clipboard = LocalClipboardManager.current
    var serverMenuOpen by remember { mutableStateOf(false) }

    fun copyToClipboard(text: String, toast: String) {
        clipboard.setText(AnnotatedString(text))
        onCopiedMessage(toast)
    }

    LaunchedEffect(state.messages.size, state.isGenerating) {
        val target = state.messages.size + if (state.isGenerating) 1 else 0
        if (target > 0) {
            listState.animateScrollToItem(target - 1)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Studio Top Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    IconButton(
                        onClick = onOpenHistory,
                        modifier = Modifier.testTag("history_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Forum,
                            contentDescription = stringResource(R.string.cd_chat_history),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Box {
                        val activeServer = state.activeServer
                        val status = state.activeServerStatus
                        val dotColor = when (status.state) {
                            ConnectionState.ONLINE -> MaterialTheme.colorScheme.primary
                            ConnectionState.OFFLINE -> MaterialTheme.colorScheme.error
                            ConnectionState.CHECKING, ConnectionState.UNKNOWN -> StatusAmber
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { serverMenuOpen = true }
                                .testTag("model_switcher_pill"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(dotColor),
                                )
                                Column {
                                    Text(
                                        text = activeServer?.name ?: "Нет сервера",
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = when (status.state) {
                                            ConnectionState.ONLINE -> status.latencyMs?.let { "${it} мс • в сети" } ?: "в сети"
                                            ConnectionState.OFFLINE -> "недоступен"
                                            ConnectionState.CHECKING -> "проверка..."
                                            ConnectionState.UNKNOWN -> activeServer?.presetEnum?.badge ?: "настройте IP"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = serverMenuOpen,
                            onDismissRequest = { serverMenuOpen = false },
                        ) {
                            state.servers.forEach { srv ->
                                val st = state.serverStatuses[srv.id]?.state ?: ConnectionState.UNKNOWN
                                DropdownMenuItem(
                                    text = {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            val dc = when (st) {
                                                ConnectionState.ONLINE -> MaterialTheme.colorScheme.primary
                                                ConnectionState.OFFLINE -> MaterialTheme.colorScheme.error
                                                else -> StatusAmber
                                            }
                                            Box(
                                                Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(dc)
                                            )
                                            Column {
                                                Text(srv.name, style = MaterialTheme.typography.titleSmall)
                                                Text(
                                                    srv.baseUrl,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    },
                                    onClick = {
                                        onSelectServer(srv.id)
                                        serverMenuOpen = false
                                    },
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Настроить серверы ПК…") },
                                leadingIcon = { Icon(Icons.Rounded.Dns, null, Modifier.size(18.dp)) },
                                onClick = {
                                    serverMenuOpen = false
                                    onGoToServers()
                                },
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onToggleTheme) {
                        Icon(
                            imageVector = if (state.darkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = stringResource(R.string.cd_theme_toggle),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(
                        onClick = onNewChat,
                        modifier = Modifier.testTag("new_chat_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PostAdd,
                            contentDescription = stringResource(R.string.cd_new_chat),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }

        if (!state.updateBannerDismissed &&
            (state.updateState is UpdateState.UpdateAvailable ||
                state.updateState is UpdateState.ReadyToInstall ||
                state.updateState is UpdateState.Downloading)
        ) {
            CompactUpdateBanner(
                updateState = state.updateState,
                onAction = onUpdateAction,
                onDismiss = onDismissUpdateBanner,
            )
        }

        // Chat Feed or Hero Welcome State
        if (state.messages.isEmpty() && !state.isGenerating) {
            EmptyChatWelcome(
                activeServer = state.activeServer,
                onApplySuggestion = onApplySuggestion,
                onGoToServers = onGoToServers,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            )
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(state.messages, key = { it.id }) { msg ->
                    when (msg.roleEnum) {
                        MessageRole.USER -> UserMessageBubble(
                            msg = msg,
                            onCopy = { copyToClipboard(msg.text, "Сообщение скопировано") },
                            onEdit = { onEditMessage(msg) },
                            onRetry = { onRetryMessage(msg) },
                            onDelete = { onDeleteMessage(msg) },
                        )

                        MessageRole.MODEL -> ModelSpritesBubble(
                            message = msg,
                            sprites = state.sessionSpritesByMessage[msg.id].orEmpty(),
                            bgMode = state.previewBgMode,
                            darkTheme = state.darkTheme,
                            onCycleBg = onCycleBgMode,
                            onInspect = onInspectSprite,
                            onVariation = onVariation,
                            onExport = onExportSprite,
                            onExportSheet = onExportSpriteSheet,
                            onShare = onShareSprite,
                            onCopyPrompt = {
                                val textToCopy = msg.effectivePrompt.ifBlank {
                                    state.sessionSpritesByMessage[msg.id]?.firstOrNull()?.prompt ?: msg.text
                                }
                                copyToClipboard(textToCopy, "Промпт скопирован")
                            },
                            onCopyFull = {
                                val full = buildString {
                                    appendLine("Модель: ${msg.serverName}")
                                    appendLine("Промпт: ${msg.effectivePrompt.ifBlank { msg.text }}")
                                    append("Параметры: ${msg.width}×${msg.height}, ${msg.steps} ш., CFG ${String.format(Locale.US, "%.1f", msg.guidanceScale)}")
                                    msg.seed?.let { append(", seed $it") }
                                }
                                copyToClipboard(full, "Ответ и параметры скопированы")
                            },
                            onDelete = { onDeleteMessage(msg) },
                        )

                        MessageRole.ERROR -> ErrorMessageBubble(
                            message = msg,
                            onCopyError = { copyToClipboard(msg.text, "Текст ошибки скопирован") },
                            onRetry = { onRetryMessage(msg) },
                            onGoToServers = onGoToServers,
                            onDelete = { onDeleteMessage(msg) },
                        )
                    }
                }
                if (state.isGenerating) {
                    item(key = "generating_indicator") {
                        GeneratingPulseCard(
                            serverName = state.activeServer?.name ?: "ПК",
                            size = state.params.size,
                            steps = state.params.steps,
                            modeLabel = state.params.mode.label,
                        )
                    }
                }
            }
        }

        // Prompt Composer
        PromptComposer(
            promptText = state.promptText,
            params = state.params,
            paramsExpanded = state.paramsExpanded,
            isGenerating = state.isGenerating,
            activeServer = state.activeServer,
            referencePath = state.referencePath,
            hasInpaintMask = state.inpaintMaskBytes != null,
            onPromptChange = onPromptChange,
            onToggleParams = onToggleParams,
            onParamsChange = onParamsChange,
            onPickReference = onPickReference,
            onClearReference = onClearReference,
            onSend = onSend,
            onCancel = onCancel,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EmptyChatWelcome(
    activeServer: ServerProfileEntity?,
    onApplySuggestion: (PromptSuggestion) -> Unit,
    onGoToServers: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_studio_hero_1798199622383)
    } else null

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f),
                ) {
                    AsyncImage(
                        model = R.drawable.img_studio_hero_1798199622383,
                        contentDescription = stringResource(R.string.cd_hero_banner),
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0f to Color.Transparent,
                                    0.55f to Color.Black.copy(alpha = 0.25f),
                                    1f to Color(0xFF0A0D14).copy(alpha = 0.90f),
                                )
                            ),
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "SPRITECHAT",
                            fontFamily = SilkscreenFontFamily,
                            style = MaterialTheme.typography.titleLarge,
                            color = Color(0xFF3CE6A4),
                        )
                        Text(
                            text = "Спрайты, 4/8 направлений, анимация, тайлсеты и маска Inpaint",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.92f),
                        )
                    }
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = activeServer?.name ?: "LiliPixel / NgenSprite",
                            style = MaterialTheme.typography.titleSmall,
                            color = when (activeServer?.presetEnum) {
                                ServerPresetType.NGENSPRITE -> MaterialTheme.colorScheme.secondary
                                ServerPresetType.LILIPIXEL -> MaterialTheme.colorScheme.tertiary
                                else -> MaterialTheme.colorScheme.primary
                            },
                        )
                        Text(
                            text = "Адрес: ${activeServer?.baseUrl ?: "не указан"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    OutlinedButton(
                        onClick = onGoToServers,
                        modifier = Modifier.height(48.dp),
                    ) {
                        Text("Настроить")
                    }
                }
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Быстрые шаблоны (как в PixelLab)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PromptPresets.items.forEach { preset ->
                        SuggestionChip(
                            onClick = { onApplySuggestion(preset) },
                            label = { Text(preset.label, style = MaterialTheme.typography.labelLarge) },
                            icon = {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun UserMessageBubble(
    msg: ChatMessageEntity,
    onCopy: () -> Unit,
    onEdit: () -> Unit,
    onRetry: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.End,
    ) {
        Box {
            Surface(
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 6.dp, bottomStart = 20.dp, bottomEnd = 20.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                modifier = Modifier
                    .widthIn(max = 310.dp)
                    .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 6.dp, bottomStart = 20.dp, bottomEnd = 20.dp))
                    .combinedClickable(
                        onClick = {},
                        onLongClick = { menuOpen = true },
                    ),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (msg.referencePath != null && File(msg.referencePath).exists()) {
                        AsyncImage(
                            model = File(msg.referencePath),
                            contentDescription = stringResource(R.string.cd_attach_reference),
                            modifier = Modifier
                                .size(96.dp)
                                .clip(RoundedCornerShape(10.dp)),
                            contentScale = ContentScale.Crop,
                        )
                    }
                    SelectionContainer {
                        Text(
                            text = msg.text,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    Text(
                        text = "${msg.width}×${msg.height} • ${msg.steps} ш. • CFG ${
                            String.format(Locale.US, "%.1f", msg.guidanceScale)
                        }" + (msg.seed?.let { " • seed $it" } ?: " • seed авто"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
            ) {
                DropdownMenuItem(
                    text = { Text("Копировать") },
                    leadingIcon = { Icon(Icons.Rounded.ContentCopy, null, Modifier.size(18.dp)) },
                    onClick = { menuOpen = false; onCopy() },
                )
                DropdownMenuItem(
                    text = { Text("Изменить промпт") },
                    leadingIcon = { Icon(Icons.Rounded.Edit, null, Modifier.size(18.dp)) },
                    onClick = { menuOpen = false; onEdit() },
                )
                DropdownMenuItem(
                    text = { Text("Повторить генерацию") },
                    leadingIcon = { Icon(Icons.Rounded.Refresh, null, Modifier.size(18.dp)) },
                    onClick = { menuOpen = false; onRetry() },
                )
                DropdownMenuItem(
                    text = { Text("Удалить", color = MaterialTheme.colorScheme.error) },
                    leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error) },
                    onClick = { menuOpen = false; onDelete() },
                )
            }
        }

        // ChatGPT-style compact action icons below user bubble
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            IconButton(
                onClick = onCopy,
                modifier = Modifier.testTag("copy_user_msg_${msg.id}"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = "Копировать сообщение",
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onEdit) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = "Изменить промпт",
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ModelSpritesBubble(
    message: ChatMessageEntity,
    sprites: List<SpriteEntity>,
    bgMode: PreviewBgMode,
    darkTheme: Boolean,
    onCycleBg: () -> Unit,
    onInspect: (SpriteEntity) -> Unit,
    onVariation: (SpriteEntity) -> Unit,
    onExport: (SpriteEntity) -> Unit,
    onExportSheet: (List<SpriteEntity>) -> Unit,
    onShare: (SpriteEntity) -> Unit,
    onCopyPrompt: () -> Unit,
    onCopyFull: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start,
    ) {
        Box {
            Surface(
                shape = RoundedCornerShape(topStart = 6.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .widthIn(max = 330.dp)
                    .combinedClickable(
                        onClick = {},
                        onLongClick = { menuOpen = true },
                    ),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = message.serverName.ifBlank { "Локальная модель" },
                            style = MaterialTheme.typography.labelMedium,
                            color = when (message.presetEnum) {
                                ServerPresetType.NGENSPRITE -> MaterialTheme.colorScheme.secondary
                                ServerPresetType.LILIPIXEL -> MaterialTheme.colorScheme.tertiary
                                else -> MaterialTheme.colorScheme.primary
                            },
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            message.generationTimeMs?.let { ms ->
                                Text(
                                    text = String.format(Locale.US, "%.1f с", ms / 1000f),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = onCycleBg) {
                                Icon(
                                    imageVector = Icons.Rounded.Contrast,
                                    contentDescription = stringResource(R.string.cd_toggle_bg),
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    sprites.chunked(2).forEach { rowSprites ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            rowSprites.forEach { sprite ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onInspect(sprite) },
                                ) {
                                    PixelArtView(
                                        filePath = sprite.filePath,
                                        contentDescription = sprite.prompt,
                                        bgMode = bgMode,
                                        showGrid = false,
                                        darkPalette = darkTheme,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                            if (rowSprites.size == 1 && sprites.size > 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }

                    // Spritesheet stitch action when multiple frames exist
                    if (sprites.size >= 2) {
                        OutlinedButton(
                            onClick = { onExportSheet(sprites) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("export_spritesheet_button"),
                        ) {
                            Icon(Icons.Rounded.ViewCarousel, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Склеить в спрайтшит (${sprites.size} к.)")
                        }
                    }

                    val primarySprite = sprites.firstOrNull()
                    if (primarySprite != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${primarySprite.width}×${primarySprite.height}" +
                                    (if (primarySprite.hasAlpha) " RGBA" else "") +
                                    (primarySprite.seed?.let { " • #$it" } ?: ""),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Row {
                                IconButton(onClick = onCopyPrompt) {
                                    Icon(
                                        Icons.Rounded.ContentCopy,
                                        contentDescription = "Копировать промпт",
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                IconButton(onClick = { onInspect(primarySprite) }) {
                                    Icon(
                                        Icons.Rounded.ZoomIn,
                                        contentDescription = stringResource(R.string.cd_inspect_sprite),
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                IconButton(onClick = { onVariation(primarySprite) }) {
                                    Icon(
                                        Icons.Rounded.Refresh,
                                        contentDescription = "Seed +1",
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                IconButton(onClick = { onExport(primarySprite) }) {
                                    Icon(
                                        Icons.Rounded.Download,
                                        contentDescription = stringResource(R.string.cd_save_png),
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                IconButton(onClick = { onShare(primarySprite) }) {
                                    Icon(
                                        Icons.Rounded.Share,
                                        contentDescription = stringResource(R.string.cd_share_sprite),
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
            ) {
                DropdownMenuItem(
                    text = { Text("Копировать промпт") },
                    leadingIcon = { Icon(Icons.Rounded.ContentCopy, null, Modifier.size(18.dp)) },
                    onClick = { menuOpen = false; onCopyPrompt() },
                )
                DropdownMenuItem(
                    text = { Text("Копировать с параметрами") },
                    leadingIcon = { Icon(Icons.Rounded.ContentCopy, null, Modifier.size(18.dp)) },
                    onClick = { menuOpen = false; onCopyFull() },
                )
                if (sprites.size >= 2) {
                    DropdownMenuItem(
                        text = { Text("Склеить спрайтшит") },
                        leadingIcon = { Icon(Icons.Rounded.ViewCarousel, null, Modifier.size(18.dp)) },
                        onClick = { menuOpen = false; onExportSheet(sprites) },
                    )
                }
                DropdownMenuItem(
                    text = { Text("Удалить сообщение", color = MaterialTheme.colorScheme.error) },
                    leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error) },
                    onClick = { menuOpen = false; onDelete() },
                )
            }
        }
    }
}

@Composable
private fun ErrorMessageBubble(
    message: ChatMessageEntity,
    onCopyError: () -> Unit,
    onRetry: () -> Unit,
    onGoToServers: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
        modifier = Modifier.widthIn(max = 330.dp),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = "Нет ответа от ${message.serverName.ifBlank { "ПК" }}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
                Row {
                    IconButton(onClick = onCopyError) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Копировать ошибку",
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.cd_delete),
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
            SelectionContainer {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onRetry,
                    modifier = Modifier.height(48.dp),
                ) {
                    Text("Повторить")
                }
                OutlinedButton(
                    onClick = onGoToServers,
                    modifier = Modifier.height(48.dp),
                ) {
                    Text("Настроить ПК")
                }
            }
        }
    }
}

@Composable
private fun GeneratingPulseCard(
    serverName: String,
    size: Int,
    steps: Int,
    modeLabel: String,
) {
    val transition = rememberInfiniteTransition(label = "gen_pulse")
    val pulseAlpha by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(750, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse_alpha",
    )

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
        modifier = Modifier.widthIn(max = 280.dp),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .size(18.dp)
                        .alpha(pulseAlpha),
                )
                Text(
                    text = "Генерирую на $serverName...",
                    style = MaterialTheme.typography.titleSmall,
                )
            }
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(4.dp)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            )
            Text(
                text = "$modeLabel • ${size}×${size} px • $steps шагов",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
