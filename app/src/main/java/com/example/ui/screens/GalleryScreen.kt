package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.ServerPresetType
import com.example.data.local.SpriteEntity
import com.example.ui.SpriteChatUiState
import com.example.ui.components.PixelArtView

@Composable
fun GalleryScreen(
    state: SpriteChatUiState,
    onSelectPresetFilter: (ServerPresetType?) -> Unit,
    onSelectSizeFilter: (Int?) -> Unit,
    onCycleBg: () -> Unit,
    onInspect: (SpriteEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    val sprites = state.filteredGallerySprites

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
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "Галерея спрайтов",
                            style = MaterialTheme.typography.headlineSmall,
                        )
                        Text(
                            text = "Сохранено на телефоне: ${state.allSprites.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = onCycleBg) {
                        Icon(
                            imageVector = Icons.Rounded.Contrast,
                            contentDescription = stringResource(R.string.cd_toggle_bg),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = state.galleryFilterPreset == null && state.galleryFilterSize == null,
                        onClick = {
                            onSelectPresetFilter(null)
                            onSelectSizeFilter(null)
                        },
                        label = { Text("Все") },
                    )
                    FilterChip(
                        selected = state.galleryFilterPreset == ServerPresetType.SD15_REDMOND,
                        onClick = { onSelectPresetFilter(ServerPresetType.SD15_REDMOND) },
                        label = { Text("SD 1.5") },
                    )
                    FilterChip(
                        selected = state.galleryFilterPreset == ServerPresetType.NGENSPRITE,
                        onClick = { onSelectPresetFilter(ServerPresetType.NGENSPRITE) },
                        label = { Text("NgenSprite") },
                    )
                    FilterChip(
                        selected = state.galleryFilterPreset == ServerPresetType.CUSTOM,
                        onClick = { onSelectPresetFilter(ServerPresetType.CUSTOM) },
                        label = { Text("Свой") },
                    )
                    listOf(32, 64, 128, 256, 512).forEach { sz ->
                        FilterChip(
                            selected = state.galleryFilterSize == sz,
                            onClick = { onSelectSizeFilter(sz) },
                            label = { Text("${sz}px", style = MaterialTheme.typography.labelMedium) },
                        )
                    }
                }
            }
        }

        if (sprites.isEmpty()) {
            val previewPainter = if (LocalInspectionMode.current) {
                painterResource(R.drawable.img_empty_gallery_1798199639092)
            } else null

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.widthIn(max = 320.dp),
                ) {
                    AsyncImage(
                        model = R.drawable.img_empty_gallery_1798199639092,
                        contentDescription = stringResource(R.string.cd_empty_gallery),
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth(0.85f)
                            .aspectRatio(4f / 3f)
                            .clip(RoundedCornerShape(22.dp)),
                    )
                    Text(
                        text = if (state.allSprites.isEmpty()) "Здесь появятся ваши спрайты" else "Ничего не найдено по фильтру",
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = if (state.allSprites.isEmpty()) {
                            "Подключите локальный ПК во вкладке «Серверы» и сгенерируйте первый пиксель-арт в чате."
                        } else {
                            "Попробуйте сбросить фильтры модели или разрешения."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 152.dp),
                contentPadding = PaddingValues(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(sprites, key = { it.id }) { sprite ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onInspect(sprite) },
                    ) {
                        Column {
                            PixelArtView(
                                filePath = sprite.filePath,
                                contentDescription = sprite.prompt,
                                bgMode = state.previewBgMode,
                                darkPalette = state.darkTheme,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f),
                            )
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = sprite.prompt,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${sprite.width}×${sprite.height} • ${sprite.modelName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
