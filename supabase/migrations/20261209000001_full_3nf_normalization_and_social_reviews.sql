-- =============================================================================
-- JelajahKota — Full 3NF Database Normalization, Public Profiles,
-- Hardened Column-Level Grants & Published-Place RLS, and Social Reviews
-- (1 user = 1 review per place, helpful votes, moderation reports, caption edit)
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 1. Safe Public Profiles (Non-PII subset synced automatically from profiles)
--    Keeps email, phone, birth_date, gender strictly private in public.profiles.
-- -----------------------------------------------------------------------------
create table if not exists public.public_profiles (
    id uuid primary key references public.profiles (id) on delete cascade,
    full_name text not null default 'Penjelajah',
    avatar_url text,
    updated_at timestamptz not null default timezone('utc', now())
);

-- Ensure every existing auth.users row has a corresponding profiles row first
insert into public.profiles (id, full_name, email, city, birth_date, gender)
select
    u.id,
    left(
        coalesce(
            nullif(trim(u.raw_user_meta_data ->> 'full_name'), ''),
            nullif(split_part(coalesce(u.email, ''), '@', 1), ''),
            'Penjelajah'
        ),
        80
    ),
    coalesce(u.email, ''),
    '',
    null,
    null
from auth.users u
where not exists (
    select 1 from public.profiles p where p.id = u.id
)
on conflict (id) do nothing;

-- Backfill public_profiles from all existing profiles
insert into public.public_profiles (id, full_name, avatar_url, updated_at)
select
    p.id,
    coalesce(
        nullif(trim(p.full_name), ''),
        nullif(split_part(coalesce(p.email, ''), '@', 1), ''),
        'Penjelajah'
    ),
    p.avatar_url,
    timezone('utc', now())
from public.profiles p
on conflict (id) do update
set
    full_name = excluded.full_name,
    avatar_url = excluded.avatar_url,
    updated_at = excluded.updated_at;

create or replace function public.sync_public_profile()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
declare
    resolved_name text;
begin
    resolved_name := coalesce(
        nullif(trim(new.full_name), ''),
        nullif(split_part(coalesce(new.email, ''), '@', 1), ''),
        'Penjelajah'
    );

    insert into public.public_profiles (id, full_name, avatar_url, updated_at)
    values (new.id, resolved_name, new.avatar_url, timezone('utc', now()))
    on conflict (id) do update
    set
        full_name = excluded.full_name,
        avatar_url = excluded.avatar_url,
        updated_at = excluded.updated_at;

    return new;
end;
$$;

drop trigger if exists trg_sync_public_profile on public.profiles;
create trigger trg_sync_public_profile
    after insert or update of full_name, avatar_url, email on public.profiles
    for each row execute function public.sync_public_profile();

revoke all on public.public_profiles from anon, authenticated;
grant select on public.public_profiles to anon, authenticated;

alter table public.public_profiles enable row level security;

drop policy if exists "public_profiles_select_all" on public.public_profiles;
create policy "public_profiles_select_all"
    on public.public_profiles for select
    to anon, authenticated
    using (true);

-- -----------------------------------------------------------------------------
-- 2. Harden public.profiles (Protect email column + track avatar_storage_path)
-- -----------------------------------------------------------------------------
alter table public.profiles
    add column if not exists avatar_storage_path text;

alter table public.profiles drop constraint if exists chk_profiles_avatar_storage_path_owner;
alter table public.profiles add constraint chk_profiles_avatar_storage_path_owner
    check (
        avatar_storage_path is null
        or avatar_storage_path = ''
        or avatar_storage_path like (id::text || '/%')
    );

-- Column-level grants: authenticated users CANNOT modify email directly via API
revoke insert, update on public.profiles from authenticated;
grant insert (id, full_name, phone, city, bio, birth_date, gender, avatar_url, avatar_storage_path)
    on public.profiles to authenticated;
grant update (full_name, phone, city, bio, birth_date, gender, avatar_url, avatar_storage_path)
    on public.profiles to authenticated;

-- Sync email automatically when changed in auth.users
create or replace function public.handle_auth_user_email_updated()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
begin
    update public.profiles
    set email = coalesce(new.email, '')
    where id = new.id;
    return new;
end;
$$;

drop trigger if exists on_auth_user_email_updated on auth.users;
create trigger on_auth_user_email_updated
    after update of email on auth.users
    for each row
    when (old.email is distinct from new.email)
    execute function public.handle_auth_user_email_updated();

-- -----------------------------------------------------------------------------
-- 3. Normalize public.reviews (3NF + 1 user = 1 review + helpful_count + 5..2000)
-- -----------------------------------------------------------------------------
-- Remove any duplicate test reviews safely, keeping the latest per (place_id, user_id)
delete from public.reviews r
using (
    select id
    from (
        select
            id,
            row_number() over (
                partition by place_id, user_id
                order by updated_at desc, created_at desc, id desc
            ) as rn
        from public.reviews
    ) ranked
    where ranked.rn > 1
) dup
where r.id = dup.id;

-- Pad any legacy test review shorter than 5 chars so constraint migration cannot fail
update public.reviews
set content = rpad(trim(content), 5, '.')
where length(trim(content)) < 5;

-- Drop legacy anonymous content check constraint(s) safely
do $$
declare
    con record;
begin
    for con in
        select c.conname
        from pg_constraint c
        join pg_class t on t.oid = c.conrelid
        join pg_namespace n on n.oid = t.relnamespace
        where n.nspname = 'public'
          and t.relname = 'reviews'
          and c.contype = 'c'
          and pg_get_constraintdef(c.oid) ilike '%content%'
    loop
        execute format('alter table public.reviews drop constraint if exists %I', con.conname);
    end loop;
end $$;

alter table public.reviews
    add constraint chk_reviews_content_len
    check (length(trim(content)) >= 5 and length(content) <= 2000);

alter table public.reviews
    add column if not exists helpful_count integer not null default 0;

alter table public.reviews drop constraint if exists chk_reviews_helpful_count_nonneg;
alter table public.reviews
    add constraint chk_reviews_helpful_count_nonneg
    check (helpful_count >= 0);

-- Foreign key to public_profiles for native PostgREST embedded author joins
alter table public.reviews drop constraint if exists reviews_user_id_public_profile_fkey;
alter table public.reviews
    add constraint reviews_user_id_public_profile_fkey
    foreign key (user_id) references public.public_profiles (id) on delete cascade;

-- Drop denormalized snapshot columns (live data now comes from public_profiles)
alter table public.reviews
    drop column if exists author_name,
    drop column if exists author_avatar_url;

-- Enforce 1 user = 1 review per destination
alter table public.reviews drop constraint if exists uq_reviews_place_user;
alter table public.reviews
    add constraint uq_reviews_place_user unique (place_id, user_id);

create index if not exists idx_reviews_place_helpful
    on public.reviews (place_id, helpful_count desc, created_at desc);

-- Ensure liking a review (updating helpful_count) does NOT stamp updated_at as "Diedit"
drop trigger if exists trg_reviews_updated_at on public.reviews;
create trigger trg_reviews_updated_at
    before update of rating, content on public.reviews
    for each row
    when (old.rating is distinct from new.rating or old.content is distinct from new.content)
    execute function public.set_updated_at();

-- Ensure liking a review does NOT redundantly recalculate places.rating
drop trigger if exists trg_sync_place_review_stats on public.reviews;
create trigger trg_sync_place_review_stats
    after insert or delete or update of rating, place_id on public.reviews
    for each row execute function public.sync_place_review_stats();

-- Column-level grants prevent clients from forging helpful_count or switching owner/place
revoke insert, update on public.reviews from authenticated;
grant insert (place_id, user_id, rating, content) on public.reviews to authenticated;
grant update (rating, content) on public.reviews to authenticated;

-- Tighten RLS to published places (owner can still view their own review in My Reviews)
drop policy if exists "reviews_select_public" on public.reviews;
create policy "reviews_select_public"
    on public.reviews for select
    to anon, authenticated
    using (
        exists (
            select 1 from public.places p
            where p.id = place_id and p.is_published = true
        )
        or (select auth.uid()) = user_id
    );

drop policy if exists "reviews_insert_own" on public.reviews;
create policy "reviews_insert_own"
    on public.reviews for insert
    to authenticated
    with check (
        (select auth.uid()) = user_id
        and exists (
            select 1 from public.places p
            where p.id = place_id and p.is_published = true
        )
    );

-- -----------------------------------------------------------------------------
-- 4. Review Helpful Votes (1 vote per user per review; cannot vote own review)
-- -----------------------------------------------------------------------------
create table if not exists public.review_helpful_votes (
    review_id uuid not null references public.reviews (id) on delete cascade,
    user_id uuid not null references auth.users (id) on delete cascade,
    created_at timestamptz not null default timezone('utc', now()),
    primary key (review_id, user_id)
);

create index if not exists idx_review_helpful_votes_user_id
    on public.review_helpful_votes (user_id);

create or replace function public.sync_review_helpful_count()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
declare
    target_review_id uuid;
begin
    target_review_id := coalesce(new.review_id, old.review_id);

    update public.reviews r
    set helpful_count = (
        select count(*)::integer
        from public.review_helpful_votes v
        where v.review_id = target_review_id
    )
    where r.id = target_review_id;

    return null;
end;
$$;

drop trigger if exists trg_sync_review_helpful_count on public.review_helpful_votes;
create trigger trg_sync_review_helpful_count
    after insert or delete on public.review_helpful_votes
    for each row execute function public.sync_review_helpful_count();

revoke all on public.review_helpful_votes from anon, authenticated;
grant select, insert, delete on public.review_helpful_votes to authenticated;

alter table public.review_helpful_votes enable row level security;

drop policy if exists "review_helpful_select_own" on public.review_helpful_votes;
create policy "review_helpful_select_own"
    on public.review_helpful_votes for select
    to authenticated
    using ((select auth.uid()) = user_id);

drop policy if exists "review_helpful_insert_own" on public.review_helpful_votes;
create policy "review_helpful_insert_own"
    on public.review_helpful_votes for insert
    to authenticated
    with check (
        (select auth.uid()) = user_id
        and exists (
            select 1
            from public.reviews r
            join public.places p on p.id = r.place_id
            where r.id = review_id
              and p.is_published = true
              and r.user_id <> (select auth.uid())
        )
    );

drop policy if exists "review_helpful_delete_own" on public.review_helpful_votes;
create policy "review_helpful_delete_own"
    on public.review_helpful_votes for delete
    to authenticated
    using ((select auth.uid()) = user_id);

-- -----------------------------------------------------------------------------
-- 5. Review Moderation Reports (1 report per user per review; no self-reports)
-- -----------------------------------------------------------------------------
create table if not exists public.review_reports (
    id uuid primary key default gen_random_uuid(),
    review_id uuid not null references public.reviews (id) on delete cascade,
    reporter_id uuid not null references auth.users (id) on delete cascade,
    reason text not null check (reason in ('spam', 'inappropriate', 'misleading', 'harassment', 'other')),
    details text not null default '' check (length(details) <= 500),
    status text not null default 'pending' check (status in ('pending', 'reviewed', 'dismissed')),
    created_at timestamptz not null default timezone('utc', now()),
    constraint uq_review_reports_review_reporter unique (review_id, reporter_id)
);

create index if not exists idx_review_reports_reporter
    on public.review_reports (reporter_id);
create index if not exists idx_review_reports_status_created
    on public.review_reports (status, created_at desc);

revoke all on public.review_reports from anon, authenticated;
grant select on public.review_reports to authenticated;
grant insert (review_id, reporter_id, reason, details) on public.review_reports to authenticated;

alter table public.review_reports enable row level security;

drop policy if exists "review_reports_select_own" on public.review_reports;
create policy "review_reports_select_own"
    on public.review_reports for select
    to authenticated
    using ((select auth.uid()) = reporter_id);

drop policy if exists "review_reports_insert_own" on public.review_reports;
create policy "review_reports_insert_own"
    on public.review_reports for insert
    to authenticated
    with check (
        (select auth.uid()) = reporter_id
        and exists (
            select 1
            from public.reviews r
            join public.places p on p.id = r.place_id
            where r.id = review_id
              and p.is_published = true
              and r.user_id <> (select auth.uid())
        )
    );

-- -----------------------------------------------------------------------------
-- 6. Normalize public.visitor_photos + Support Own Caption Update
-- -----------------------------------------------------------------------------
alter table public.visitor_photos drop constraint if exists visitor_photos_user_id_public_profile_fkey;
alter table public.visitor_photos
    add constraint visitor_photos_user_id_public_profile_fkey
    foreign key (user_id) references public.public_profiles (id) on delete cascade;

alter table public.visitor_photos
    drop column if exists uploader_name,
    add column if not exists updated_at timestamptz not null default timezone('utc', now());

drop trigger if exists trg_visitor_photos_updated_at on public.visitor_photos;
create trigger trg_visitor_photos_updated_at
    before update of caption on public.visitor_photos
    for each row
    when (old.caption is distinct from new.caption)
    execute function public.set_updated_at();

grant update (caption) on public.visitor_photos to authenticated;

drop policy if exists "visitor_photos_select_public" on public.visitor_photos;
create policy "visitor_photos_select_public"
    on public.visitor_photos for select
    to anon, authenticated
    using (
        exists (
            select 1 from public.places p
            where p.id = place_id and p.is_published = true
        )
        or (select auth.uid()) = user_id
    );

drop policy if exists "visitor_photos_insert_own" on public.visitor_photos;
create policy "visitor_photos_insert_own"
    on public.visitor_photos for insert
    to authenticated
    with check (
        (select auth.uid()) = user_id
        and storage_path like ((select auth.uid())::text || '/%')
        and exists (
            select 1 from public.places p
            where p.id = place_id and p.is_published = true
        )
    );

drop policy if exists "visitor_photos_update_own" on public.visitor_photos;
create policy "visitor_photos_update_own"
    on public.visitor_photos for update
    to authenticated
    using ((select auth.uid()) = user_id)
    with check ((select auth.uid()) = user_id);

-- -----------------------------------------------------------------------------
-- 7. Normalize public.visit_plans (Join places live for name, location, image)
-- -----------------------------------------------------------------------------
alter table public.visit_plans
    drop column if exists place_name,
    drop column if exists place_location;

revoke update on public.visit_plans from authenticated;
grant update (start_date, end_date, visitor_count, notes)
    on public.visit_plans to authenticated;

-- -----------------------------------------------------------------------------
-- 8. Normalize public.places (Join cities & categories live for master names)
-- -----------------------------------------------------------------------------
alter table public.places
    drop column if exists city_name,
    drop column if exists category_name;

-- Re-sync place aggregates & review helpful_counts once after dedupe
update public.reviews r
set helpful_count = coalesce((
    select count(*)::integer from public.review_helpful_votes v where v.review_id = r.id
), 0);

update public.places p
set
    review_count = coalesce(stats.cnt, 0),
    rating = coalesce(stats.avg_rating, 0.00)
from (
    select
        pl.id as place_id,
        count(r.id)::integer as cnt,
        round(avg(r.rating)::numeric, 2) as avg_rating
    from public.places pl
    left join public.reviews r on r.place_id = pl.id
    group by pl.id
) stats
where p.id = stats.place_id;
