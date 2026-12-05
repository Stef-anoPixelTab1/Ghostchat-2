package com.ghostchat.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.ghostchat.app.Profile

/** Campo a pillola. light = chiaro (login/codice), altrimenti scuro (aggiungi contatto). */
@Composable
fun PillField(
    value: String, onChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier,
    light: Boolean = true, prefix: String? = null, keyboard: KeyboardType = KeyboardType.Text, enabled: Boolean = true
) {
    val bg = if (light) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
    val fg = if (light) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    BasicTextField(
        value, onChange, modifier = modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(26.dp)).tvFocus(RoundedCornerShape(26.dp)),
        enabled = enabled, singleLine = true, textStyle = TextStyle(color = fg, fontSize = 16.sp),
        cursorBrush = SolidColor(fg), keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        decorationBox = { inner ->
            Row(Modifier.fillMaxSize().background(bg).padding(horizontal = 22.dp), verticalAlignment = Alignment.CenterVertically) {
                if (prefix != null) Text(prefix, color = fg, fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.padding(end = 6.dp))
                Box(Modifier.weight(1f)) {
                    if (value.isEmpty()) Text(placeholder, color = fg.copy(alpha = .55f), fontSize = 16.sp)
                    inner()
                }
            }
        }
    )
}

/** Pulsante a pillola. light = chiaro con testo scuro, altrimenti scuro con testo chiaro. */
@Composable
fun PillButton(
    text: String, onClick: () -> Unit, modifier: Modifier = Modifier, light: Boolean = true,
    enabled: Boolean = true, selected: Boolean = false, textColor: Color? = null
) {
    val bg = if (light) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
    val fg = textColor ?: if (light) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    val shape = RoundedCornerShape(26.dp)
    Box(
        modifier.height(48.dp).clip(shape)
            .background(bg.copy(alpha = if (enabled) 1f else .45f))
            .then(if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onBackground, shape) else Modifier)
            .tvFocus(shape).clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text(text, color = fg, fontSize = 16.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal, textAlign = TextAlign.Center) }
}

@Composable
fun GhostLogo(size: Int = 84) { Text("👻", fontSize = size.sp) }

/** Casella del codice a 8 cifre come nel mockup: 8 "pillole" verticali. */
@Composable
fun OtpBoxes(value: String, onChange: (String) -> Unit, length: Int = 8) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val fill = MaterialTheme.colorScheme.primary
    val ink = MaterialTheme.colorScheme.onPrimary
    BasicTextField(
        value, { v -> onChange(v.filter { it.isDigit() }.take(length)) },
        modifier = Modifier.fillMaxWidth().focusRequester(focus),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        visualTransformation = PasswordVisualTransformation('\u2022'),
        cursorBrush = SolidColor(Color.Transparent), textStyle = TextStyle(color = Color.Transparent),
        decorationBox = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
                repeat(length) { i ->
                    Box(Modifier.width(30.dp).height(44.dp).clip(RoundedCornerShape(14.dp)).background(fill),
                        contentAlignment = Alignment.Center) {
                        if (i < value.length) Text(value[i].toString(), color = ink, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    )
}

// ---------- icone disegnate a mano (nessuna libreria di icone) ----------

@Composable
fun HomeIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(30.dp)) {
        val w = size.width; val h = size.height; val sw = 2.2.dp.toPx()
        val p = Path().apply {
            moveTo(w * .08f, h * .48f); lineTo(w * .5f, h * .08f); lineTo(w * .92f, h * .48f)
            moveTo(w * .2f, h * .42f); lineTo(w * .2f, h * .92f); lineTo(w * .8f, h * .92f); lineTo(w * .8f, h * .42f)
        }
        drawPath(p, color, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun PlusIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(30.dp)) {
        val sw = 2.6.dp.toPx(); val c = Offset(size.width / 2, size.height / 2); val r = size.width / 2 - sw
        drawCircle(color, r, c, style = Stroke(sw))
        drawLine(color, Offset(c.x - r * .5f, c.y), Offset(c.x + r * .5f, c.y), sw, StrokeCap.Round)
        drawLine(color, Offset(c.x, c.y - r * .5f), Offset(c.x, c.y + r * .5f), sw, StrokeCap.Round)
    }
}

/** Barra di navigazione fluttuante a pillola: Chat, Aggiungi, Profilo. */
@Composable
fun BottomNavPill(current: String, me: Profile?, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    val base = MaterialTheme.colorScheme.primary
    val hi = base.copy(alpha = .5f)
    val dark = Color.Black
    val sel = Color(0xFF5E6B7C)
    @Composable fun Slot(id: String, content: @Composable (Boolean) -> Unit) {
        val on = current == id
        val shape = RoundedCornerShape(26.dp)
        Box(
            Modifier.height(46.dp).widthIn(min = 76.dp).clip(shape).background(if (on) hi else Color.Transparent)
                .tvFocus(shape).clickable { onSelect(id) },
            contentAlignment = Alignment.Center
        ) { content(on) }
    }
    Row(
        modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 14.dp).height(56.dp).clip(RoundedCornerShape(30.dp))
            .background(base.copy(alpha = .48f)).padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Slot("list") { on -> HomeIcon(if (on) sel else dark) }
        Slot("add") { on -> PlusIcon(if (on) sel else dark) }
        Slot("settings") { _ ->
            Box(Modifier.size(36.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface), contentAlignment = Alignment.Center) {
                if (me?.avatarUrl != null) AsyncImage(me.avatarUrl, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                else Text((me?.title ?: "?").removePrefix("@").take(1).uppercase(), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
            }
        }
    }
}
