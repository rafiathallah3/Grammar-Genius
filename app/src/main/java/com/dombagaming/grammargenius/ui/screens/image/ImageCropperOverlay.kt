package com.dombagaming.grammargenius.ui.screens.image

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.dombagaming.grammargenius.ui.theme.LocalGrammarColors
import com.dombagaming.grammargenius.util.ImageUtils
import com.dombagaming.grammargenius.util.NormalizedCropRect
import kotlin.math.hypot
import kotlin.math.min

private enum class DragMode {
    NONE, MOVE, TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT
}

@Composable
fun ImageCropperOverlay(
    imageUri: Uri,
    cropping: Boolean,
    onDismiss: () -> Unit,
    onConfirmCrop: (NormalizedCropRect) -> Unit
) {
    val context = LocalContext.current
    val colors = LocalGrammarColors.current

    var bitmap by remember(imageUri) { mutableStateOf<Bitmap?>(null) }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }

    // Normalized crop coordinates [0f..1f] relative to the displayed image rect
    var left by remember(imageUri) { mutableFloatStateOf(0.1f) }
    var top by remember(imageUri) { mutableFloatStateOf(0.1f) }
    var right by remember(imageUri) { mutableFloatStateOf(0.9f) }
    var bottom by remember(imageUri) { mutableFloatStateOf(0.9f) }

    LaunchedEffect(imageUri) {
        bitmap = ImageUtils.loadOrientedBitmap(context, imageUri, maxDimension = 1600)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(16.dp)
                    .onSizeChanged { boxSize = it },
                contentAlignment = Alignment.Center
            ) {
                val bmp = bitmap
                if (bmp == null) {
                    CircularProgressIndicator(color = Color.White)
                } else {
                    val imgBitmap = remember(bmp) { bmp.asImageBitmap() }
                    val imageBounds = remember(bmp, boxSize) {
                        if (boxSize.width == 0 || boxSize.height == 0) {
                            ImageBounds(0f, 0f, 0f, 0f)
                        } else {
                            val scale = min(
                                boxSize.width.toFloat() / bmp.width,
                                boxSize.height.toFloat() / bmp.height
                            )
                            val w = bmp.width * scale
                            val h = bmp.height * scale
                            val ox = (boxSize.width - w) / 2f
                            val oy = (boxSize.height - h) / 2f
                            ImageBounds(ox, oy, w, h)
                        }
                    }

                    Image(
                        bitmap = imgBitmap,
                        contentDescription = "Crop preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )

                    if (imageBounds.width > 0f && imageBounds.height > 0f) {
                        var activeDrag by remember { mutableStateOf(DragMode.NONE) }
                        val minSizeNorm = 0.12f

                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(imageBounds) {
                                    detectDragGestures(
                                        onDragStart = { start ->
                                            val cl = imageBounds.left + left * imageBounds.width
                                            val ct = imageBounds.top + top * imageBounds.height
                                            val cr = imageBounds.left + right * imageBounds.width
                                            val cb = imageBounds.top + bottom * imageBounds.height
                                            val hitRadius = 64f

                                            activeDrag = when {
                                                hypot(start.x - cl, start.y - ct) < hitRadius -> DragMode.TOP_LEFT
                                                hypot(start.x - cr, start.y - ct) < hitRadius -> DragMode.TOP_RIGHT
                                                hypot(start.x - cl, start.y - cb) < hitRadius -> DragMode.BOTTOM_LEFT
                                                hypot(start.x - cr, start.y - cb) < hitRadius -> DragMode.BOTTOM_RIGHT
                                                start.x in cl..cr && start.y in ct..cb -> DragMode.MOVE
                                                else -> DragMode.NONE
                                            }
                                        },
                                        onDragEnd = { activeDrag = DragMode.NONE },
                                        onDragCancel = { activeDrag = DragMode.NONE },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            val dx = dragAmount.x / imageBounds.width
                                            val dy = dragAmount.y / imageBounds.height

                                            when (activeDrag) {
                                                DragMode.MOVE -> {
                                                    val w = right - left
                                                    val h = bottom - top
                                                    val newL = (left + dx).coerceIn(0f, 1f - w)
                                                    val newT = (top + dy).coerceIn(0f, 1f - h)
                                                    left = newL
                                                    right = newL + w
                                                    top = newT
                                                    bottom = newT + h
                                                }
                                                DragMode.TOP_LEFT -> {
                                                    left = (left + dx).coerceIn(0f, right - minSizeNorm)
                                                    top = (top + dy).coerceIn(0f, bottom - minSizeNorm)
                                                }
                                                DragMode.TOP_RIGHT -> {
                                                    right = (right + dx).coerceIn(left + minSizeNorm, 1f)
                                                    top = (top + dy).coerceIn(0f, bottom - minSizeNorm)
                                                }
                                                DragMode.BOTTOM_LEFT -> {
                                                    left = (left + dx).coerceIn(0f, right - minSizeNorm)
                                                    bottom = (bottom + dy).coerceIn(top + minSizeNorm, 1f)
                                                }
                                                DragMode.BOTTOM_RIGHT -> {
                                                    right = (right + dx).coerceIn(left + minSizeNorm, 1f)
                                                    bottom = (bottom + dy).coerceIn(top + minSizeNorm, 1f)
                                                }
                                                DragMode.NONE -> Unit
                                            }
                                        }
                                    )
                                }
                        ) {
                            val cl = imageBounds.left + left * imageBounds.width
                            val ct = imageBounds.top + top * imageBounds.height
                            val cr = imageBounds.left + right * imageBounds.width
                            val cb = imageBounds.top + bottom * imageBounds.height
                            val cw = cr - cl
                            val ch = cb - ct

                            val scrim = Color.Black.copy(alpha = 0.6f)
                            // Top scrim
                            drawRect(scrim, Offset(imageBounds.left, imageBounds.top), Size(imageBounds.width, ct - imageBounds.top))
                            // Bottom scrim
                            drawRect(scrim, Offset(imageBounds.left, cb), Size(imageBounds.width, imageBounds.top + imageBounds.height - cb))
                            // Left scrim
                            drawRect(scrim, Offset(imageBounds.left, ct), Size(cl - imageBounds.left, ch))
                            // Right scrim
                            drawRect(scrim, Offset(cr, ct), Size(imageBounds.left + imageBounds.width - cr, ch))

                            // Crop border
                            drawRect(
                                color = Color.White,
                                topLeft = Offset(cl, ct),
                                size = Size(cw, ch),
                                style = Stroke(width = 3f)
                            )

                            // Rule-of-thirds grid
                            val gridColor = Color.White.copy(alpha = 0.35f)
                            drawLine(gridColor, Offset(cl + cw / 3f, ct), Offset(cl + cw / 3f, cb), 1.5f)
                            drawLine(gridColor, Offset(cl + 2f * cw / 3f, ct), Offset(cl + 2f * cw / 3f, cb), 1.5f)
                            drawLine(gridColor, Offset(cl, ct + ch / 3f), Offset(cr, ct + ch / 3f), 1.5f)
                            drawLine(gridColor, Offset(cl, ct + 2f * ch / 3f), Offset(cr, ct + 2f * ch / 3f), 1.5f)

                            // Corner accent handles
                            val handleLen = 36f
                            val handleStroke = 9f
                            val accent = colors.primary
                            // Top-left
                            drawLine(accent, Offset(cl, ct), Offset(cl + handleLen, ct), handleStroke)
                            drawLine(accent, Offset(cl, ct), Offset(cl, ct + handleLen), handleStroke)
                            // Top-right
                            drawLine(accent, Offset(cr, ct), Offset(cr - handleLen, ct), handleStroke)
                            drawLine(accent, Offset(cr, ct), Offset(cr, ct + handleLen), handleStroke)
                            // Bottom-left
                            drawLine(accent, Offset(cl, cb), Offset(cl + handleLen, cb), handleStroke)
                            drawLine(accent, Offset(cl, cb), Offset(cl, cb - handleLen), handleStroke)
                            // Bottom-right
                            drawLine(accent, Offset(cr, cb), Offset(cr - handleLen, cb), handleStroke)
                            drawLine(accent, Offset(cr, cb), Offset(cr, cb - handleLen), handleStroke)
                        }
                    }
                }
            }

            // Bottom Controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF111111))
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDismiss, enabled = !cropping) {
                    Text("Cancel", color = Color.White, fontSize = 16.sp)
                }
                Text(
                    text = "Adjust Crop",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Button(
                    onClick = {
                        onConfirmCrop(NormalizedCropRect(left, top, right, bottom))
                    },
                    enabled = !cropping && bitmap != null,
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = Color.White
                    )
                ) {
                    if (cropping) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Text("Done", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

private data class ImageBounds(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float
)
