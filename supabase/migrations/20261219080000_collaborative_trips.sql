-- BandingJalan Multi-User Collaborative Editing migration.
-- Adds trip_members + trip_invites, shared RLS policies, owner preservation trigger,
-- and invite/join/member-list RPCs callable via PostgREST.

create table if not exists public.trip_members (
  group_uuid uuid not null references public.trip_groups (uuid) on delete cascade,
  user_id    uuid not null references auth.users (id) on delete cascade,
  user_email text not null default '',
  role       text not null default 'editor' check (role in ('owner', 'editor')),
  joined_at  timestamptz not null default now(),
  primary key (group_uuid, user_id)
);

create table if not exists public.trip_invites (
  code       text primary key,
  group_uuid uuid not null unique references public.trip_groups (uuid) on delete cascade,
  created_by uuid not null references auth.users (id) on delete cascade,
  created_at timestamptz not null default now()
);

create index if not exists trip_members_user_idx on public.trip_members (user_id);
create index if not exists trip_invites_group_idx on public.trip_invites (group_uuid);

-- SECURITY DEFINER helpers avoid recursive RLS checks across tables.
create or replace function public.can_access_trip(p_group_uuid uuid)
returns boolean
language sql
security definer
stable
set search_path = public
as $$
  select exists (
    select 1 from public.trip_groups g
    where g.uuid = p_group_uuid and g.user_id = auth.uid()
  ) or exists (
    select 1 from public.trip_members m
    where m.group_uuid = p_group_uuid and m.user_id = auth.uid()
  );
$$;

create or replace function public.can_access_candidate(p_candidate_uuid uuid)
returns boolean
language sql
security definer
stable
set search_path = public
as $$
  select exists (
    select 1 from public.candidates c
    where c.uuid = p_candidate_uuid
      and public.can_access_trip(c.group_uuid)
  );
$$;

-- Keep original trip_groups.user_id intact when a collaborator edits a shared trip.
create or replace function public.preserve_trip_group_owner()
returns trigger
language plpgsql
as $$
begin
  new.user_id := old.user_id;
  return new;
end;
$$;

drop trigger if exists trg_preserve_trip_group_owner on public.trip_groups;
create trigger trg_preserve_trip_group_owner
  before update on public.trip_groups
  for each row execute function public.preserve_trip_group_owner();

-- Enable RLS on new collaboration tables.
alter table public.trip_members enable row level security;
alter table public.trip_invites enable row level security;

drop policy if exists trip_members_access on public.trip_members;
create policy trip_members_access on public.trip_members
  for select using (public.can_access_trip(group_uuid));

drop policy if exists trip_invites_access on public.trip_invites;
create policy trip_invites_access on public.trip_invites
  for select using (public.can_access_trip(group_uuid));

-- Upgrade existing trip-scoped tables from owner-only to owner + collaborators.
drop policy if exists trip_groups_owner on public.trip_groups;
drop policy if exists trip_groups_collab_select on public.trip_groups;
drop policy if exists trip_groups_collab_insert on public.trip_groups;
drop policy if exists trip_groups_collab_update on public.trip_groups;
drop policy if exists trip_groups_collab_delete on public.trip_groups;

create policy trip_groups_collab_select on public.trip_groups
  for select using (public.can_access_trip(uuid));
create policy trip_groups_collab_insert on public.trip_groups
  for insert with check (auth.uid() = user_id);
create policy trip_groups_collab_update on public.trip_groups
  for update using (public.can_access_trip(uuid))
  with check (public.can_access_trip(uuid));
create policy trip_groups_collab_delete on public.trip_groups
  for delete using (auth.uid() = user_id);

drop policy if exists candidates_owner on public.candidates;
drop policy if exists candidates_collab on public.candidates;
create policy candidates_collab on public.candidates
  for all using (public.can_access_trip(group_uuid))
  with check (public.can_access_trip(group_uuid));

drop policy if exists places_owner on public.places;
drop policy if exists places_collab on public.places;
create policy places_collab on public.places
  for all using (public.can_access_candidate(candidate_uuid))
  with check (public.can_access_candidate(candidate_uuid));

drop policy if exists budget_items_owner on public.budget_items;
drop policy if exists budget_items_collab on public.budget_items;
create policy budget_items_collab on public.budget_items
  for all using (public.can_access_candidate(candidate_uuid))
  with check (public.can_access_candidate(candidate_uuid));

drop policy if exists weather_snapshots_owner on public.weather_snapshots;
drop policy if exists weather_snapshots_collab on public.weather_snapshots;
create policy weather_snapshots_collab on public.weather_snapshots
  for all using (public.can_access_candidate(candidate_uuid))
  with check (public.can_access_candidate(candidate_uuid));

drop policy if exists decisions_owner on public.decisions;
drop policy if exists decisions_collab on public.decisions;
create policy decisions_collab on public.decisions
  for all using (public.can_access_trip(group_uuid))
  with check (public.can_access_trip(group_uuid));

-- RPC 1: Create or retrieve a 6-character invite code for a trip.
create or replace function public.create_trip_invite(p_group_uuid uuid)
returns text
language plpgsql
security definer
set search_path = public
as $$
declare
  v_uid uuid := auth.uid();
  v_existing text;
  v_code text;
  v_alphabet constant text := 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
  v_owner_id uuid;
  v_owner_email text;
  i int;
begin
  if v_uid is null then
    raise exception 'Belum masuk ke akun.';
  end if;
  if not public.can_access_trip(p_group_uuid) then
    raise exception 'Anda tidak memiliki akses ke trip ini.';
  end if;

  select g.user_id into v_owner_id from public.trip_groups g where g.uuid = p_group_uuid;
  select coalesce(u.email, '') into v_owner_email from auth.users u where u.id = v_owner_id;
  if v_owner_id is not null then
    insert into public.trip_members (group_uuid, user_id, user_email, role)
    values (p_group_uuid, v_owner_id, coalesce(v_owner_email, ''), 'owner')
    on conflict (group_uuid, user_id) do nothing;
  end if;

  select ti.code into v_existing from public.trip_invites ti where ti.group_uuid = p_group_uuid;
  if v_existing is not null then
    return v_existing;
  end if;

  loop
    v_code := '';
    for i in 1..6 loop
      v_code := v_code || substr(v_alphabet, 1 + floor(random() * length(v_alphabet))::int, 1);
    end loop;
    begin
      insert into public.trip_invites (code, group_uuid, created_by)
      values (v_code, p_group_uuid, v_uid);
      return v_code;
    exception when unique_violation then
      -- Retry if code collided or concurrent insert won on group_uuid.
      select ti.code into v_existing from public.trip_invites ti where ti.group_uuid = p_group_uuid;
      if v_existing is not null then
        return v_existing;
      end if;
    end;
  end loop;
end;
$$;

-- RPC 2: Join a shared trip using its 6-character invite code.
create or replace function public.join_trip_by_code(p_code text)
returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare
  v_uid uuid := auth.uid();
  v_email text := coalesce(auth.jwt() ->> 'email', '');
  v_clean text := upper(regexp_replace(coalesce(p_code, ''), '[^A-Za-z0-9]', '', 'g'));
  v_group_uuid uuid;
  v_group_name text;
begin
  if v_uid is null then
    raise exception 'Belum masuk ke akun.';
  end if;
  if length(v_clean) < 4 then
    raise exception 'Kode undangan tidak valid.';
  end if;

  select ti.group_uuid, tg.name
    into v_group_uuid, v_group_name
  from public.trip_invites ti
  join public.trip_groups tg on tg.uuid = ti.group_uuid
  where ti.code = v_clean;

  if v_group_uuid is null then
    raise exception 'Kode undangan tidak ditemukan.';
  end if;

  insert into public.trip_members (group_uuid, user_id, user_email, role)
  values (v_group_uuid, v_uid, v_email, 'editor')
  on conflict (group_uuid, user_id) do update
    set user_email = excluded.user_email;

  return jsonb_build_object(
    'group_uuid', v_group_uuid,
    'group_name', v_group_name,
    'code', v_clean
  );
end;
$$;

-- RPC 3: List all collaborators (owner + editors) of a trip.
create or replace function public.list_trip_members(p_group_uuid uuid)
returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare
  v_result jsonb;
begin
  if auth.uid() is null or not public.can_access_trip(p_group_uuid) then
    raise exception 'Anda tidak memiliki akses ke trip ini.';
  end if;

  with combined as (
    select g.user_id, coalesce(u.email, '') as email, 'owner'::text as role, g.created_at as joined_at
    from public.trip_groups g
    left join auth.users u on u.id = g.user_id
    where g.uuid = p_group_uuid
    union all
    select m.user_id, coalesce(nullif(m.user_email, ''), u.email, '') as email, m.role, m.joined_at
    from public.trip_members m
    left join auth.users u on u.id = m.user_id
    where m.group_uuid = p_group_uuid
  ),
  dedup as (
    select distinct on (user_id) user_id, email, role, joined_at
    from combined
    order by user_id, (case when role = 'owner' then 0 else 1 end), joined_at asc
  )
  select coalesce(
    jsonb_agg(
      jsonb_build_object(
        'user_id', user_id,
        'email', email,
        'role', role,
        'joined_at', joined_at
      )
      order by (case when role = 'owner' then 0 else 1 end), joined_at asc
    ),
    '[]'::jsonb
  )
  into v_result
  from dedup;

  return v_result;
end;
$$;

grant select on public.trip_members to authenticated;
grant select on public.trip_invites to authenticated;
grant execute on function public.can_access_trip(uuid) to authenticated;
grant execute on function public.can_access_candidate(uuid) to authenticated;
grant execute on function public.create_trip_invite(uuid) to authenticated;
grant execute on function public.join_trip_by_code(text) to authenticated;
grant execute on function public.list_trip_members(uuid) to authenticated;
