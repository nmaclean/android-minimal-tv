package com.nmaclean.minimaltv.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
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
import androidx.compose.ui.viewinterop.AndroidView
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
    bffBaseUrl: String,
    bffToken: String,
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
            bffBaseUrl = bffBaseUrl,
            bffToken = bffToken,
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
    bffBaseUrl: String,
    bffToken: String,
    onLoadSnapshot: (snapshotPath: String, onResult: (Bitmap?) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = TvTheme.colors
    var isLiveMode by remember { mutableStateOf(true) }
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(camera.snapshotUrl, isLiveMode) {
        if (!isLiveMode) {
            while (true) {
                onLoadSnapshot(camera.snapshotUrl) { bmp ->
                    if (bmp != null) bitmap = bmp
                }
                delay(3000)
            }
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
            if (isLiveMode) {
                WebRtcCameraPlayer(
                    cameraId = camera.id,
                    bffBaseUrl = bffBaseUrl,
                    bffToken = bffToken,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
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
                        text = if (isLiveMode) "${camera.name} • Live" else "${camera.name} • Last Event",
                        color = colors.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CameraModeButton(
                        label = "Live",
                        selected = isLiveMode,
                        onClick = { isLiveMode = true }
                    )
                    CameraModeButton(
                        label = "Last Event",
                        selected = !isLiveMode,
                        onClick = { isLiveMode = false }
                    )
                    CameraModeButton(
                        label = "Close",
                        selected = false,
                        onClick = onDismiss
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun CameraModeButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = TvTheme.colors
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .focusCyanBorder(isFocused = focused, cornerRadius = 50.dp)
            .clip(RoundedCornerShape(50))
            .background(
                when {
                    focused -> colors.accent
                    selected -> colors.surfaceElevated
                    else -> colors.surface
                }
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable { onClick() }
            .focusable()
            .padding(horizontal = 18.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            color = when {
                focused -> colors.onAccent
                selected -> colors.accent
                else -> colors.textPrimary
            },
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun WebRtcCameraPlayer(
    cameraId: String,
    bffBaseUrl: String,
    bffToken: String,
    modifier: Modifier = Modifier
) {
    val wsUrl = remember(bffBaseUrl, bffToken) {
        val wsBase = bffBaseUrl
            .replaceFirst("https://", "wss://")
            .replaceFirst("http://", "ws://")
        "$wsBase/api/cameras/ws?token=${android.net.Uri.encode(bffToken)}"
    }
    val html = remember(cameraId, wsUrl) {
        """
        <!doctype html>
        <html>
        <head>
          <meta name="viewport" content="width=device-width,initial-scale=1">
          <style>
            html,body { margin:0; padding:0; width:100%; height:100%; background:#0B0F17; overflow:hidden; display:flex; align-items:center; justify-content:center; }
            video { width:100%; height:100%; object-fit:contain; }
            #status { position:absolute; color:#94A3B8; font-family:sans-serif; font-size:16px; }
          </style>
        </head>
        <body>
          <div id="status">Connecting live stream…</div>
          <video id="v" autoplay playsinline muted></video>
          <script>
            const statusEl = document.getElementById('status');
            const videoEl = document.getElementById('v');
            const entityId = ${org.json.JSONObject.quote(cameraId)};
            const wsUrl = ${org.json.JSONObject.quote(wsUrl)};
            let ws = null;
            let pc = null;
            let sessionId = null;
            let msgId = 1;
            let pendingCandidates = [];
            let reconnectTimer = null;
            let lastTime = -1;
            let staleCount = 0;

            function cleanup() {
              if (reconnectTimer) { clearTimeout(reconnectTimer); reconnectTimer = null; }
              if (pc) { try { pc.close(); } catch (e) {} pc = null; }
              if (ws) { try { ws.close(); } catch (e) {} ws = null; }
              sessionId = null;
              pendingCandidates = [];
              msgId = 1;
            }

            function scheduleReconnect(msg) {
              if (reconnectTimer) return;
              statusEl.textContent = msg || 'Reconnecting live stream…';
              statusEl.style.display = 'block';
              reconnectTimer = setTimeout(() => {
                reconnectTimer = null;
                connect();
              }, 2000);
            }

            function sendCandidate(c) {
              if (ws && ws.readyState === 1 && sessionId) {
                ws.send(JSON.stringify({
                  id: ++msgId,
                  type: 'camera/webrtc/candidate',
                  entity_id: entityId,
                  session_id: sessionId,
                  candidate: c
                }));
              }
            }

            function connect() {
              cleanup();
              lastTime = -1;
              staleCount = 0;
              statusEl.textContent = 'Connecting live stream…';
              statusEl.style.display = 'block';

              ws = new WebSocket(wsUrl);
              pc = new RTCPeerConnection({ iceServers: [{ urls: 'stun:stun.l.google.com:19302' }] });
              pc.addTransceiver('video', { direction: 'recvonly' });
              pc.addTransceiver('audio', { direction: 'recvonly' });

              pc.ontrack = (ev) => {
                if (ev.streams && ev.streams[0]) {
                  videoEl.srcObject = ev.streams[0];
                  videoEl.play().catch(() => {});
                  statusEl.style.display = 'none';
                }
              };
              pc.oniceconnectionstatechange = () => {
                if (!pc) return;
                if (pc.iceConnectionState === 'failed' || pc.iceConnectionState === 'disconnected' || pc.iceConnectionState === 'closed') {
                  scheduleReconnect('Stream interrupted, reconnecting…');
                }
              };
              pc.onicecandidate = (ev) => {
                if (!ev.candidate) return;
                const c = ev.candidate.toJSON ? ev.candidate.toJSON() : ev.candidate;
                if (sessionId) sendCandidate(c);
                else pendingCandidates.push(c);
              };
              ws.onmessage = async (msg) => {
                try {
                  const data = JSON.parse(msg.data);
                  if (data.type === 'bff_ready') {
                    const offer = await pc.createOffer();
                    await pc.setLocalDescription(offer);
                    ws.send(JSON.stringify({
                      id: 1,
                      type: 'camera/webrtc/offer',
                      entity_id: entityId,
                      offer: offer.sdp
                    }));
                  } else if (data.type === 'result') {
                    if (data.success === false) {
                      scheduleReconnect((data.error && data.error.message) || 'WebRTC failed, retrying…');
                    } else if (data.result && data.result.answer) {
                      await pc.setRemoteDescription({ type: 'answer', sdp: data.result.answer });
                    }
                  } else if (data.type === 'event' && data.event) {
                    const ev = data.event;
                    if (ev.type === 'session' && ev.session_id) {
                      sessionId = ev.session_id;
                      for (const c of pendingCandidates) sendCandidate(c);
                      pendingCandidates = [];
                    } else if (ev.type === 'answer' && ev.answer) {
                      await pc.setRemoteDescription({ type: 'answer', sdp: ev.answer });
                    } else if (ev.type === 'candidate' && ev.candidate) {
                      await pc.addIceCandidate(ev.candidate);
                    }
                  } else if (data.type === 'error') {
                    scheduleReconnect(data.message || 'Live stream error, retrying…');
                  }
                } catch (e) {}
              };
              ws.onerror = () => scheduleReconnect('WebSocket error, reconnecting…');
              ws.onclose = () => scheduleReconnect('Connection closed, reconnecting…');
            }

            setInterval(() => {
              if (!videoEl.srcObject) return;
              if (videoEl.currentTime === lastTime) {
                staleCount++;
                if (staleCount >= 3) {
                  scheduleReconnect('Stream froze, reconnecting…');
                }
              } else {
                lastTime = videoEl.currentTime;
                staleCount = 0;
              }
            }, 2000);

            connect();
          </script>
        </body>
        </html>
        """.trimIndent()
    }

    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                webChromeClient = WebChromeClient()
                loadDataWithBaseURL(bffBaseUrl, html, "text/html", "utf-8", null)
            }
        },
        onRelease = { webView ->
            webView.destroy()
        },
        modifier = modifier
    )
}
