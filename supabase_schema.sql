-- =====================================================================
-- Reformed Knights International — Supabase Database Setup
-- Paste this entire script into: Supabase Dashboard -> SQL Editor -> Run
-- =====================================================================

-- 1. Admin users allowlist (only UUIDs listed here have admin access)
create table if not exists public.admin_users (
  user_id uuid primary key references auth.users(id) on delete cascade,
  created_at timestamptz not null default now()
);

alter table public.admin_users enable row level security;

drop policy if exists "Admins can read own row" on public.admin_users;
create policy "Admins can read own row"
  on public.admin_users
  for select
  to authenticated
  using (auth.uid() = user_id);

-- Helper function used across RLS policies
create or replace function public.is_admin()
returns boolean
language sql
stable
security definer
set search_path = public
as $$
  select exists (
    select 1 from public.admin_users
    where user_id = auth.uid()
  );
$$;

-- 2. Articles table (public read for published; public submit as pending; admin manage)
create table if not exists public.articles (
  id uuid primary key default gen_random_uuid(),
  author_name text not null check (char_length(trim(author_name)) between 2 and 80),
  title text not null check (char_length(trim(title)) between 3 and 120),
  category text not null check (category in ('Announcement', 'Reflection', 'Community', 'Service', 'Event Note')),
  body text not null check (char_length(trim(body)) between 10 and 5000),
  status text not null default 'pending' check (status in ('pending', 'published')),
  author_id uuid references auth.users(id) on delete set null,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create index if not exists articles_status_created_idx on public.articles (status, created_at desc);

create or replace function public.set_updated_at()
returns trigger
language plpgsql
as $$
begin
  new.updated_at = now();
  return new;
end;
$$;

drop trigger if exists articles_set_updated_at on public.articles;
create trigger articles_set_updated_at
  before update on public.articles
  for each row execute function public.set_updated_at();

alter table public.articles enable row level security;

drop policy if exists "Anyone can read published articles" on public.articles;
create policy "Anyone can read published articles"
  on public.articles
  for select
  to anon, authenticated
  using (status = 'published' or public.is_admin());

drop policy if exists "Guests can submit pending articles" on public.articles;
create policy "Guests can submit pending articles"
  on public.articles
  for insert
  to anon, authenticated
  with check (
    status = 'pending'
    and author_id is null
  );

drop policy if exists "Admins can insert articles" on public.articles;
create policy "Admins can insert articles"
  on public.articles
  for insert
  to authenticated
  with check (public.is_admin());

drop policy if exists "Admins can update articles" on public.articles;
create policy "Admins can update articles"
  on public.articles
  for update
  to authenticated
  using (public.is_admin())
  with check (public.is_admin());

drop policy if exists "Admins can delete articles" on public.articles;
create policy "Admins can delete articles"
  on public.articles
  for delete
  to authenticated
  using (public.is_admin());

-- 3. Community chat messages (public read/post; only admins can mark is_admin or delete)
create table if not exists public.chat_messages (
  id uuid primary key default gen_random_uuid(),
  sender_name text not null check (char_length(trim(sender_name)) between 2 and 40),
  sender_tag text not null default '' check (char_length(sender_tag) <= 16),
  body text not null check (char_length(trim(body)) between 1 and 500),
  is_admin boolean not null default false,
  created_at timestamptz not null default now()
);

create index if not exists chat_messages_created_idx on public.chat_messages (created_at desc);

alter table public.chat_messages enable row level security;

drop policy if exists "Anyone can read chat messages" on public.chat_messages;
create policy "Anyone can read chat messages"
  on public.chat_messages
  for select
  to anon, authenticated
  using (true);

drop policy if exists "Guests can post chat messages" on public.chat_messages;
create policy "Guests can post chat messages"
  on public.chat_messages
  for insert
  to anon, authenticated
  with check (is_admin = false);

drop policy if exists "Admins can post badge messages" on public.chat_messages;
create policy "Admins can post badge messages"
  on public.chat_messages
  for insert
  to authenticated
  with check (public.is_admin());

drop policy if exists "Admins can delete chat messages" on public.chat_messages;
create policy "Admins can delete chat messages"
  on public.chat_messages
  for delete
  to authenticated
  using (public.is_admin());

-- 4. Moderation reports (anyone can submit a report; only admins can view/dismiss)
create table if not exists public.content_reports (
  id uuid primary key default gen_random_uuid(),
  target_type text not null check (target_type in ('article', 'chat')),
  target_id uuid not null,
  reason text not null check (char_length(trim(reason)) between 3 and 500),
  created_at timestamptz not null default now()
);

create index if not exists content_reports_created_idx on public.content_reports (created_at desc);

alter table public.content_reports enable row level security;

drop policy if exists "Anyone can submit a report" on public.content_reports;
create policy "Anyone can submit a report"
  on public.content_reports
  for insert
  to anon, authenticated
  with check (true);

drop policy if exists "Admins can read reports" on public.content_reports;
create policy "Admins can read reports"
  on public.content_reports
  for select
  to authenticated
  using (public.is_admin());

drop policy if exists "Admins can delete reports" on public.content_reports;
create policy "Admins can delete reports"
  on public.content_reports
  for delete
  to authenticated
  using (public.is_admin());

-- 5. Explicit least-privilege grants (required on newer Supabase projects before RLS runs)
grant usage on schema public to anon, authenticated;
grant execute on function public.is_admin() to anon, authenticated;

grant select on table public.admin_users to authenticated;

grant select, insert on table public.articles to anon, authenticated;
grant update, delete on table public.articles to authenticated;

grant select, insert on table public.chat_messages to anon, authenticated;
grant delete on table public.chat_messages to authenticated;

grant insert on table public.content_reports to anon, authenticated;
grant select, delete on table public.content_reports to authenticated;

-- 6. Live typing indicator table (ephemeral sender nickname + timestamp)
create table if not exists public.chat_typing (
  sender_tag text primary key check (char_length(sender_tag) between 2 and 16),
  sender_name text not null check (char_length(trim(sender_name)) between 2 and 40),
  updated_at timestamptz not null default now()
);

alter table public.chat_typing enable row level security;

drop policy if exists "Anyone can read typing indicators" on public.chat_typing;
create policy "Anyone can read typing indicators"
  on public.chat_typing
  for select
  to anon, authenticated
  using (true);

drop policy if exists "Anyone can insert typing indicator" on public.chat_typing;
create policy "Anyone can insert typing indicator"
  on public.chat_typing
  for insert
  to anon, authenticated
  with check (true);

drop policy if exists "Anyone can update typing indicator" on public.chat_typing;
create policy "Anyone can update typing indicator"
  on public.chat_typing
  for update
  to anon, authenticated
  using (true)
  with check (true);

drop policy if exists "Anyone can delete typing indicator" on public.chat_typing;
create policy "Anyone can delete typing indicator"
  on public.chat_typing
  for delete
  to anon, authenticated
  using (true);

grant select, insert, update, delete on table public.chat_typing to anon, authenticated;

-- 7. Server-side chat mute/ban list (Admin-only management; blocks posting in RLS)
create table if not exists public.banned_senders (
  sender_tag text primary key check (char_length(sender_tag) between 2 and 16),
  sender_name text not null default '' check (char_length(sender_name) <= 40),
  reason text not null default '' check (char_length(reason) <= 300),
  created_at timestamptz not null default now()
);

alter table public.banned_senders enable row level security;

drop policy if exists "Admins can manage banned senders" on public.banned_senders;
create policy "Admins can manage banned senders"
  on public.banned_senders
  for all
  to authenticated
  using (public.is_admin())
  with check (public.is_admin());

create or replace function public.is_sender_banned(p_tag text)
returns boolean
language sql
stable
security definer
set search_path = public
as $$
  select exists (
    select 1 from public.banned_senders
    where sender_tag = p_tag
  );
$$;

grant execute on function public.is_sender_banned(text) to anon, authenticated;
grant select, insert, delete on table public.banned_senders to authenticated;

drop policy if exists "Guests can post chat messages" on public.chat_messages;
create policy "Guests can post chat messages"
  on public.chat_messages
  for insert
  to anon, authenticated
  with check (is_admin = false and not public.is_sender_banned(sender_tag));

-- 8. Website member chat access code (bcrypt hash stored server-side; verified via RPC)
create extension if not exists pgcrypto with schema extensions;

create table if not exists public.app_settings (
  key text primary key,
  value text not null,
  updated_at timestamptz not null default now()
);

alter table public.app_settings enable row level security;

drop policy if exists "Admins can manage app settings" on public.app_settings;
create policy "Admins can manage app settings"
  on public.app_settings
  for all
  to authenticated
  using (public.is_admin())
  with check (public.is_admin());

create or replace function public.set_chat_access_code(p_code text)
returns void
language plpgsql
security definer
set search_path = public, extensions
as $$
declare
  v_clean text := trim(coalesce(p_code, ''));
begin
  if not public.is_admin() then
    raise exception 'Only admins can update the chat access code.';
  end if;
  if char_length(v_clean) < 4 or char_length(v_clean) > 64 then
    raise exception 'Access code must be between 4 and 64 characters.';
  end if;
  insert into public.app_settings (key, value, updated_at)
  values ('chat_code_hash', extensions.crypt(v_clean, extensions.gen_salt('bf')), now())
  on conflict (key) do update
    set value = excluded.value,
        updated_at = excluded.updated_at;
end;
$$;

create or replace function public.verify_chat_code(p_code text)
returns boolean
language sql
stable
security definer
set search_path = public, extensions
as $$
  select exists (
    select 1 from public.app_settings
    where key = 'chat_code_hash'
      and value = extensions.crypt(trim(coalesce(p_code, '')), value)
  );
$$;

grant execute on function public.verify_chat_code(text) to anon, authenticated;
grant execute on function public.set_chat_access_code(text) to authenticated;

-- =====================================================================
-- FINAL STEP — MAKE YOURSELF AN ADMIN:
-- 1. In Supabase Dashboard -> Authentication -> Users -> Add user -> Create new user
--    (Enter your email, e.g. godswordgodstruth@gmail.com, choose a strong password,
--     and turn ON "Auto Confirm User".)
-- 2. Then run the single line below in SQL Editor (replace email if needed):
--
-- insert into public.admin_users (user_id)
-- select id from auth.users where lower(email) = 'godswordgodstruth@gmail.com'
-- on conflict do nothing;
-- =====================================================================
