package com.ghostchat.app.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.ghostchat.app.SessionVM

private val TAG_RE = Regex("^[a-z0-9_]{3,20}$")
private const val OTP_LEN = 8   // deve coincidere con "Email OTP Length" in Supabase (vedi README)

@Composable
fun OnboardingScreen(sv: SessionVM) {
    val s = LocalStrings.current
    var email by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var tag by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var photo by remember { mutableStateOf<Uri?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { photo = it }
    val step = if (sv.authed != true) (if (sv.emailSent == null) 0 else 1) else 2

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.Center) {
        Column(
            Modifier.widthIn(max = 480.dp).verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            GhostLogo(if (step == 2) 56 else 84)
            Spacer(Modifier.height(18.dp))
            when (step) {
                0 -> {
                    Text(s["welcome"].uppercase() + "!", fontSize = 22.sp, color = MaterialTheme.colorScheme.onBackground, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(22.dp))
                    PillField(email, { email = it }, s["email_ph"], keyboard = KeyboardType.Email)
                    Spacer(Modifier.height(16.dp))
                    PillButton(s["login"], { sv.sendCode(email.trim()) }, Modifier.width(150.dp), enabled = !sv.busy && email.contains("@"))
                }
                1 -> {
                    Text(s["code_title"], fontSize = 20.sp, color = MaterialTheme.colorScheme.onBackground, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(6.dp))
                    Text(s.fmt("code_sent", sv.emailSent ?: ""), fontSize = 13.sp, color = MaterialTheme.colorScheme.onBackground.copy(alpha = .65f), textAlign = TextAlign.Center)
                    Spacer(Modifier.height(20.dp))
                    OtpBoxes(code, { code = it }, OTP_LEN)
                    Spacer(Modifier.height(18.dp))
                    PillButton(s["next"], { sv.verify(code) }, Modifier.width(150.dp), enabled = !sv.busy && code.length >= 6)
                    TextButton({ sv.emailSent = null; sv.error = null }) { Text("✎ " + (sv.emailSent ?: ""), color = MaterialTheme.colorScheme.onBackground.copy(alpha = .7f), fontSize = 13.sp) }
                }
                else -> {
                    Text(s["profile_title"], fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
                    Spacer(Modifier.height(18.dp))
                    Box(Modifier.size(110.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary)
                        .tvFocus(CircleShape).clickable { runCatching { picker.launch("image/*") } }, contentAlignment = Alignment.Center) {
                        if (photo != null) AsyncImage(photo, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) else Text("📷", fontSize = 36.sp)
                    }
                    TextButton({ runCatching { picker.launch("image/*") } }) { Text(s["choose_photo"], color = MaterialTheme.colorScheme.onBackground.copy(alpha = .8f)) }
                    PillField(name, { name = it }, s["display_name"])
                    Spacer(Modifier.height(10.dp))
                    PillField(tag, { tag = it.lowercase().filter { c -> c.isLetterOrDigit() || c == '_' }.take(20) }, s["tag"], prefix = "@")
                    Spacer(Modifier.height(6.dp))
                    Text(s["tag_hint"], fontSize = 12.sp, color = MaterialTheme.colorScheme.onBackground.copy(alpha = .65f), textAlign = TextAlign.Center)
                    Spacer(Modifier.height(16.dp))
                    PillButton(s["next"], { sv.createProfile(tag, name, photo) }, Modifier.width(150.dp), enabled = !sv.busy && TAG_RE.matches(tag))
                }
            }
            sv.error?.let {
                Spacer(Modifier.height(14.dp))
                Text(s[it], color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
            }
        }
    }
}
