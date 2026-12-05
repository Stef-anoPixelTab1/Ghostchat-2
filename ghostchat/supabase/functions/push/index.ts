// Edge Function "push": invia le notifiche (messaggi e chiamate) tramite Firebase Cloud Messaging.
// Viene chiamata da due Database Webhooks (tabelle messages e calls, evento INSERT).
import { createClient } from "jsr:@supabase/supabase-js@2";

const sb = createClient(Deno.env.get("SUPABASE_URL")!, Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!);
const sa = JSON.parse(Deno.env.get("FCM_SERVICE_ACCOUNT") ?? "{}");

const b64url = (input: ArrayBuffer | string) => {
  const bytes = typeof input === "string" ? new TextEncoder().encode(input) : new Uint8Array(input);
  let s = "";
  bytes.forEach((x) => (s += String.fromCharCode(x)));
  return btoa(s).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
};

let cached: { token: string; exp: number } | null = null;
async function accessToken(): Promise<string> {
  const now = Math.floor(Date.now() / 1000);
  if (cached && cached.exp > now + 60) return cached.token;
  const header = b64url(JSON.stringify({ alg: "RS256", typ: "JWT" }));
  const claim = b64url(JSON.stringify({
    iss: sa.client_email, scope: "https://www.googleapis.com/auth/firebase.messaging",
    aud: "https://oauth2.googleapis.com/token", iat: now, exp: now + 3600,
  }));
  const pem = String(sa.private_key).replace(/-----[^-]+-----/g, "").replace(/\s+/g, "");
  const der = Uint8Array.from(atob(pem), (c) => c.charCodeAt(0));
  const key = await crypto.subtle.importKey("pkcs8", der, { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" }, false, ["sign"]);
  const sig = await crypto.subtle.sign("RSASSA-PKCS1-v1_5", key, new TextEncoder().encode(`${header}.${claim}`));
  const r = await fetch("https://oauth2.googleapis.com/token", {
    method: "POST", headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({ grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer", assertion: `${header}.${claim}.${b64url(sig)}` }),
  });
  const j = await r.json();
  if (!j.access_token) throw new Error("Autenticazione FCM fallita: " + JSON.stringify(j));
  cached = { token: j.access_token, exp: now + 3500 };
  return j.access_token;
}

async function send(token: string, data: Record<string, string>, at: string) {
  const r = await fetch(`https://fcm.googleapis.com/v1/projects/${sa.project_id}/messages:send`, {
    method: "POST",
    headers: { Authorization: `Bearer ${at}`, "Content-Type": "application/json" },
    body: JSON.stringify({ message: { token, data, android: { priority: "HIGH" } } }),
  });
  if (!r.ok) {
    const t = await r.text();
    console.log("FCM", r.status, t);
    if (t.includes("UNREGISTERED") || t.includes("NOT_FOUND")) await sb.from("devices").delete().eq("token", token);
  }
}

const label = (p: { display_name?: string | null; tag?: string } | null) => p?.display_name || "@" + (p?.tag ?? "ghostchat");

Deno.serve(async (req) => {
  try {
    const { table, record } = await req.json();
    const at = await accessToken();

    if (table === "messages") {
      const { data: members } = await sb.from("members").select("user_id")
        .eq("conversation_id", record.conversation_id).neq("user_id", record.sender_id);
      const ids = (members ?? []).map((m) => m.user_id);
      if (ids.length) {
        const { data: sender } = await sb.from("profiles").select("display_name, tag").eq("id", record.sender_id).maybeSingle();
        const body = record.kind === "voice" ? "🎤" : record.kind === "image" ? "📷" : record.kind === "video" ? "🎬" : (record.body ?? "");
        const { data: devs } = await sb.from("devices").select("token").in("user_id", ids);
        await Promise.all((devs ?? []).map((d) =>
          send(d.token, { type: "message", conv: record.conversation_id, title: label(sender), body }, at)));
      }
    } else if (table === "calls" && record.status === "ringing") {
      const { data: caller } = await sb.from("profiles").select("display_name, tag").eq("id", record.caller_id).maybeSingle();
      const { data: devs } = await sb.from("devices").select("token").eq("user_id", record.callee_id);
      await Promise.all((devs ?? []).map((d) =>
        send(d.token, { type: "call", call: record.id, title: label(caller), video: String(!!record.video) }, at)));
    }
    return new Response("ok");
  } catch (e) {
    console.log("push error", String(e));
    return new Response(String(e), { status: 500 });
  }
});
