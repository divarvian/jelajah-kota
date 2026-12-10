-- =============================================================================
-- JelajahKota — Proposal V2 Full Compliance Upgrade
--   1. public.user_roles (server-side admin RBAC; read own row only, zero self-promotion)
--   2. public.places: district, facilities (text[]), created_by, coordinate-pair check,
--      column-level admin grants, single combined SELECT policies, and catalog-media admin storage policies
--   3. FK delete protection: ON DELETE RESTRICT on reviews, visit_plans, visitor_photos
--   4. public.visit_plans: explicit status ('planned' | 'visited' | 'cancelled') + backfill + index
--   5. Supporting composite indexes aligned with query access patterns
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 1. Admin Role Table (Managed exclusively via SQL / Dashboard migrations)
-- -----------------------------------------------------------------------------
create table if not exists public.user_roles (
    user_id uuid primary key references auth.users (id) on delete cascade,
    role text not null check (role = 'admin'),
    created_at timestamptz not null default timezone('utc', now())
);

revoke all on public.user_roles from anon, authenticated;
grant select on public.user_roles to authenticated;

alter table public.user_roles enable row level security;

drop policy if exists "user_roles_select_own" on public.user_roles;
create policy "user_roles_select_own"
    on public.user_roles for select
    to authenticated
    using ((select auth.uid()) = user_id);

-- -----------------------------------------------------------------------------
-- 2. Extend public.places (district, facilities, created_by) + Admin RLS & Grants
-- -----------------------------------------------------------------------------
alter table public.places
    add column if not exists district text not null default '',
    add column if not exists facilities text[] not null default '{}',
    add column if not exists created_by uuid references auth.users (id) on delete set null;

alter table public.places drop constraint if exists chk_places_name_len;
alter table public.places add constraint chk_places_name_len
    check (length(trim(name)) >= 2 and length(name) <= 120);

alter table public.places drop constraint if exists chk_places_location_len;
alter table public.places add constraint chk_places_location_len
    check (length(trim(location)) >= 3 and length(location) <= 240);

alter table public.places drop constraint if exists chk_places_district_len;
alter table public.places add constraint chk_places_district_len
    check (length(district) <= 80);

alter table public.places drop constraint if exists chk_places_facilities_count;
alter table public.places add constraint chk_places_facilities_count
    check (cardinality(facilities) <= 20);

alter table public.places drop constraint if exists chk_places_coords_pair;
alter table public.places add constraint chk_places_coords_pair
    check ((latitude is null) = (longitude is null));

create index if not exists idx_places_created_by on public.places (created_by)
    where created_by is not null;
create index if not exists idx_places_category_published on public.places (category_id, is_published);

-- Column-level grants keep live aggregate columns (rating, review_count) trigger-only
revoke insert, update, delete on public.places from authenticated;
grant insert (
    id, city_id, category_id, name, location, district, description, facilities,
    duration, min_duration_minutes, max_duration_minutes, ticket_price, ticket_price_amount,
    opening_hours, operational_days, image_url, latitude, longitude, created_by,
    is_popular, is_published
) on public.places to authenticated;
grant update (
    city_id, category_id, name, location, district, description, facilities,
    duration, min_duration_minutes, max_duration_minutes, ticket_price, ticket_price_amount,
    opening_hours, operational_days, image_url, latitude, longitude,
    is_popular, is_published
) on public.places to authenticated;
grant delete on public.places to authenticated;

-- Single policy per role + action avoids multiple_permissive_policies linter warnings
drop policy if exists "places_select_published" on public.places;
drop policy if exists "places_select_anon_published" on public.places;
drop policy if exists "places_select_authenticated" on public.places;

create policy "places_select_anon_published"
    on public.places for select
    to anon
    using (is_published = true);

create policy "places_select_authenticated"
    on public.places for select
    to authenticated
    using (
        is_published = true
        or exists (
            select 1 from public.user_roles ur
            where ur.user_id = (select auth.uid())
              and ur.role = 'admin'
        )
    );

drop policy if exists "places_admin_insert" on public.places;
create policy "places_admin_insert"
    on public.places for insert
    to authenticated
    with check (
        exists (
            select 1 from public.user_roles ur
            where ur.user_id = (select auth.uid())
              and ur.role = 'admin'
        )
        and (created_by is null or created_by = (select auth.uid()))
    );

drop policy if exists "places_admin_update" on public.places;
create policy "places_admin_update"
    on public.places for update
    to authenticated
    using (
        exists (
            select 1 from public.user_roles ur
            where ur.user_id = (select auth.uid())
              and ur.role = 'admin'
        )
    )
    with check (
        exists (
            select 1 from public.user_roles ur
            where ur.user_id = (select auth.uid())
              and ur.role = 'admin'
        )
    );

drop policy if exists "places_admin_delete" on public.places;
create policy "places_admin_delete"
    on public.places for delete
    to authenticated
    using (
        exists (
            select 1 from public.user_roles ur
            where ur.user_id = (select auth.uid())
              and ur.role = 'admin'
        )
    );

-- Official place_photos: allow admin read of drafts + insert/delete cover entries
revoke insert, update, delete on public.place_photos from authenticated;
grant insert (place_id, image_url, sort_order) on public.place_photos to authenticated;
grant delete on public.place_photos to authenticated;

drop policy if exists "place_photos_select_published" on public.place_photos;
drop policy if exists "place_photos_select_anon_published" on public.place_photos;
drop policy if exists "place_photos_select_authenticated" on public.place_photos;

create policy "place_photos_select_anon_published"
    on public.place_photos for select
    to anon
    using (
        exists (
            select 1 from public.places p
            where p.id = place_id and p.is_published = true
        )
    );

create policy "place_photos_select_authenticated"
    on public.place_photos for select
    to authenticated
    using (
        exists (
            select 1 from public.places p
            where p.id = place_id
              and (
                  p.is_published = true
                  or exists (
                      select 1 from public.user_roles ur
                      where ur.user_id = (select auth.uid())
                        and ur.role = 'admin'
                  )
              )
        )
    );

drop policy if exists "place_photos_admin_insert" on public.place_photos;
create policy "place_photos_admin_insert"
    on public.place_photos for insert
    to authenticated
    with check (
        exists (
            select 1 from public.user_roles ur
            where ur.user_id = (select auth.uid())
              and ur.role = 'admin'
        )
    );

drop policy if exists "place_photos_admin_delete" on public.place_photos;
create policy "place_photos_admin_delete"
    on public.place_photos for delete
    to authenticated
    using (
        exists (
            select 1 from public.user_roles ur
            where ur.user_id = (select auth.uid())
              and ur.role = 'admin'
        )
    );

-- Admin write policies on public catalog-media Storage bucket (places/<place_id>/<file>)
drop policy if exists "catalog_media_admin_insert" on storage.objects;
create policy "catalog_media_admin_insert"
    on storage.objects for insert
    to authenticated
    with check (
        bucket_id = 'catalog-media'
        and (storage.foldername(name))[1] = 'places'
        and exists (
            select 1 from public.user_roles ur
            where ur.user_id = (select auth.uid())
              and ur.role = 'admin'
        )
    );

drop policy if exists "catalog_media_admin_update" on storage.objects;
create policy "catalog_media_admin_update"
    on storage.objects for update
    to authenticated
    using (
        bucket_id = 'catalog-media'
        and (storage.foldername(name))[1] = 'places'
        and exists (
            select 1 from public.user_roles ur
            where ur.user_id = (select auth.uid())
              and ur.role = 'admin'
        )
    )
    with check (
        bucket_id = 'catalog-media'
        and (storage.foldername(name))[1] = 'places'
        and exists (
            select 1 from public.user_roles ur
            where ur.user_id = (select auth.uid())
              and ur.role = 'admin'
        )
    );

drop policy if exists "catalog_media_admin_delete" on storage.objects;
create policy "catalog_media_admin_delete"
    on storage.objects for delete
    to authenticated
    using (
        bucket_id = 'catalog-media'
        and (storage.foldername(name))[1] = 'places'
        and exists (
            select 1 from public.user_roles ur
            where ur.user_id = (select auth.uid())
              and ur.role = 'admin'
        )
    );

-- -----------------------------------------------------------------------------
-- 3. Protect User Contributions on Place Delete (ON DELETE RESTRICT)
--    favorites & place_photos remain ON DELETE CASCADE.
-- -----------------------------------------------------------------------------
alter table public.reviews drop constraint if exists reviews_place_id_fkey;
alter table public.reviews
    add constraint reviews_place_id_fkey
    foreign key (place_id) references public.places (id) on delete restrict;

alter table public.visit_plans drop constraint if exists visit_plans_place_id_fkey;
alter table public.visit_plans
    add constraint visit_plans_place_id_fkey
    foreign key (place_id) references public.places (id) on delete restrict;

alter table public.visitor_photos drop constraint if exists visitor_photos_place_id_fkey;
alter table public.visitor_photos
    add constraint visitor_photos_place_id_fkey
    foreign key (place_id) references public.places (id) on delete restrict;

-- -----------------------------------------------------------------------------
-- 4. Explicit Status Column on public.visit_plans ('planned' | 'visited' | 'cancelled')
-- -----------------------------------------------------------------------------
do $$
begin
    if not exists (
        select 1
        from information_schema.columns
        where table_schema = 'public'
          and table_name = 'visit_plans'
          and column_name = 'status'
    ) then
        alter table public.visit_plans
            add column status text not null default 'planned';

        update public.visit_plans
        set status = 'visited'
        where end_date < current_date;
    end if;
end $$;

alter table public.visit_plans drop constraint if exists chk_visit_plans_status;
alter table public.visit_plans
    add constraint chk_visit_plans_status
    check (status in ('planned', 'visited', 'cancelled'));

revoke insert, update on public.visit_plans from authenticated;
grant insert (user_id, place_id, start_date, end_date, visitor_count, notes, status)
    on public.visit_plans to authenticated;
grant update (start_date, end_date, visitor_count, notes, status)
    on public.visit_plans to authenticated;

create index if not exists idx_visit_plans_user_status_date
    on public.visit_plans (user_id, status, start_date asc);

-- -----------------------------------------------------------------------------
-- 5. Supporting Index on favorites(place_id) & visitor_photos global feed
-- -----------------------------------------------------------------------------
create index if not exists idx_favorites_place_id
    on public.favorites (place_id);
create index if not exists idx_visitor_photos_created_desc
    on public.visitor_photos (created_at desc);
