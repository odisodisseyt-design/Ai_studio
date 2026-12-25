package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BorderAll
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ViewModule
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.PreviewBgMode
import com.example.data.local.SpriteEntity
import java.util.Locale

@Composable
fun SpriteInspectorDialog(
    sprite: SpriteEntity,
    palette: List<Int>,
    darkTheme: Boolean,
    initialBgMode: PreviewBgMode,
    onDismiss: () -> Unit,
    onExport: (Int) -> Unit,
    onShare: (Int) -> Unit,
    onReusePrompt: () -> Unit,
    onVariation: () -> Unit,
    onOpenEditor: () -> Unit,
    onRemoveBackground: () -> Unit,
    onAddOutline: () -> Unit,
    onFlipHorizontal: () -> Unit,
    onDelete: () -> Unit,
    onCopiedMessage: (String) -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    var showGrid by remember { mutableStateOf(sprite.width <= 64) }
    var tilePreview by remember { mutableStateOf(false) }
    var bgMode by remember { mutableStateOf(initialBgMode) }
    var upscaleFactor by remember {
        mutableIntStateOf(
            when {
                sprite.width <= 16 -> 16
                sprite.width <= 32 -> 8
                sprite.width <= 64 -> 4
                else -> 1
            }
        )
    }
    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
            ) {
                // Top inspector toolbar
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
                            onClick = onDismiss,
                            modifier = Modifier.testTag("inspector_close_button"),
                        ) {
                            Icon(Icons.Rounded.Close, stringResource(R.string.cd_close))
                        }
                        Column {
                            Text(
                                text = "${sprite.width}×${sprite.height} PNG" + if (sprite.hasAlpha) " • RGBA" else " • RGB",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = sprite.modelName + (sprite.seed?.let { " • seed $it" } ?: ""),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Row {
                        IconButton(
                            onClick = { tilePreview = !tilePreview },
                            modifier = Modifier.testTag("inspector_tile_toggle"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ViewModule,
                                contentDescription = "Предпросмотр тайла 3×3",
                                tint = if (tilePreview) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(
                            onClick = { showGrid = !showGrid },
                            modifier = Modifier.testTag("inspector_grid_toggle"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GridOn,
                                contentDescription = stringResource(R.string.cd_toggle_grid),
                                tint = if (showGrid) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(
                            onClick = {
                                val modes = PreviewBgMode.entries
                                bgMode = modes[(bgMode.ordinal + 1) % modes.size]
                            },
                            modifier = Modifier.testTag("inspector_bg_toggle"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Contrast,
                                contentDescription = stringResource(R.string.cd_toggle_bg),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.testTag("inspector_delete_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = stringResource(R.string.cd_delete),
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }

                // Interactive zoomable pixel canvas (Single or 3×3 Seamless Tile Preview)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .pointerInput(Unit) {
                            detectTransformGestures { _, panChange, zoomChange, _ ->
                                val nextZoom = (zoom * zoomChange).coerceIn(1f, 6f)
                                zoom = nextZoom
                                pan = if (nextZoom <= 1.01f) Offset.Zero else pan + panChange
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (tilePreview) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .graphicsLayer(
                                    scaleX = zoom,
                                    scaleY = zoom,
                                    translationX = pan.x,
                                    translationY = pan.y,
                                ),
                        ) {
                            repeat(3) {
                                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                    repeat(3) {
                                        PixelArtView(
                                            filePath = sprite.filePath,
                                            contentDescription = sprite.prompt,
                                            bgMode = bgMode,
                                            showGrid = false,
                                            darkPalette = darkTheme,
                                            modifier = Modifier.weight(1f).fillMaxSize(),
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        PixelArtView(
                            filePath = sprite.filePath,
                            contentDescription = sprite.prompt,
                            bgMode = bgMode,
                            showGrid = showGrid,
                            darkPalette = darkTheme,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .graphicsLayer(
                                    scaleX = zoom,
                                    scaleY = zoom,
                                    translationX = pan.x,
                                    translationY = pan.y,
                                ),
                        )
                    }

                    if (zoom > 1.05f) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(10.dp)
                                .clickable {
                                    zoom = 1f
                                    pan = Offset.Zero
                                },
                        ) {
                            Text(
                                text = "${String.format(Locale.US, "%.1f", zoom)}× (сброс)",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }

                // Details, PixelLab studio tools & export panel
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                    tonalElevation = 4.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        // On-device PixelLab quick tools
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FilterChip(
                                selected = false,
                                onClick = onOpenEditor,
                                leadingIcon = { Icon(Icons.Rounded.Brush, null, Modifier.size(16.dp)) },
                                label = { Text("Редактор / Маска") },
                                modifier = Modifier.testTag("open_editor_chip"),
                            )
                            FilterChip(
                                selected = false,
                                onClick = onRemoveBackground,
                                leadingIcon = { Icon(Icons.Rounded.AutoFixHigh, null, Modifier.size(16.dp)) },
                                label = { Text("Убрать фон") },
                            )
                            FilterChip(
                                selected = false,
                                onClick = onAddOutline,
                                leadingIcon = { Icon(Icons.Rounded.BorderAll, null, Modifier.size(16.dp)) },
                                label = { Text("Обводка 1px") },
                            )
                            FilterChip(
                                selected = false,
                                onClick = onFlipHorizontal,
                                leadingIcon = { Icon(Icons.Rounded.Flip, null, Modifier.size(16.dp)) },
                                label = { Text("Отразить") },
                            )
                        }

                        // Prompt card with copy button
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = sprite.prompt,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(sprite.prompt))
                                        onCopiedMessage("Промпт скопирован")
                                    },
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, stringResource(R.string.cd_copy), Modifier.size(18.dp))
                                }
                            }
                        }

                        // Extracted palette swatches
                        if (palette.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Палитра (${palette.size} цв.) — нажмите для копирования HEX",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    palette.forEach { argb ->
                                        val hex = String.format("#%06X", 0xFFFFFF and argb)
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                            color = MaterialTheme.colorScheme.surfaceContainer,
                                            modifier = Modifier.clickable {
                                                clipboard.setText(AnnotatedString(hex))
                                                onCopiedMessage("Цвет $hex скопирован")
                                            },
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(18.dp)
                                                        .clip(CircleShape)
                                                        .background(Color(argb)),
                                                )
                                                Text(hex, style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Nearest-neighbor upscale export picker
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Экспорт PNG (без размытия): ${sprite.width * upscaleFactor}×${sprite.height * upscaleFactor}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(1, 4, 8, 16).forEach { factor ->
                                    val selected = upscaleFactor == factor
                                    FilterChip(
                                        selected = selected,
                                        onClick = { upscaleFactor = factor },
                                        leadingIcon = if (selected) {
                                            { Icon(Icons.Rounded.Check, null, Modifier.size(16.dp)) }
                                        } else null,
                                        label = { Text("${factor}×", style = MaterialTheme.typography.labelMedium) },
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = { onExport(upscaleFactor) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("inspector_export_button"),
                            ) {
                                Icon(Icons.Rounded.Download, null, Modifier.size(18.dp))
                                Spacer(Modifier.size(6.dp))
                                Text("Сохранить")
                            }
                            OutlinedButton(
                                onClick = { onShare(upscaleFactor) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("inspector_share_button"),
                            ) {
                                Icon(Icons.Rounded.Share, null, Modifier.size(18.dp))
                                Spacer(Modifier.size(6.dp))
                                Text("Поделиться")
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = onVariation,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp),
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(18.dp))
                                Spacer(Modifier.size(6.dp))
                                Text("Seed +1")
                            }
                            OutlinedButton(
                                onClick = onReusePrompt,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp),
                            ) {
                                Icon(Icons.Rounded.Replay, null, Modifier.size(18.dp))
                                Spacer(Modifier.size(6.dp))
                                Text("В чат")
                            }
                        }
                    }
                }
            }
        }
    }
}
