package com.nmaclean.minimaltv.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import com.nmaclean.minimaltv.CameraItem
import com.nmaclean.minimaltv.ui.theme.TvTheme
import com.nmaclean.minimaltv.ui.theme.focusCyanBorder
import kotlinx.coroutines.delay

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun CamerasScreen(
    homeApiConfigured: Boolean,
    onLoadCameras: (onResult: (Result<List<CameraItem>>) -> Unit) -> Unit,
    onLoadSnapshot: (snapshotPath: String, onResult: (Bitmap?) -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TvTheme.colors
    var cameras by remember { mutableStateOf<List<CameraItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var refreshTick by remember { mutableStateOf(0) }
    var selectedCamera by remember { mutableStateOf<CameraItem?>(null) }

    LaunchedEffect(homeApiConfigured, refreshTick) {
        if (!homeApiConfigured) {
            isLoading = false
            return@LaunchedEffect
        }
        isLoading = true
        errorMsg = null
        onLoadCameras { res ->
            isLoading = false
            res.onSuccess { cameras = it }
                .onFailure { errorMsg = it.localizedMessage ?: "Failed to load cameras" }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 36.dp, vertical = 28.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Cameras",
                color = colors.accent,
                fontSize = 28.sp,
                fontWeight = FontWeight.SemiBold
            )
            var refreshFocused by remember { mutableStateOf(false) }
            Box(
                modifier = Modifier
                    .focusCyanBorder(isFocused = refreshFocused, cornerRadius = 50.dp)
                    .clip(RoundedCornerShape(50))
                    .background(if (refreshFocused) colors.accent else colors.surface)
                    .onFocusChanged { refreshFocused = it.isFocused }
                    .clickable { refreshTick++ }
                    .focusable()
                    .padding(horizontal = 18.dp, vertical = 8.dp)
            ) {
                Text(
                    text = if (isLoading) "Refreshing…" else "↻ Refresh",
                    color = if (refreshFocused) colors.onAccent else colors.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        when {
            !homeApiConfigured -> {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Configure Home API in Settings to view cameras.",
                        color = colors.textSecondary,
                        fontSize = 16.sp
                    )
                }
            }
            isLoading && cameras.isEmpty() -> {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(text = "Loading cameras…", color = colors.textSecondary, fontSize = 16.sp)
                }
            }
            errorMsg != null && cameras.isEmpty() -> {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(text = errorMsg ?: "Error", color = colors.error, fontSize = 16.sp)
                }
            }
            cameras.isEmpty() -> {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(text = "No cameras found.", color = colors.textSecondary, fontSize = 16.sp)
                }
            }
            else -> {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    contentPadding = PaddingValues(4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(cameras, key = { it.id }) { cam ->
                        CameraSnapshotCard(
                            camera = cam,
                            refreshTick = refreshTick,
                            onLoadSnapshot = onLoadSnapshot,
                            onClick = { selectedCamera = cam }
                        )
                    }
                }
            }
        }
    }

    val activeCam = selectedCamera
    if (activeCam != null) {
        FullScreenCameraDialog(
            camera = activeCam,
            onLoadSnapshot = onLoadSnapshot,
            onDismiss = { selectedCamera = null }
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun CameraSnapshotCard(
    camera: CameraItem,
    refreshTick: Int,
    onLoadSnapshot: (snapshotPath: String, onResult: (Bitmap?) -> Unit) -> Unit,
    onClick: () -> Unit
) {
    val colors = TvTheme.colors
    var focused by remember { mutableStateOf(false) }
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var loadingSnap by remember { mutableStateOf(true) }

    LaunchedEffect(camera.snapshotUrl, refreshTick) {
        loadingSnap = true
        onLoadSnapshot(camera.snapshotUrl) { bmp ->
            bitmap = bmp
            loadingSnap = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .focusCyanBorder(isFocused = focused, cornerRadius = 14.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (focused) colors.surfaceElevated else colors.surface)
            .onFocusChanged { focused = it.isFocused }
            .clickable { onClick() }
            .focusable()
            .padding(14.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.bgBottom),
            contentAlignment = Alignment.Center
        ) {
            val bmp = bitmap
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = camera.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    text = if (loadingSnap) "Loading snapshot…" else "Snapshot unavailable",
                    color = colors.textSecondary,
                    fontSize = 13.sp
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = camera.name,
            color = colors.textPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun FullScreenCameraDialog(
    camera: CameraItem,
    onLoadSnapshot: (snapshotPath: String, onResult: (Bitmap?) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = TvTheme.colors
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(camera.snapshotUrl) {
        while (true) {
            onLoadSnapshot(camera.snapshotUrl) { bmp ->
                if (bmp != null) bitmap = bmp
            }
            delay(3000)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.bgBottom)
        ) {
            val bmp = bitmap
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = camera.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Loading ${camera.name}…",
                        color = colors.textSecondary,
                        fontSize = 18.sp
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 28.dp, vertical = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.scrim)
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "${camera.name} • Live (3s)",
                        color = colors.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                var closeFocused by remember { mutableStateOf(false) }
                Box(
                    modifier = Modifier
                        .focusCyanBorder(isFocused = closeFocused, cornerRadius = 50.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (closeFocused) colors.accent else colors.surface)
                        .onFocusChanged { closeFocused = it.isFocused }
                        .clickable { onDismiss() }
                        .focusable()
                        .padding(horizontal = 18.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "Close",
                        color = if (closeFocused) colors.onAccent else colors.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
