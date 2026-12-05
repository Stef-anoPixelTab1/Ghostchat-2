-- Ghostchat 2.0: esegui questo file UNA VOLTA nel SQL Editor di Supabase
-- (dopo schema.sql, che hai già eseguito).

-- 1) Banner del profilo
alter table public.profiles add column if not exists banner_url text;

-- 2) Foto e video nei messaggi
alter table public.messages drop constraint if exists messages_kind_check;
alter table public.messages add constraint messages_kind_check check (kind in ('text','voice','image','video'));

-- 3) Archivio per foto e video (massimo 50 MB per file, l'app ne accetta 30)
insert into storage.buckets (id, name, public, file_size_limit)
values ('media', 'media', true, 52428800) on conflict (id) do nothing;

drop policy if exists "media read" on storage.objects;
drop policy if exists "media insert own" on storage.objects;
drop policy if exists "media update own" on storage.objects;
create policy "media read" on storage.objects for select to authenticated
  using (bucket_id in ('avatars','voice','media'));
create policy "media insert own" on storage.objects for insert to authenticated
  with check (bucket_id in ('avatars','voice','media') and (storage.foldername(name))[1] = auth.uid()::text);
create policy "media update own" on storage.objects for update to authenticated
  using (bucket_id in ('avatars','voice','media') and (storage.foldername(name))[1] = auth.uid()::text);

-- 4) Telefoni registrati per le notifiche
create table if not exists public.devices (
  token text primary key,
  user_id uuid not null references public.profiles(id) on delete cascade,
  platform text not null default 'android',
  updated_at timestamptz not null default now()
);
alter table public.devices enable row level security;
drop policy if exists "devices own" on public.devices;
create policy "devices own" on public.devices for all to authenticated
  using (user_id = auth.uid()) with check (user_id = auth.uid());
