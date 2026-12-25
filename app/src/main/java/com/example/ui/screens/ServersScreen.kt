package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ConnectionState
import com.example.data.NgenEngine
import com.example.data.ProtocolAdapter
import com.example.data.ServerConnectionStatus
import com.example.data.ServerPresetType
import com.example.data.local.ServerProfileEntity
import com.example.ui.SpriteChatUiState
import com.example.ui.components.UpdateSettingsCard
import com.example.ui.theme.StatusAmber

@Composable
fun ServersScreen(
    state: SpriteChatUiState,
    onSelectServer: (Long) -> Unit,
    onPingServer: (ServerProfileEntity) -> Unit,
    onSaveServer: (ServerProfileEntity) -> Unit,
    onDeleteServer: (ServerProfileEntity) -> Unit,
    onOpenGuide: () -> Unit,
    onToggleAutoUpdate: (Boolean) -> Unit,
    onCheckUpdates: () -> Unit,
    onDownloadUpdate: () -> Unit,
    onInstallUpdate: () -> Unit,
    onRequestInstallPermission: () -> Unit,
    onOpenRepoUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var editingServer by remember { mutableStateOf<ServerProfileEntity?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Локальные серверы ПК",
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    Text(
                        text = "Wi-Fi LAN • NgenSprite & SD 1.5",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Button(
                    onClick = { showAddDialog = true },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("add_server_button"),
                ) {
                    Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Добавить")
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "update_card") {
                UpdateSettingsCard(
                    currentVersion = state.currentVersionName,
                    currentVersionCode = state.currentVersionCode,
                    updateState = state.updateState,
                    autoUpdateEnabled = state.autoUpdateEnabled,
                    lastCheckAt = state.lastUpdateCheckAt,
                    canInstallPackages = state.canInstallPackages,
                    onToggleAutoUpdate = onToggleAutoUpdate,
                    onCheckNow = onCheckUpdates,
                    onDownloadAndInstall = onDownloadUpdate,
                    onInstallReady = onInstallUpdate,
                    onRequestInstallPermission = onRequestInstallPermission,
                    onOpenRepo = onOpenRepoUrl,
                )
            }

            item(key = "bridge_guide_card") {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onOpenGuide() }
                        .testTag("open_bridge_guide_card"),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Terminal,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Гайд по ПК (NgenSprite / A1111)",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = "Настройка NgenSprite MCP, AUTOMATIC1111 (--api) и скрипт sd15_redmond_server.py.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }

            items(state.servers, key = { it.id }) { server ->
                val isSelected = server.id == state.activeServer?.id
                val status = state.serverStatuses[server.id] ?: ServerConnectionStatus()
                ServerProfileCard(
                    server = server,
                    isSelected = isSelected,
                    status = status,
                    canDelete = state.servers.size > 1,
                    onSelect = { onSelectServer(server.id) },
                    onPing = { onPingServer(server) },
                    onEdit = { editingServer = server },
                    onDelete = { onDeleteServer(server) },
                )
            }
        }
    }

    if (showAddDialog) {
        ServerEditorDialog(
            initial = ServerProfileEntity(
                name = "SD 1.5 + PixelArtRedmond",
                presetType = ServerPresetType.SD15_REDMOND.name,
                baseUrl = "http://192.168.1.100:7860",
                protocol = ProtocolAdapter.SD_WEBUI.name,
                generatePath = ProtocolAdapter.SD_WEBUI.defaultPath,
                healthPath = ProtocolAdapter.SD_WEBUI.defaultHealthPath,
            ),
            onDismiss = { showAddDialog = false },
            onSave = {
                onSaveServer(it)
                showAddDialog = false
            },
        )
    }

    editingServer?.let { srv ->
        ServerEditorDialog(
            initial = srv,
            onDismiss = { editingServer = null },
            onSave = {
                onSaveServer(it)
                editingServer = null
            },
        )
    }
}

@Composable
private fun ServerProfileCard(
    server: ServerProfileEntity,
    isSelected: Boolean,
    status: ServerConnectionStatus,
    canDelete: Boolean,
    onSelect: () -> Unit,
    onPing: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val accent = when (server.presetEnum) {
        ServerPresetType.NGENSPRITE -> MaterialTheme.colorScheme.secondary
        ServerPresetType.SD15_REDMOND -> StatusAmber
        ServerPresetType.CUSTOM -> MaterialTheme.colorScheme.primary
    }
    val dotColor = when (status.state) {
        ConnectionState.ONLINE -> MaterialTheme.colorScheme.primary
        ConnectionState.OFFLINE -> MaterialTheme.colorScheme.error
        ConnectionState.CHECKING, ConnectionState.UNKNOWN -> StatusAmber
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) accent else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable { onSelect() },
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(dotColor),
                    )
                    Column {
                        Text(
                            text = server.name,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${server.presetEnum.repoHint} • ${server.protocolEnum.shortName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                        )
                    }
                }
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Выбран",
                        tint = accent,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.background,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "${server.baseUrl}${server.generatePath}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            status.message?.let { msg ->
                Text(
                    text = msg + (status.latencyMs?.let { " (${it} мс)" } ?: ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = when (status.state) {
                        ConnectionState.ONLINE -> MaterialTheme.colorScheme.primary
                        ConnectionState.OFFLINE -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = onPing,
                    enabled = status.state != ConnectionState.CHECKING,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("ping_server_${server.id}"),
                ) {
                    if (status.state == ConnectionState.CHECKING) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Icon(Icons.Rounded.NetworkCheck, null, Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Text("Проверить")
                }

                Row {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.testTag("edit_server_${server.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = stringResource(R.string.cd_edit),
                        )
                    }
                    if (canDelete) {
                        IconButton(onClick = onDelete) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = stringResource(R.string.cd_delete),
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ServerEditorDialog(
    initial: ServerProfileEntity,
    onDismiss: () -> Unit,
    onSave: (ServerProfileEntity) -> Unit,
) {
    var name by remember { mutableStateOf(initial.name) }
    var preset by remember { mutableStateOf(initial.presetEnum) }
    var baseUrl by remember { mutableStateOf(initial.baseUrl) }
    var protocol by remember { mutableStateOf(initial.protocolEnum) }
    var generatePath by remember { mutableStateOf(initial.generatePath) }
    var healthPath by remember { mutableStateOf(initial.healthPath) }
    var mcpToolName by remember { mutableStateOf(initial.mcpToolName) }
    var engine by remember { mutableStateOf(initial.engine) }
    var apiKey by remember { mutableStateOf(initial.apiKey) }
    var timeoutText by remember { mutableStateOf(initial.timeoutSeconds.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initial.id == 0L) "Новый сервер ПК" else "Настройка сервера",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Название") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it },
                    label = { Text("Адрес ПК (IP:порт)") },
                    placeholder = { Text("http://192.168.1.100:7860") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = MaterialTheme.typography.labelMedium,
                )

                Text("Модель / пресет", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ServerPresetType.entries.forEach { p ->
                        FilterChip(
                            selected = preset == p,
                            onClick = { preset = p },
                            label = { Text(p.displayName, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }

                Text("Протокол API", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ProtocolAdapter.entries.forEach { proto ->
                        FilterChip(
                            selected = protocol == proto,
                            onClick = {
                                protocol = proto
                                generatePath = proto.defaultPath
                                healthPath = proto.defaultHealthPath
                            },
                            label = { Text(proto.shortName, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
                Text(
                    text = protocol.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                OutlinedTextField(
                    value = generatePath,
                    onValueChange = { generatePath = it },
                    label = { Text("Endpoint генерации") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = MaterialTheme.typography.labelMedium,
                )
                OutlinedTextField(
                    value = healthPath,
                    onValueChange = { healthPath = it },
                    label = { Text("Endpoint проверки /health") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = MaterialTheme.typography.labelMedium,
                )

                if (protocol == ProtocolAdapter.NGENSPRITE_MCP) {
                    OutlinedTextField(
                        value = mcpToolName,
                        onValueChange = { mcpToolName = it },
                        label = { Text("Имя MCP инструмента") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                if (preset == ServerPresetType.NGENSPRITE) {
                    Text("Движок по умолчанию", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        NgenEngine.entries.forEach { eng ->
                            FilterChip(
                                selected = engine == eng.id,
                                onClick = { engine = eng.id },
                                label = { Text(eng.label, style = MaterialTheme.typography.labelSmall) },
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text("Bearer-токен (необязательно)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = timeoutText,
                    onValueChange = { timeoutText = it.filter { c -> c.isDigit() }.take(3) },
                    label = { Text("Таймаут (сек)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена")
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        initial.copy(
                            name = name.trim().ifEmpty { preset.displayName },
                            presetType = preset.name,
                            baseUrl = baseUrl.trim().ifEmpty { "http://192.168.1.100:7860" },
                            protocol = protocol.name,
                            generatePath = generatePath.trim().ifEmpty { protocol.defaultPath },
                            healthPath = healthPath.trim().ifEmpty { protocol.defaultHealthPath },
                            mcpToolName = mcpToolName.trim().ifEmpty { "generate_sprite" },
                            engine = engine,
                            apiKey = apiKey.trim(),
                            timeoutSeconds = (timeoutText.toIntOrNull() ?: 180).coerceIn(15, 600),
                        )
                    )
                },
                modifier = Modifier.testTag("save_server_dialog_button"),
            ) {
                Text("Сохранить")
            }
        },
    )
}
