package com.ghostchat.app.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.ghostchat.app.AppViewModel
import com.ghostchat.app.BubbleMode
import com.ghostchat.app.Builtin
import com.ghostchat.app.Msg
import com.ghostchat.app.Presets
import com.ghostchat.app.Profile
import com.ghostchat.app.SessionVM
import com.ghostchat.app.Strings
import com.ghostchat.app.UiState

private val TABS = setOf("list", "archived", "add", "settings")

@Composable
fun MainScreen(vm: AppViewModel, st: UiState, sv: SessionVM) {
    var page by rememberSaveable { mutableStateOf("list") }
    val tv = LocalIsTv.current
    val ctx = LocalContext.current
    val s = LocalStrings.current
    val call = sv.call
    val inc = sv.incoming
    val open = sv.openChat

    // permesso per le notifiche (Android 13 o superiore)
    val notif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) runCatching { notif.launch(Manifest.permission.POST_NOTIFICATIONS) }
    }
    // gli errori (rete, upload, chiamate...) compaiono come messaggio a schermo
    LaunchedEffect(sv.error) {
        sv.error?.let { Toast.makeText(ctx, s[it], Toast.LENGTH_LONG).show(); sv.error = null }
    }
    // tocco su una notifica: apre la chat giusta
    LaunchedEffect(sv.pendingConv, sv.chats) {
        val id = sv.pendingConv
        if (id != null) sv.chats.firstOrNull { it.conversationId == id }?.let { sv.open(it); sv.pendingConv = null; page = "list" }
    }

    BackHandler(open != null) { sv.closeChat() }
    BackHandler(open == null && page != "list") {
        page = when (page) {
            "themeEditor" -> "themes"; "langEditor" -> "languages"
            "textSettings", "themes", "languages" -> "settings"
            else -> "list"
        }
    }

    val tabs: @Composable () -> Unit = {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            Box(Modifier.fillMaxSize().padding(bottom = 86.dp)) {
                when (page) {
                    "list" -> ChatListPage(st, sv, false) { page = it }
                    "archived" -> ChatListPage(st, sv, true) { page = it }
                    "add" -> AddContactPage(sv) { page = "list" }
                    "settings" -> SettingsHome(sv) { page = it }
                }
            }
            BottomNavPill(if (page == "archived") "list" else page, sv.me, { page = it }, Modifier.align(Alignment.BottomCenter))
        }
    }
    val sub: @Composable () -> Unit = {
        when (page) {
            "textSettings" -> TextSettingsPage(vm, st) { page = "settings" }
            "themes" -> ThemesPage(vm, st, { page = "settings" }) { page = "themeEditor" }
            "languages" -> LanguagesPage(vm, st, { page = "settings" }) { page = "langEditor" }
            "themeEditor" -> ThemeEditor(st.theme, { vm.saveTheme(it); page = "themes" }, { page = "themes" })
            "langEditor" -> LangEditor({ vm.saveLang(it); page = "languages" }, { page = "languages" })
        }
    }
    val isTab = page in TABS
    when {
        call != null -> CallScreen(sv, call)
        inc != null -> IncomingCallScreen(sv, inc)
        // TV: pagine a sinistra, conversazione a destra
        tv && isTab -> Row(Modifier.fillMaxSize()) {
            Box(Modifier.width(400.dp).fillMaxHeight()) { tabs() }
            Box(Modifier.weight(1f).fillMaxHeight().background(MaterialTheme.colorScheme.background)) {
                if (open != null) ChatScreen(st, sv, open) else Text("👻", fontSize = 72.sp, modifier = Modifier.align(Alignment.Center))
            }
        }
        !tv && open != null -> ChatScreen(st, sv, open)
        isTab -> tabs()
        else -> sub()
    }
}

private fun preview(last: Msg?, s: Strings, tag: String): String = when {
    last == null -> "@$tag"
    last.kind == "voice" -> "🎤 " + s["voice_note"]
    last.kind == "image" -> s["photo"]
    last.kind == "video" -> s["video"]
    else -> last.body.orEmpty()
}

// ---------------- CHAT ----------------
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatListPage(st: UiState, sv: SessionVM, archivedView: Boolean, go: (String) -> Unit) {
    val s = LocalStrings.current
    val shown = sv.chats.filter { it.archived == archivedView }
    val ink = MaterialTheme.colorScheme.onBackground
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            Row(Modifier.padding(start = 24.dp, end = 24.dp, top = 34.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                if (archivedView) TextButton({ go("list") }, Modifier.tvFocus()) { Text("‹", fontSize = 28.sp, color = ink) }
                Text((if (archivedView) s["archived"] else s["chats"]).uppercase(), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = ink)
            }
        }
        if (!archivedView) item {
            val n = sv.chats.count { it.archived }
            if (n > 0) Row(Modifier.fillMaxWidth().tvFocus().clickable { go("archived") }.padding(horizontal = 24.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface), contentAlignment = Alignment.Center) { Text("🗄") }
                Spacer(Modifier.width(12.dp))
                Text("${s["archived"]} ($n)", color = ink)
            }
        }
        if (shown.isEmpty()) item {
            Text(if (archivedView) s["no_archived"] else s["no_chats"], Modifier.padding(24.dp), color = ink.copy(alpha = .6f))
        }
        items(shown, key = { it.conversationId }) { c ->
            var menu by remember { mutableStateOf(false) }
            val tvList = LocalIsTv.current
            Box {
                Row(Modifier.fillMaxWidth().tvFocus().combinedClickable(onClick = { sv.open(c) }, onLongClick = { menu = true })
                    .padding(horizontal = 24.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Avatar(c.other); Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(c.other.title, fontWeight = FontWeight.SemiBold, color = ink)
                        Text(preview(c.last, s, c.other.tag), color = ink.copy(alpha = .65f), fontSize = (st.textSize - 2).sp, maxLines = 1)
                    }
                    if (tvList) TextButton({ menu = true }, Modifier.tvFocus()) { Text("⋮") }
                }
                DropdownMenu(menu, { menu = false }) {
                    DropdownMenuItem(text = { Text(if (c.archived) s["unarchive"] else s["archive"]) }, onClick = { menu = false; sv.toggleArchive(c) })
                }
            }
        }
    }
}

// ---------------- AGGIUNGI CONTATTO ----------------
@Composable
fun AddContactPage(sv: SessionVM, onDone: () -> Unit) {
    val s = LocalStrings.current
    var tag by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(48.dp))
        Text(s["add_contact"], fontSize = 24.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground, textAlign = TextAlign.Center)
        Spacer(Modifier.height(34.dp))
        PillField(tag, { tag = it.lowercase().filter { c -> c.isLetterOrDigit() || c == '_' } }, s["find_by_tag"], light = false, prefix = "@")
        Spacer(Modifier.height(14.dp))
        PillButton(s["add"], { sv.startChat(tag) { tag = ""; onDone() } }, Modifier.width(170.dp), light = false, enabled = tag.length >= 3 && !sv.busy)
    }
}

// ---------------- PROFILO / IMPOSTAZIONI ----------------
@Composable
fun SettingsHome(sv: SessionVM, go: (String) -> Unit) {
    val s = LocalStrings.current
    val ctx = LocalContext.current
    val tv = LocalIsTv.current
    val me = sv.me ?: return
    var choose by remember { mutableStateOf(false) }
    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { if (it != null) sv.changeAvatar(it) }
    val bannerPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { if (it != null) sv.changeBanner(it) }
    val ink = MaterialTheme.colorScheme.onBackground

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Box(Modifier.fillMaxWidth().height(210.dp)) {
            if (me.bannerUrl != null) AsyncImage(me.bannerUrl, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(MaterialTheme.colorScheme.primary.copy(alpha = .35f), MaterialTheme.colorScheme.surface))))
            Box(Modifier.fillMaxWidth().height(100.dp).align(Alignment.BottomCenter)
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = .65f)))))
            Row(Modifier.align(Alignment.BottomStart).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Avatar(me, 54.dp)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(me.title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("@${me.tag}  ↗", color = Color.White, fontSize = 15.sp, modifier = Modifier.tvFocus().clickable {
                        val text = s.fmt("share_text", me.tag)
                        val i = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text) }
                        try {
                            if (tv) error("tv")
                            ctx.startActivity(Intent.createChooser(i, null))
                        } catch (e: Exception) {
                            (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("tag", text))
                            Toast.makeText(ctx, text, Toast.LENGTH_LONG).show()
                        }
                    })
                }
            }
            Text(s["change_profile"], color = Color.White, fontSize = 12.sp,
                modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp).tvFocus().clickable { choose = true })
        }
        Text(s["settings_welcome"], Modifier.padding(horizontal = 14.dp, vertical = 10.dp), color = ink, fontSize = 16.sp)
        PillButton(s["text_edit"], { go("textSettings") }, Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp), light = false)
        PillButton(s["themes"], { go("themes") }, Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp), light = false)
        PillButton(s["languages"], { go("languages") }, Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp), light = false)
        PillButton(s["logout"], { sv.signOut() }, Modifier.padding(horizontal = 10.dp, vertical = 4.dp).width(130.dp), light = false, textColor = Color(0xFFFF4D4D))
        Spacer(Modifier.height(20.dp))
    }

    if (choose) AlertDialog(
        onDismissRequest = { choose = false },
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(s["change_profile"], color = MaterialTheme.colorScheme.onSurface) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton(s["change_photo"], { choose = false; runCatching { avatarPicker.launch("image/*") } }, Modifier.fillMaxWidth())
                PillButton(s["change_banner"], { choose = false; runCatching { bannerPicker.launch("image/*") } }, Modifier.fillMaxWidth())
            }
        },
        confirmButton = { TextButton({ choose = false }) { Text(s["cancel"]) } }
    )
}

@Composable
private fun SubPage(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(Modifier.padding(start = 8.dp, end = 16.dp, top = 28.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onBack, Modifier.tvFocus()) { Text("‹", fontSize = 30.sp, color = MaterialTheme.colorScheme.onBackground) }
            Text(title, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
        }
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), content = content)
    }
}

@Composable
private fun RadioRow(selected: Boolean, label: String, onClick: () -> Unit, extra: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().tvFocus().clickable(onClick = onClick).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected, null); Spacer(Modifier.width(12.dp))
        Text(label, Modifier.weight(1f), color = MaterialTheme.colorScheme.onBackground); extra()
    }
}

@Composable
fun TextSettingsPage(vm: AppViewModel, st: UiState, onBack: () -> Unit) {
    val s = LocalStrings.current
    val ink = MaterialTheme.colorScheme.onBackground
    SubPage(s["text_edit"], onBack) {
        Text(s["text_size"], color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        Slider(st.textSize, { vm.setTextSize(it) }, valueRange = 12f..28f)
        Spacer(Modifier.height(14.dp))
        Text(s["bubbles"], color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        RadioRow(st.bubbleMode == BubbleMode.SPLIT, s["bubbles_split"], { vm.setBubbles(BubbleMode.SPLIT) })
        RadioRow(st.bubbleMode == BubbleMode.ALL_LEFT, s["bubbles_left"], { vm.setBubbles(BubbleMode.ALL_LEFT) })
        RadioRow(st.bubbleMode == BubbleMode.ALL_RIGHT, s["bubbles_right"], { vm.setBubbles(BubbleMode.ALL_RIGHT) })
        Spacer(Modifier.height(12.dp))
        Bubble(s["msg_in"], false, st.bubbleMode, st.textSize)
        Spacer(Modifier.height(6.dp))
        Bubble(s["msg_out"], true, st.bubbleMode, st.textSize)
        Spacer(Modifier.height(30.dp))
    }
}

@Composable
fun ThemesPage(vm: AppViewModel, st: UiState, onBack: () -> Unit, onNew: () -> Unit) {
    val s = LocalStrings.current
    SubPage(s["themes"], onBack) {
        (Presets.all + st.customThemes).forEach { t ->
            RadioRow(st.theme.name == t.name, t.name, { vm.selectTheme(t) }) {
                Box(Modifier.size(20.dp).clip(CircleShape).background(Color(t.primary)))
                if (st.customThemes.contains(t)) TextButton({ vm.deleteTheme(t.name) }) { Text("✕") }
            }
        }
        Spacer(Modifier.height(14.dp))
        PillButton(s["new_theme"], onNew, Modifier.fillMaxWidth(), light = false)
        Spacer(Modifier.height(30.dp))
    }
}

@Composable
fun LanguagesPage(vm: AppViewModel, st: UiState, onBack: () -> Unit, onNew: () -> Unit) {
    val s = LocalStrings.current
    SubPage(s["languages"], onBack) {
        (Builtin.langs.values.toList() + st.customLangs).forEach { l ->
            RadioRow(st.langCode == l.code, l.name, { vm.selectLang(l.code) })
        }
        Spacer(Modifier.height(14.dp))
        PillButton(s["new_language"], onNew, Modifier.fillMaxWidth(), light = false)
        Spacer(Modifier.height(30.dp))
    }
}
