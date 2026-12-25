package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.local.SpriteEntity
import com.example.ui.theme.CheckerDarkA
import com.example.ui.theme.CheckerDarkB
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.min

private enum class EditorTool(val label: String) {
    BRUSH("Кисть"),
    ERASER("Ластик"),
    EYEDROPPER("Пипетка"),
    INPAINT_MASK("Маска"),
}

@Composable
fun SpriteEditorDialog(
    sprite: SpriteEntity,
    palette: List<Int>,
    onDismiss: () -> Unit,
    onSaveEdited: (Bitmap) -> Unit,
    onUseInpaintMask: (spritePath: String, maskBytes: ByteArray) -> Unit,
) {
    var workingBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var maskGrid by remember { mutableStateOf<BooleanArray?>(null) }
    var gridW by remember { mutableIntStateOf(sprite.width.coerceIn(1, 128)) }
    var gridH by remember { mutableIntStateOf(sprite.height.coerceIn(1, 128)) }
    var renderVersion by remember { mutableIntStateOf(0) }

    var activeTool by remember { mutableStateOf(EditorTool.INPAINT_MASK) }
    var selectedColor by remember {
        mutableIntStateOf(palette.firstOrNull() ?: AndroidColor.rgb(60, 230, 164))
    }
    val undoStack = remember { mutableStateListOf<Bitmap>() }

    val colorChoices = remember(palette) {
        val base = listOf(
            AndroidColor.rgb(18, 22, 31),
            AndroidColor.rgb(255, 255, 255),
            AndroidColor.rgb(60, 230, 164),
            AndroidColor.rgb(79, 195, 247),
            AndroidColor.rgb(255, 122, 89),
            AndroidColor.rgb(255, 200, 87),
            AndroidColor.rgb(190, 90, 255),
            AndroidColor.rgb(225, 65, 85),
        )
        (palette + base).distinct().take(16)
    }

    LaunchedEffect(sprite.filePath) {
        val loaded = withContext(Dispatchers.IO) {
            val raw = BitmapFactory.decodeFile(sprite.filePath) ?: return@withContext null
            // Keep pixel editor responsive for large outputs by capping editing grid at 64px if > 96
            val target = if (raw.width > 96 || raw.height > 96) {
                val maxSide = maxOf(raw.width, raw.height).toFloat()
                val nw = (raw.width * 64f / maxSide).toInt().coerceAtLeast(1)
                val nh = (raw.height * 64f / maxSide).toInt().coerceAtLeast(1)
                val scaled = Bitmap.createScaledBitmap(raw, nw, nh, false)
                raw.recycle()
                scaled
            } else {
                raw
            }
            target.copy(Bitmap.Config.ARGB_8888, true)
        }
        if (loaded != null) {
            gridW = loaded.width
            gridH = loaded.height
            workingBitmap = loaded
            maskGrid = BooleanArray(loaded.width * loaded.height)
            renderVersion++
        }
    }

    fun pushUndo() {
        val cur = workingBitmap ?: return
        if (undoStack.size >= 15) {
            undoStack.removeAt(0)
        }
        undoStack.add(cur.copy(Bitmap.Config.ARGB_8888, false))
    }

    fun applyAtPixel(px: Int, py: Int) {
        val bmp = workingBitmap ?: return
        val mask = maskGrid ?: return
        if (px !in 0 until gridW || py !in 0 until gridH) return
        when (activeTool) {
            EditorTool.BRUSH -> {
                bmp.setPixel(px, py, selectedColor)
                renderVersion++
            }
            EditorTool.ERASER -> {
                bmp.setPixel(px, py, AndroidColor.TRANSPARENT)
                renderVersion++
            }
            EditorTool.EYEDROPPER -> {
                val c = bmp.getPixel(px, py)
                if (AndroidColor.alpha(c) > 20) {
                    selectedColor = AndroidColor.rgb(
                        AndroidColor.red(c),
                        AndroidColor.green(c),
                        AndroidColor.blue(c),
                    )
                    activeTool = EditorTool.BRUSH
                }
            }
            EditorTool.INPAINT_MASK -> {
                mask[py * gridW + px] = true
                renderVersion++
            }
        }
    }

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
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_close))
                        }
                        Column {
                            Text(
                                text = "Редактор • ${gridW}×${gridH}",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = if (activeTool == EditorTool.INPAINT_MASK) {
                                    "Закрасьте область для правки на ПК"
                                } else {
                                    "Нажмите или ведите по пикселям"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Row {
                        IconButton(
                            onClick = {
                                if (activeTool == EditorTool.INPAINT_MASK) {
                                    maskGrid = BooleanArray(gridW * gridH)
                                    renderVersion++
                                } else if (undoStack.isNotEmpty()) {
                                    workingBitmap = undoStack.removeAt(undoStack.lastIndex)
                                        .copy(Bitmap.Config.ARGB_8888, true)
                                    renderVersion++
                                }
                            },
                        ) {
                            Icon(
                                imageVector = if (activeTool == EditorTool.INPAINT_MASK) Icons.Rounded.DeleteSweep else Icons.Rounded.Undo,
                                contentDescription = if (activeTool == EditorTool.INPAINT_MASK) "Очистить маску" else "Отменить",
                            )
                        }
                    }
                }

                // Editable pixel grid canvas
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val bmp = workingBitmap
                    val mask = maskGrid
                    if (bmp != null && mask != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(gridW.toFloat() / gridH.toFloat())
                                .clip(RoundedCornerShape(16.dp))
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                                .pointerInput(activeTool, selectedColor, gridW, gridH) {
                                    detectTapGestures { offset ->
                                        val scale = min(size.width.toFloat() / gridW, size.height.toFloat() / gridH)
                                        val px = (offset.x / scale).toInt()
                                        val py = (offset.y / scale).toInt()
                                        if (activeTool == EditorTool.BRUSH || activeTool == EditorTool.ERASER) {
                                            pushUndo()
                                        }
                                        applyAtPixel(px, py)
                                    }
                                }
                                .pointerInput(activeTool, selectedColor, gridW, gridH) {
                                    detectDragGestures(
                                        onDragStart = { start ->
                                            if (activeTool == EditorTool.BRUSH || activeTool == EditorTool.ERASER) {
                                                pushUndo()
                                            }
                                            val scale = min(size.width.toFloat() / gridW, size.height.toFloat() / gridH)
                                            applyAtPixel((start.x / scale).toInt(), (start.y / scale).toInt())
                                        },
                                        onDrag = { change, _ ->
                                            val scale = min(size.width.toFloat() / gridW, size.height.toFloat() / gridH)
                                            val px = (change.position.x / scale).toInt()
                                            val py = (change.position.y / scale).toInt()
                                            applyAtPixel(px, py)
                                        },
                                    )
                                },
                        ) {
                            CheckerboardBackground(
                                colorA = CheckerDarkA,
                                colorB = CheckerDarkB,
                                modifier = Modifier.fillMaxSize(),
                            )
                            // Re-read renderVersion so Canvas redraws immediately on pixel edits
                            val version = renderVersion
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val unused = version
                                val img = bmp.asImageBitmap()
                                drawImage(
                                    image = img,
                                    srcOffset = IntOffset.Zero,
                                    srcSize = IntSize(gridW, gridH),
                                    dstOffset = IntOffset.Zero,
                                    dstSize = IntSize(size.width.toInt(), size.height.toInt()),
                                    filterQuality = FilterQuality.None,
                                )

                                val cellW = size.width / gridW
                                val cellH = size.height / gridH

                                // Translucent coral-red inpaint mask overlay
                                for (y in 0 until gridH) {
                                    val rowOff = y * gridW
                                    for (x in 0 until gridW) {
                                        if (mask[rowOff + x]) {
                                            drawRect(
                                                color = Color(0xFFFF4D6D).copy(alpha = 0.58f),
                                                topLeft = Offset(x * cellW, y * cellH),
                                                size = Size(cellW + 0.5f, cellH + 0.5f),
                                            )
                                        }
                                    }
                                }

                                // Subtle pixel grid when cells are readable
                                if (cellW >= 6f) {
                                    val gridColor = Color.White.copy(alpha = 0.14f)
                                    for (x in 0..gridW) {
                                        drawLine(gridColor, Offset(x * cellW, 0f), Offset(x * cellW, size.height), 0.7f)
                                    }
                                    for (y in 0..gridH) {
                                        drawLine(gridColor, Offset(0f, y * cellH), Offset(size.width, y * cellH), 0.7f)
                                    }
                                }
                            }
                        }
                    }
                }

                // Bottom toolbar
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        // Tool selector chips
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            EditorTool.entries.forEach { tool ->
                                val icon = when (tool) {
                                    EditorTool.INPAINT_MASK -> Icons.Rounded.AutoFixHigh
                                    EditorTool.BRUSH -> Icons.Rounded.Brush
                                    EditorTool.ERASER -> Icons.Rounded.CleaningServices
                                    EditorTool.EYEDROPPER -> Icons.Rounded.Colorize
                                }
                                FilterChip(
                                    selected = activeTool == tool,
                                    onClick = { activeTool = tool },
                                    leadingIcon = { Icon(icon, null, Modifier.size(16.dp)) },
                                    label = { Text(tool.label) },
                                )
                            }
                        }

                        // Palette swatches when drawing
                        if (activeTool == EditorTool.BRUSH) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                colorChoices.forEach { argb ->
                                    val isSel = selectedColor == argb
                                    Box(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(Color(argb))
                                            .border(
                                                width = if (isSel) 3.dp else 1.dp,
                                                color = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                                shape = CircleShape,
                                            )
                                            .clickable { selectedColor = argb },
                                    )
                                }
                            }
                        }

                        val hasMaskPixels = maskGrid?.any { it } == true

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    workingBitmap?.let { bmp ->
                                        onSaveEdited(bmp.copy(Bitmap.Config.ARGB_8888, false))
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp),
                            ) {
                                Icon(Icons.Rounded.Check, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Сохранить копию")
                            }

                            Button(
                                enabled = hasMaskPixels,
                                onClick = {
                                    val mask = maskGrid ?: return@Button
                                    val maskBmp = Bitmap.createBitmap(gridW, gridH, Bitmap.Config.ARGB_8888)
                                    for (y in 0 until gridH) {
                                        for (x in 0 until gridW) {
                                            val isMasked = mask[y * gridW + x]
                                            maskBmp.setPixel(
                                                x,
                                                y,
                                                if (isMasked) AndroidColor.WHITE else AndroidColor.BLACK,
                                            )
                                        }
                                    }
                                    val out = ByteArrayOutputStream().use { bos ->
                                        maskBmp.compress(Bitmap.CompressFormat.PNG, 100, bos)
                                        bos.toByteArray()
                                    }
                                    maskBmp.recycle()
                                    onUseInpaintMask(sprite.filePath, out)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp),
                            ) {
                                Icon(Icons.Rounded.AutoFixHigh, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Маска в чат")
                            }
                        }
                    }
                }
            }
        }
    }
}
