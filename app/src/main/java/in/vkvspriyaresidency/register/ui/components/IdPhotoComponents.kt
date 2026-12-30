package `in`.vkvspriyaresidency.register.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import `in`.vkvspriyaresidency.register.ui.theme.BrandCream
import `in`.vkvspriyaresidency.register.ui.theme.BrandGreen
import `in`.vkvspriyaresidency.register.ui.theme.BrandMuted
import `in`.vkvspriyaresidency.register.ui.theme.BrandSage
import `in`.vkvspriyaresidency.register.util.IdPhotoStorage

private sealed class PhotoLoadState {
    data object Loading : PhotoLoadState()
    data class Loaded(val bitmap: Bitmap) : PhotoLoadState()
    data object Missing : PhotoLoadState()
}

@Composable
fun IdPhotoThumbnail(
    fileName: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    maxEdgePx: Int = 560
) {
    val context = LocalContext.current
    val loadState by produceState<PhotoLoadState>(initialValue = PhotoLoadState.Loading, fileName, maxEdgePx) {
        value = PhotoLoadState.Loading
        val bmp = IdPhotoStorage.decodeBitmap(context, fileName, maxEdgePx)
        value = if (bmp != null) PhotoLoadState.Loaded(bmp) else PhotoLoadState.Missing
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(BrandSage),
        contentAlignment = Alignment.Center
    ) {
        when (val state = loadState) {
            is PhotoLoadState.Loading -> {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.dp,
                    color = BrandGreen
                )
            }
            is PhotoLoadState.Loaded -> {
                Image(
                    bitmap = state.bitmap.asImageBitmap(),
                    contentDescription = contentDescription,
                    contentScale = contentScale,
                    modifier = Modifier.fillMaxSize()
                )
            }
            is PhotoLoadState.Missing -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Outlined.BrokenImage,
                        contentDescription = null,
                        tint = BrandMuted,
                        modifier = Modifier.size(24.dp)
                    )
                    Text(
                        text = "Missing",
                        style = MaterialTheme.typography.labelSmall,
                        color = BrandMuted
                    )
                }
            }
        }
    }
}

@Composable
fun IdProofPhotoDialog(
    fileName: String,
    title: String,
    subtitle: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val loadState by produceState<PhotoLoadState>(initialValue = PhotoLoadState.Loading, fileName) {
        value = PhotoLoadState.Loading
        val bmp = IdPhotoStorage.decodeBitmap(context, fileName, maxEdgePx = 1600)
        value = if (bmp != null) PhotoLoadState.Loaded(bmp) else PhotoLoadState.Missing
    }

    var scale by remember(fileName) { mutableFloatStateOf(1f) }
    var offsetX by remember(fileName) { mutableFloatStateOf(0f) }
    var offsetY by remember(fileName) { mutableFloatStateOf(0f) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color(0xF2121814)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = BrandCream,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (subtitle.isNotBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = BrandCream.copy(alpha = 0.78f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Close",
                            tint = BrandCream
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(12.dp)
                        .pointerInput(fileName) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val nextScale = (scale * zoom).coerceIn(1f, 4f)
                                scale = nextScale
                                if (nextScale > 1f) {
                                    offsetX += pan.x
                                    offsetY += pan.y
                                } else {
                                    offsetX = Offset.Zero.x
                                    offsetY = Offset.Zero.y
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    when (val state = loadState) {
                        is PhotoLoadState.Loading -> {
                            CircularProgressIndicator(color = BrandCream)
                        }
                        is PhotoLoadState.Loaded -> {
                            Image(
                                bitmap = state.bitmap.asImageBitmap(),
                                contentDescription = title,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer(
                                        scaleX = scale,
                                        scaleY = scale,
                                        translationX = offsetX,
                                        translationY = offsetY
                                    )
                            )
                        }
                        is PhotoLoadState.Missing -> {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Outlined.BrokenImage,
                                    contentDescription = null,
                                    tint = BrandCream.copy(alpha = 0.7f),
                                    modifier = Modifier.size(48.dp)
                                )
                                Text(
                                    text = "ID proof photo file not found on this device.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = BrandCream.copy(alpha = 0.85f),
                                    modifier = Modifier.padding(top = 12.dp)
                                )
                            }
                        }
                    }
                }

                Text(
                    text = "Pinch to zoom · Saved privately on device",
                    style = MaterialTheme.typography.bodySmall,
                    color = BrandCream.copy(alpha = 0.65f),
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(bottom = 18.dp)
                )
            }
        }
    }
}
