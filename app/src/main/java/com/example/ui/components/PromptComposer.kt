package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.AnimationAction
import com.example.data.CameraView
import com.example.data.GenerationParams
import com.example.data.NgenEngine
import com.example.data.PixelLabMode
import com.example.data.SdSampler
import com.example.data.ServerPresetType
import com.example.data.TilesetFormat
import com.example.data.local.ServerProfileEntity
import java.io.File
import java.util.Locale

@Composable
fun PromptComposer(
    promptText: String,
    params: GenerationParams,
    paramsExpanded: Boolean,
    isGenerating: Boolean,
    activeServer: ServerProfileEntity?,
    referencePath: String?,
    hasInpaintMask: Boolean,
    onPromptChange: (String) -> Unit,
    onToggleParams: () -> Unit,
    onParamsChange: ((GenerationParams) -> GenerationParams) -> Unit,
    onPickReference: () -> Unit,
    onClearReference: () -> Unit,
    onSend: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val preset = activeServer?.presetEnum ?: ServerPresetType.SD15_REDMOND
    val sizes = when (preset) {
        ServerPresetType.SD15_REDMOND -> listOf(256, 384, 512, 768)
        ServerPresetType.NGENSPRITE -> listOf(16, 32, 64, 128)
        ServerPresetType.CUSTOM -> listOf(32, 64, 128, 512)
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // PixelLab-inspired generation mode selector
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PixelLabMode.entries.forEach { mode ->
                    val selected = params.mode == mode
                    FilterChip(
                        selected = selected,
                        onClick = { onParamsChange { it.copy(mode = mode) } },
                        label = {
                            Text(mode.label, style = MaterialTheme.typography.labelMedium)
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.secondary,
                        ),
                        modifier = Modifier.testTag("mode_chip_${mode.id}"),
                    )
                }
            }

            // Contextual sub-controls for Rotate / Animate / Tileset
            AnimatedVisibility(
                visible = params.mode != PixelLabMode.SPRITE && params.mode != PixelLabMode.INPAINT,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    when (params.mode) {
                        PixelLabMode.ROTATE -> {
                            listOf(4, 8).forEach { dir ->
                                FilterChip(
                                    selected = params.directionsCount == dir,
                                    onClick = { onParamsChange { it.copy(directionsCount = dir) } },
                                    label = { Text("$dir видов", style = MaterialTheme.typography.labelSmall) },
                                )
                            }
                            CameraView.entries.forEach { view ->
                                FilterChip(
                                    selected = params.cameraView == view,
                                    onClick = { onParamsChange { it.copy(cameraView = view) } },
                                    label = { Text(view.label, style = MaterialTheme.typography.labelSmall) },
                                )
                            }
                        }

                        PixelLabMode.ANIMATE -> {
                            AnimationAction.entries.forEach { act ->
                                FilterChip(
                                    selected = params.animationAction == act,
                                    onClick = { onParamsChange { it.copy(animationAction = act) } },
                                    label = { Text(act.label, style = MaterialTheme.typography.labelSmall) },
                                )
                            }
                            listOf(2, 4, 6).forEach { f ->
                                FilterChip(
                                    selected = params.animationFrames == f,
                                    onClick = { onParamsChange { it.copy(animationFrames = f) } },
                                    label = { Text("$f к.", style = MaterialTheme.typography.labelSmall) },
                                )
                            }
                        }

                        PixelLabMode.TILESET -> {
                            TilesetFormat.entries.forEach { fmt ->
                                FilterChip(
                                    selected = params.tilesetFormat == fmt,
                                    onClick = { onParamsChange { it.copy(tilesetFormat = fmt) } },
                                    label = { Text(fmt.label, style = MaterialTheme.typography.labelSmall) },
                                )
                            }
                        }

                        else -> Unit
                    }
                }
            }

            // Compact quick-parameter strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (paramsExpanded) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .height(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onToggleParams() }
                        .testTag("params_toggle_chip"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = stringResource(R.string.cd_params_toggle),
                            modifier = Modifier.size(16.dp),
                            tint = if (paramsExpanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "${params.size}×${params.size}",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (paramsExpanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }

                sizes.forEach { sz ->
                    val selected = params.size == sz
                    FilterChip(
                        selected = selected,
                        onClick = {
                            onParamsChange { cur -> cur.copy(size = sz) }
                        },
                        label = { Text("${sz}px", style = MaterialTheme.typography.labelMedium) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary,
                        ),
                        modifier = Modifier.testTag("size_chip_$sz"),
                    )
                }

                FilterChip(
                    selected = false,
                    onClick = onToggleParams,
                    label = {
                        Text(
                            text = "${params.steps} ш. • CFG ${String.format(Locale.US, "%.1f", params.guidanceScale)}",
                            style = MaterialTheme.typography.labelMedium,
                        )
                    },
                )

                if (preset == ServerPresetType.SD15_REDMOND) {
                    FilterChip(
                        selected = params.autoTriggerWords,
                        onClick = { onParamsChange { it.copy(autoTriggerWords = !it.autoTriggerWords) } },
                        label = { Text("PixArFK", style = MaterialTheme.typography.labelMedium) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.tertiary,
                        ),
                    )
                    FilterChip(
                        selected = false,
                        onClick = onToggleParams,
                        label = {
                            Text(
                                text = "LoRA ${String.format(Locale.US, "%.1f", params.loraWeight)}",
                                style = MaterialTheme.typography.labelMedium,
                            )
                        },
                    )
                }
            }

            // Expandable full generation controls
            AnimatedVisibility(
                visible = paramsExpanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Шаги: ${params.steps}", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "рек: 20–30 шагов",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Slider(
                            value = params.steps.toFloat(),
                            onValueChange = { onParamsChange { p -> p.copy(steps = it.toInt()) } },
                            valueRange = 8f..60f,
                            steps = 51,
                            modifier = Modifier.testTag("steps_slider"),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Guidance / CFG: ${String.format(Locale.US, "%.1f", params.guidanceScale)}",
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                text = "рек: 5.0–7.0",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Slider(
                            value = params.guidanceScale,
                            onValueChange = {
                                val rounded = (it * 10).toInt() / 10f
                                onParamsChange { p -> p.copy(guidanceScale = rounded) }
                            },
                            valueRange = 1f..12f,
                            modifier = Modifier.testTag("cfg_slider"),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedTextField(
                                value = params.seed?.toString().orEmpty(),
                                onValueChange = { raw ->
                                    val digits = raw.filter { it.isDigit() }.take(12)
                                    onParamsChange { it.copy(seed = digits.toLongOrNull()) }
                                },
                                label = { Text("Seed (пусто = авто)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("seed_input"),
                                textStyle = MaterialTheme.typography.labelMedium,
                            )

                            if (params.mode == PixelLabMode.SPRITE || params.mode == PixelLabMode.TILESET || params.mode == PixelLabMode.INPAINT) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "Варианты",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        listOf(1, 2, 4).forEach { count ->
                                            FilterChip(
                                                selected = params.batchSize == count,
                                                onClick = { onParamsChange { it.copy(batchSize = count) } },
                                                label = { Text("$count", style = MaterialTheme.typography.labelMedium) },
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = params.negativePrompt,
                            onValueChange = { neg -> onParamsChange { it.copy(negativePrompt = neg) } },
                            label = { Text("Негативный промпт (необязательно)") },
                            placeholder = { Text("blurry, antialiasing, smooth gradients") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            textStyle = MaterialTheme.typography.bodySmall,
                        )

                        if (preset == ServerPresetType.SD15_REDMOND) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "Сила LoRA PixelArtRedmond: ${String.format(Locale.US, "%.2f", params.loraWeight)}",
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                    Text(
                                        text = "рек: 0.7–1.0",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Slider(
                                    value = params.loraWeight,
                                    onValueChange = {
                                        val r = (it * 20).toInt() / 20f
                                        onParamsChange { p -> p.copy(loraWeight = r) }
                                    },
                                    valueRange = 0.2f..1.2f,
                                )

                                Text("Сэмплер SD 1.5", style = MaterialTheme.typography.titleSmall)
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    SdSampler.entries.forEach { s ->
                                        FilterChip(
                                            selected = params.samplerName == s.id,
                                            onClick = { onParamsChange { it.copy(samplerName = s.id) } },
                                            label = { Text(s.label, style = MaterialTheme.typography.labelSmall) },
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Авто-триггеры: pixel art, PixArFK",
                                            style = MaterialTheme.typography.bodySmall,
                                        )
                                        Text(
                                            text = "Нужны для активации стиля PixelArtRedmond",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Switch(
                                        checked = params.autoTriggerWords,
                                        onCheckedChange = { onParamsChange { p -> p.copy(autoTriggerWords = it) } },
                                    )
                                }
                            }
                        }

                        if (preset == ServerPresetType.NGENSPRITE) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Движок NgenSprite", style = MaterialTheme.typography.titleSmall)
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    NgenEngine.entries.forEach { eng ->
                                        FilterChip(
                                            selected = params.engine == eng.id,
                                            onClick = { onParamsChange { it.copy(engine = eng.id) } },
                                            label = { Text(eng.label, style = MaterialTheme.typography.labelMedium) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Reference & Inpaint mask preview pill
            if (referencePath != null) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (hasInpaintMask) MaterialTheme.colorScheme.tertiaryContainer
                            else MaterialTheme.colorScheme.surfaceContainerHigh
                        )
                        .padding(start = 6.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AsyncImage(
                        model = File(referencePath),
                        contentDescription = stringResource(R.string.cd_attach_reference),
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(8.dp)),
                        contentScale = ContentScale.Crop,
                    )
                    if (hasInpaintMask) {
                        Icon(
                            imageVector = Icons.Rounded.AutoFixHigh,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Text(
                        text = if (hasInpaintMask) "Спрайт + маска Inpaint" else "Референс img2img",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    IconButton(onClick = onClearReference) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_remove_reference),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            // Prompt input row
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 4.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    IconButton(
                        onClick = onPickReference,
                        modifier = Modifier.testTag("attach_reference_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddPhotoAlternate,
                            contentDescription = stringResource(R.string.cd_attach_reference),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 12.dp, horizontal = 4.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (promptText.isEmpty()) {
                            Text(
                                text = when (params.mode) {
                                    PixelLabMode.INPAINT -> "Что изменить в выделенной области?"
                                    PixelLabMode.ANIMATE -> "Персонаж для анимации (напр. orange cat hero)"
                                    PixelLabMode.ROTATE -> "Персонаж для 4/8 направлений..."
                                    PixelLabMode.TILESET -> "Текстура тайла (напр. mossy stone floor)"
                                    PixelLabMode.SPRITE -> "Опишите спрайт (напр. cute pixel knight)..."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicTextField(
                            value = promptText,
                            onValueChange = onPromptChange,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            maxLines = 5,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("prompt_input"),
                        )
                    }

                    if (promptText.isNotEmpty() && !isGenerating) {
                        IconButton(onClick = { onPromptChange("") }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Очистить промпт",
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(2.dp))

                    val canSend = promptText.isNotBlank()
                    if (isGenerating) {
                        IconButton(
                            onClick = onCancel,
                            modifier = Modifier
                                .padding(bottom = 2.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.errorContainer)
                                .testTag("cancel_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Stop,
                                contentDescription = stringResource(R.string.cd_cancel_generation),
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    } else {
                        IconButton(
                            onClick = onSend,
                            enabled = canSend,
                            modifier = Modifier
                                .padding(bottom = 2.dp)
                                .clip(CircleShape)
                                .background(
                                    if (canSend) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceContainerHigh
                                )
                                .testTag("send_button"),
                        ) {
                            Icon(
                                imageVector = if (canSend) Icons.Rounded.ArrowUpward else Icons.Rounded.AutoAwesome,
                                contentDescription = stringResource(R.string.cd_send_prompt),
                                tint = if (canSend) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
