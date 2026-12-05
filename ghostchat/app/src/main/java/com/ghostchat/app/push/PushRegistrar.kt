package com.ghostchat.app.push

import android.content.Context
import com.ghostchat.app.Backend
import com.ghostchat.app.DeviceRow
import com.google.firebase.messaging.FirebaseMessaging
import io.github.jan.supabase.gotrue.auth
import io.github.jan.supabase.postgrest.from
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Collega questo telefono alle notifiche: il "token" Firebase viene salvato su Supabase per l'utente. */
object PushRegistrar {
    private const val PREFS = "push"

    fun saveToken(ctx: Context, token: String) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("token", token).apply()
    }

    private fun savedToken(ctx: Context): String? = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("token", null)

    suspend fun upload(token: String) {
        if (!Backend.configured) return
        val uid = Backend.client.auth.currentUserOrNull()?.id ?: return
        runCatching { Backend.client.from("devices").upsert(DeviceRow(uid, token)) }
    }

    /** Se Firebase non è configurato (manca google-services.json) non succede nulla. */
    fun refresh(ctx: Context, scope: CoroutineScope) {
        runCatching {
            FirebaseMessaging.getInstance().token.addOnSuccessListener { t ->
                saveToken(ctx, t)
                scope.launch { upload(t) }
            }
        }
    }

    suspend fun remove(ctx: Context) {
        val t = savedToken(ctx) ?: return
        runCatching { Backend.client.from("devices").delete { filter { eq("token", t) } } }
    }
}
