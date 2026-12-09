-- BandingJalan FA-3 cloud schema (FullApp spec §4, verbatim intent).
-- Apply via: npx supabase db push   (after `supabase link`)
--        or: paste into Dashboard > SQL Editor.
-- Every table carries user_id; RLS policy per table: auth.uid() = user_id,
-- so the anon key alone grants nothing. Money is bigint (whole rupiah).

create table if not exists public.trip_groups (
  uuid          uuid primary key,
  user_id       uuid not null references auth.users (id) on delete cascade,
  name          text not null,
  people_count  int not null,
  total_budget  bigint not null,
  activity_tags text not null default '',
  created_at    timestamptz not null default now(),
  updated_at    timestamptz not null default now()
);

create table if not exists public.candidates (
  uuid           uuid primary key,
  user_id        uuid not null references auth.users (id) on delete cascade,
  group_uuid     uuid not null references public.trip_groups (uuid) on delete cascade,
  name           text not null,
  admin1         text,
  source         text not null,
  lat            double precision,
  lng            double precision,
  distance_m     double precision,
  duration_s     double precision,
  tags           text not null default '',
  expected_crowd int,
  note           text not null default '',
  updated_at     timestamptz not null default now()
);

create table if not exists public.places (
  uuid           uuid primary key,
  user_id        uuid not null references auth.users (id) on delete cascade,
  candidate_uuid uuid not null references public.candidates (uuid) on delete cascade,
  name           text not null,
  category       text not null default '',
  est_cost       bigint not null default 0,
  source         text not null,
  address        text,
  lat            double precision,
  lng            double precision,
  updated_at     timestamptz not null default now()
);

create table if not exists public.budget_items (
  uuid           uuid primary key,
  user_id        uuid not null references auth.users (id) on delete cascade,
  candidate_uuid uuid not null references public.candidates (uuid) on delete cascade,
  label          text not null,
  est_cost       bigint not null,
  qty            int not null default 1,
  note           text not null default '',
  updated_at     timestamptz not null default now()
);

create table if not exists public.weather_snapshots (
  candidate_uuid uuid not null references public.candidates (uuid) on delete cascade,
  date           date not null,
  user_id        uuid not null references auth.users (id) on delete cascade,
  temp_min       double precision,
  temp_max       double precision,
  precip_prob    int,
  weather_code   int,
  fetched_at     timestamptz not null,
  updated_at     timestamptz not null default now(),
  primary key (candidate_uuid, date)
);

create table if not exists public.decisions (
  group_uuid     uuid primary key references public.trip_groups (uuid) on delete cascade,
  user_id        uuid not null references auth.users (id) on delete cascade,
  candidate_uuid uuid not null references public.candidates (uuid) on delete cascade,
  date           date not null,
  created_at     timestamptz not null default now(),
  updated_at     timestamptz not null default now()
);

create table if not exists public.home_origins (
  user_id    uuid primary key references auth.users (id) on delete cascade,
  name       text not null,
  admin1     text,
  country    text,
  lat        double precision not null,
  lng        double precision not null,
  updated_at timestamptz not null default now()
);

create table if not exists public.vehicle_profiles (
  user_id             uuid primary key references auth.users (id) on delete cascade,
  consumption_kmpl    double precision not null,
  fuel_price_per_liter bigint not null,
  updated_at          timestamptz not null default now()
);

create table if not exists public.tombstones (
  uuid         uuid primary key,
  user_id      uuid not null references auth.users (id) on delete cascade,
  entity_table text not null,
  deleted_at   timestamptz not null
);

-- Helpful indexes for sync pulls.
create index if not exists candidates_group_uuid_idx on public.candidates (group_uuid);
create index if not exists places_candidate_uuid_idx on public.places (candidate_uuid);
create index if not exists budget_items_candidate_uuid_idx on public.budget_items (candidate_uuid);
create index if not exists weather_candidate_idx on public.weather_snapshots (candidate_uuid);
create index if not exists tombstones_user_deleted_idx on public.tombstones (user_id, deleted_at);

-- Row Level Security: owner-only on every table.
alter table public.trip_groups        enable row level security;
alter table public.candidates         enable row level security;
alter table public.places             enable row level security;
alter table public.budget_items       enable row level security;
alter table public.weather_snapshots  enable row level security;
alter table public.decisions          enable row level security;
alter table public.home_origins       enable row level security;
alter table public.vehicle_profiles   enable row level security;
alter table public.tombstones         enable row level security;

create policy trip_groups_owner on public.trip_groups
  for all using (auth.uid() = user_id) with check (auth.uid() = user_id);
create policy candidates_owner on public.candidates
  for all using (auth.uid() = user_id) with check (auth.uid() = user_id);
create policy places_owner on public.places
  for all using (auth.uid() = user_id) with check (auth.uid() = user_id);
create policy budget_items_owner on public.budget_items
  for all using (auth.uid() = user_id) with check (auth.uid() = user_id);
create policy weather_snapshots_owner on public.weather_snapshots
  for all using (auth.uid() = user_id) with check (auth.uid() = user_id);
create policy decisions_owner on public.decisions
  for all using (auth.uid() = user_id) with check (auth.uid() = user_id);
create policy home_origins_owner on public.home_origins
  for all using (auth.uid() = user_id) with check (auth.uid() = user_id);
create policy vehicle_profiles_owner on public.vehicle_profiles
  for all using (auth.uid() = user_id) with check (auth.uid() = user_id);
create policy tombstones_owner on public.tombstones
  for all using (auth.uid() = user_id) with check (auth.uid() = user_id);

-- PostgREST grants for signed-in users only (anon gets nothing: no anon policies).
grant all on public.trip_groups       to authenticated;
grant all on public.candidates        to authenticated;
grant all on public.places            to authenticated;
grant all on public.budget_items      to authenticated;
grant all on public.weather_snapshots to authenticated;
grant all on public.decisions         to authenticated;
grant all on public.home_origins      to authenticated;
grant all on public.vehicle_profiles  to authenticated;
grant all on public.tombstones        to authenticated;
