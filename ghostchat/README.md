# Ghostchat 2.0 (Android e Android TV)

Backend: Supabase + LiveKit (chiamate) + Firebase Cloud Messaging (notifiche).

## Novità della 2.0
- Nuovo aspetto (blu navy, pulsanti a pillola, barra di navigazione in basso, banner del profilo).
- Foto e video in chat (video fino a 30 MB), banner e foto profilo modificabili.
- Notifiche di messaggi e chiamate anche ad app chiusa.
- Chiamate e videochiamate con suoneria e servizio in primo piano.

## Da fare una volta (nell'ordine)
1. **Supabase → SQL Editor:** esegui `supabase/migration_v2.sql`.
2. **Supabase → Authentication → Providers → Email:** imposta *Email OTP Length* a **8** (come nel design).
3. **Chiamate:** LiveKit + funzione `livekit-token` (vedi sotto).
4. **Notifiche:** Firebase + funzione `push` + due webhook (vedi sotto).
5. Carica i file su GitHub e fai partire **Actions → Build APK**.

## Chiamate: LiveKit
1. Crea un progetto gratuito su livekit.io (Cloud). Annota URL (`wss://...`), API Key e API Secret.
2. Supabase → **Edge Functions → Deploy a new function → Via Editor**, nome `livekit-token`,
   incolla il contenuto di `supabase/functions/livekit-token/index.ts` e premi Deploy.
3. Supabase → **Edge Functions → Secrets** (o Project Settings → Edge Functions): aggiungi
   `LIVEKIT_URL`, `LIVEKIT_API_KEY`, `LIVEKIT_API_SECRET`.

## Notifiche: Firebase
1. Vai su console.firebase.google.com → **Aggiungi progetto** (Analytics non serve).
2. Nel progetto: **Aggiungi app → Android**, nome pacchetto `com.ghostchat.app`. Scarica `google-services.json`
   e caricalo su GitHub dentro la cartella `ghostchat/app/` (accanto a `build.gradle.kts`).
3. Firebase → ingranaggio → **Impostazioni progetto → Account di servizio → Genera nuova chiave privata**:
   scarica il file JSON (non caricarlo su GitHub!).
4. Supabase → Edge Functions → **Secrets**: aggiungi `FCM_SERVICE_ACCOUNT` incollando **tutto il contenuto** di quel file JSON.
5. Supabase → Edge Functions → nuova funzione `push` (Via Editor), incolla `supabase/functions/push/index.ts`, Deploy.
6. Supabase → **Database → Webhooks → Create a new hook**, due volte:
   - nome `push-messages`, tabella `messages`, evento **Insert**, tipo **Supabase Edge Functions**, funzione `push`, metodo POST;
   - nome `push-calls`, tabella `calls`, evento **Insert**, stessa funzione `push`.

Senza il file `google-services.json` l'app funziona lo stesso, ma senza notifiche ad app chiusa.

## Android TV
Lo stesso APK funziona su telefono e Android TV 9 o superiore (vedi note nel messaggio di aggiornamento).
