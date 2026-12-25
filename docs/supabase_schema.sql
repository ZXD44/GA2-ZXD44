-- Run this SQL in Supabase Dashboard -> SQL Editor to enable Cloud Save & Skin sync.
-- Also disable "Confirm email" under Authentication -> Providers -> Email for instant sign-up.

create table if not exists public.ga2_saves (
  user_id uuid primary key references auth.users(id) on delete cascade,
  player_name text not null,
  save_b64 text not null,
  updated_at timestamptz not null default now()
);
alter table public.ga2_saves enable row level security;
drop policy if exists "own save" on public.ga2_saves;
create policy "own save" on public.ga2_saves
  for all using (auth.uid() = user_id) with check (auth.uid() = user_id);

create table if not exists public.ga2_skins (
  user_id uuid not null references auth.users(id) on delete cascade,
  skin_id integer not null,
  skin_b64 text not null,
  updated_at timestamptz not null default now(),
  primary key (user_id, skin_id)
);
alter table public.ga2_skins enable row level security;
drop policy if exists "own skins" on public.ga2_skins;
create policy "own skins" on public.ga2_skins
  for all using (auth.uid() = user_id) with check (auth.uid() = user_id);
