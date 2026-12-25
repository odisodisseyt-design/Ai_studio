package com.example.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.data.PreviewBgMode
import com.example.ui.theme.CheckerDarkA
import com.example.ui.theme.CheckerDarkB
import com.example.ui.theme.CheckerLightA
import com.example.ui.theme.CheckerLightB
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.ceil
import kotlin.math.min

/**
 * Renders a local PNG pixel-art sprite using nearest-neighbor scaling (FilterQuality.None)
 * over a crisp transparency checkerboard, dark obsidian, or light backdrop, with optional pixel grid.
 */
@Composable
fun PixelArtView(
    filePath: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    bgMode: PreviewBgMode = PreviewBgMode.CHECKER,
    showGrid: Boolean = false,
    darkPalette: Boolean = true,
) {
    val imageBitmap by produceState<ImageBitmap?>(initialValue = null, key1 = filePath) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                BitmapFactory.decodeFile(filePath)?.asImageBitmap()
            }.getOrNull()
        }
    }

    Box(
        modifier = modifier.background(
            when (bgMode) {
                PreviewBgMode.DARK -> Color(0xFF0A0D13)
                PreviewBgMode.LIGHT -> Color(0xFFF6F7FB)
                PreviewBgMode.CHECKER -> if (darkPalette) CheckerDarkA else CheckerLightA
            }
        ),
        contentAlignment = Alignment.Center,
    ) {
        if (bgMode == PreviewBgMode.CHECKER) {
            CheckerboardBackground(
                colorA = if (darkPalette) CheckerDarkA else CheckerLightA,
                colorB = if (darkPalette) CheckerDarkB else CheckerLightB,
                modifier = Modifier.fillMaxSize(),
            )
        }

        val bmp = imageBitmap
        if (bmp != null) {
            if (showGrid && bmp.width <= 128 && bmp.height <= 128) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val scale = min(size.width / bmp.width, size.height / bmp.height)
                    val drawW = (bmp.width * scale).toInt()
                    val drawH = (bmp.height * scale).toInt()
                    val offX = ((size.width - drawW) / 2f).toInt()
                    val offY = ((size.height - drawH) / 2f).toInt()

                    drawImage(
                        image = bmp,
                        srcOffset = IntOffset.Zero,
                        srcSize = IntSize(bmp.width, bmp.height),
                        dstOffset = IntOffset(offX, offY),
                        dstSize = IntSize(drawW, drawH),
                        filterQuality = FilterQuality.None,
                    )

                    val gridColor = if (bgMode == PreviewBgMode.LIGHT) {
                        Color.Black.copy(alpha = 0.14f)
                    } else {
                        Color.White.copy(alpha = 0.13f)
                    }
                    val stroke = if (scale > 10f) 1.2f else 0.7f
                    for (x in 0..bmp.width) {
                        val px = offX + x * scale
                        drawLine(
                            color = gridColor,
                            start = Offset(px, offY.toFloat()),
                            end = Offset(px, (offY + drawH).toFloat()),
                            strokeWidth = stroke,
                        )
                    }
                    for (y in 0..bmp.height) {
                        val py = offY + y * scale
                        drawLine(
                            color = gridColor,
                            start = Offset(offX.toFloat(), py),
                            end = Offset((offX + drawW).toFloat(), py),
                            strokeWidth = stroke,
                        )
                    }
                }
            } else {
                Image(
                    bitmap = bmp,
                    contentDescription = contentDescription,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit,
                    filterQuality = FilterQuality.None,
                )
            }
        }
    }
}

@Composable
fun CheckerboardBackground(
    colorA: Color,
    colorB: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val cell = 10.dp.toPx()
        val cols = ceil(size.width / cell).toInt()
        val rows = ceil(size.height / cell).toInt()
        for (r in 0..rows) {
            for (c in 0..cols) {
                val isB = (r + c) % 2 == 1
                drawRect(
                    color = if (isB) colorB else colorA,
                    topLeft = Offset(c * cell, r * cell),
                    size = Size(cell, cell),
                )
            }
        }
    }
}
