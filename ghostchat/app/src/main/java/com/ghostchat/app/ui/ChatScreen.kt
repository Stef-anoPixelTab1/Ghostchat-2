package com.ghostchat.app.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Call
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.ghostchat.app.*
import java.io.File
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class VoiceRecorder(private val ctx: Context) {
    private var mr: MediaRecorder? = null
    private var file: File? = null
    private var t0 = 0L

    fun start(): Boolean = try {
        val f = File.createTempFile("vn", ".m4a", ctx.cacheDir)
        val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(ctx) else @Suppress("DEPRECATION") MediaRecorder()
        r.setAudioSource(MediaRecorder.AudioSource.MIC)
        r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        r.setAudioEncodingBitRate(64000); r.setAudioSamplingRate(44100)
        r.setOutputFile(f.absolutePath); r.prepare(); r.start()
        mr = r; file = f; t0 = System.currentTimeMillis(); true
    } catch (e: Exception) { false }

    fun stop(): Pair<File, Int>? {
        val r = mr ?: return null
        mr = null
        val f = file ?: return null
        val d = (System.currentTimeMillis() - t0).toInt()
        return try { r.stop(); r.release(); f to d } catch (e: Exception) { r.release(); f.delete(); null }
    }
}

private fun fmtTime(iso: String?): String = runCatching {
    OffsetDateTime.parse(iso!!).atZoneSameInstant(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm"))
}.getOrDefault("")

@Composable
fun VoiceBubble(url: String, durationMs: Int, color: Color) {
    var playing by remember { mutableStateOf(false) }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    DisposableEffect(Unit) { onDispose { player?.release() } }
    val sec = durationMs / 1000
    Row(Modifier.tvFocus().clickable {
        if (playing) {
            runCatching { player?.stop() }; player?.release(); player = null; playing = false
        } else {
            val p = MediaPlayer()
            try {
                p.setDataSource(url)
                p.setOnPreparedListener { it.start() }
                p.setOnCompletionListener { it.release(); player = null; playing = false }
                p.prepareAsync(); player = p; playing = true
            } catch (e: Exception) { p.release() }
        }
    }, verticalAlignment = Alignment.CenterVertically) {
        Text(if (playing) "⏸" else "▶", fontSize = 22.sp, color = color)
        Spacer(Modifier.width(10.dp))
        Text("🎤 %d:%02d".format(sec / 60, sec % 60), color = color)
    }
}

@Composable
fun MessageItem(m: Msg, mine: Boolean, mode: BubbleMode, onOpen: (Msg) -> Unit = {}) {
    val g = LocalGhost.current
    val right = when (mode) { BubbleMode.SPLIT -> mine; BubbleMode.ALL_LEFT -> false; BubbleMode.ALL_RIGHT -> true }
    val txt = Color(g.text)
    val tv = LocalIsTv.current
    Box(Modifier.fillMaxWidth().padding(vertical = 2.dp), contentAlignment = if (right) Alignment.CenterEnd else Alignment.CenterStart) {
        // Su TV ogni messaggio è selezionabile, così il telecomando può scorrere la cronologia.
        Column(Modifier.widthIn(max = if (tv) 520.dp else 290.dp)
            .then(if (tv) Modifier.tvFocus(RoundedCornerShape(16.dp)).focusable() else Modifier).background(Color(if (mine) g.bubbleOut else g.bubbleIn), RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp), horizontalAlignment = Alignment.End) {
            if (m.kind == "voice") VoiceBubble(m.mediaUrl.orEmpty(), m.durationMs ?: 0, txt)
            else if (m.kind == "image") AsyncImage(m.mediaUrl, null,
                Modifier.size(if (tv) 300.dp else 220.dp).clip(RoundedCornerShape(12.dp)).tvFocus(RoundedCornerShape(12.dp)).clickable { onOpen(m) },
                contentScale = ContentScale.Crop)
            else if (m.kind == "video") Box(
                Modifier.size(if (tv) 300.dp else 220.dp, if (tv) 190.dp else 140.dp).clip(RoundedCornerShape(12.dp)).background(Color.Black)
                    .tvFocus(RoundedCornerShape(12.dp)).clickable { onOpen(m) }, contentAlignment = Alignment.Center) {
                Text("▶", fontSize = 44.sp, color = Color.White)
                val sec = (m.durationMs ?: 0) / 1000
                Text("🎬 %d:%02d".format(sec / 60, sec % 60), fontSize = 12.sp, color = Color.White, modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp))
            }
            else Text(m.body.orEmpty(), color = txt, fontSize = m.fontSize.sp)   // la dimensione l'ha scelta chi ha scritto
            Text(fmtTime(m.createdAt), fontSize = 11.sp, color = txt.copy(alpha = .6f))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(st: UiState, sv: SessionVM, chat: ChatItem) {
    val s = LocalStrings.current
    val ctx = LocalContext.current
    val tv = LocalIsTv.current
    val hasMic = remember { ctx.packageManager.hasSystemFeature(PackageManager.FEATURE_MICROPHONE) }
    val me = sv.me ?: return
    var text by remember { mutableStateOf("") }
    var size by remember { mutableStateOf(st.textSize) }
    var sizeMenu by remember { mutableStateOf(false) }
    var recording by remember { mutableStateOf(false) }
    var viewer by remember { mutableStateOf<Msg?>(null) }
    val mediaPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) sv.sendMedia(uri) }
    val rec = remember { VoiceRecorder(ctx) }
    val list = rememberLazyListState()
    val startCall = rememberCallStarter { video -> sv.startCall(video) }
    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(sv.messages.size) { if (sv.messages.isNotEmpty()) list.animateScrollToItem(sv.messages.lastIndex) }

    Scaffold(containerColor = MaterialTheme.colorScheme.background, topBar = {
        TopAppBar(colors = topColors(),
            title = { Row(verticalAlignment = Alignment.CenterVertically) { Avatar(chat.other, 36.dp); Spacer(Modifier.width(10.dp)); Text(chat.other.title) } },
            navigationIcon = { IconButton({ sv.closeChat() }, Modifier.tvFocus(CircleShape)) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } },
            actions = {
                IconButton({ startCall(false) }, Modifier.tvFocus(CircleShape)) { Icon(Icons.Default.Call, null) }
                IconButton({ startCall(true) }, Modifier.tvFocus(CircleShape)) { Text("🎥", fontSize = 20.sp) }
            })
    }, bottomBar = {
        Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton({
                runCatching { mediaPicker.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) }
            }, Modifier.tvFocus()) { Text("📎", fontSize = 20.sp) }
            Box {
                TextButton({ sizeMenu = true }, Modifier.tvFocus()) { Text("Aa") }
                DropdownMenu(sizeMenu, { sizeMenu = false }) {
                    Column(Modifier.padding(16.dp).width(240.dp)) {
                        Text("${s["text_size_msg"]}: ${size.toInt()}")
                        Slider(size, { size = it }, valueRange = 12f..32f)
                    }
                }
            }
            if (recording) Text("🔴 ${s[if (tv) "voice_note" else "hold_to_record"]}", Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface)
            else OutlinedTextField(text, { text = it }, Modifier.weight(1f), textStyle = TextStyle(fontSize = size.sp),
                placeholder = { Text(s["message"]) }, maxLines = 4)
            if (text.isNotBlank()) IconButton({ sv.sendText(text.trim(), size); text = "" }, Modifier.tvFocus(CircleShape)) {
                Icon(Icons.AutoMirrored.Filled.Send, null, tint = MaterialTheme.colorScheme.primary)
            } else if (tv) {
                // Senza touch non si può tenere premuto: un clic avvia la registrazione, il clic successivo la invia.
                if (hasMic) Box(Modifier.size(48.dp).tvFocus(CircleShape).clickable {
                    val ok = ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                    if (!ok) micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    else if (!recording) { if (rec.start()) recording = true }
                    else {
                        recording = false
                        val r = rec.stop()
                        if (r != null) { if (r.second > 600) sv.sendVoice(r.first, r.second) else r.first.delete() }
                    }
                }, contentAlignment = Alignment.Center) { Text(if (recording) "⏹" else "🎤", fontSize = 24.sp) }
            } else Box(Modifier.size(48.dp).pointerInput(Unit) {
                detectTapGestures(onPress = {
                    val ok = ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                    if (!ok) { micLauncher.launch(Manifest.permission.RECORD_AUDIO); return@detectTapGestures }
                    if (rec.start()) {
                        recording = true
                        val released = tryAwaitRelease()
                        recording = false
                        val r = rec.stop()
                        if (r != null) { if (released && r.second > 600) sv.sendVoice(r.first, r.second) else r.first.delete() }
                    }
                })
            }, contentAlignment = Alignment.Center) { Text("🎤", fontSize = 24.sp) }
        }
    }) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), state = list, contentPadding = PaddingValues(12.dp)) {
            items(sv.messages, key = { it.id }) { m -> MessageItem(m, m.senderId == me.id, st.bubbleMode) { viewer = it } }
        }
    }
    viewer?.let { MediaViewer(it) { viewer = null } }
}

@Composable
fun MediaViewer(m: Msg, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            if (m.kind == "image") AsyncImage(m.mediaUrl, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            else AndroidView(modifier = Modifier.fillMaxSize(), factory = { c ->
                VideoView(c).apply {
                    val mc = MediaController(c); mc.setAnchorView(this); setMediaController(mc)
                    setVideoURI(Uri.parse(m.mediaUrl)); setOnPreparedListener { start() }
                }
            })
            TextButton(onClose, Modifier.align(Alignment.TopEnd).padding(12.dp).tvFocus()) { Text("✕", color = Color.White, fontSize = 26.sp) }
        }
    }
}
