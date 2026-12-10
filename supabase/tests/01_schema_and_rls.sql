-- =============================================================================
-- pgTAP Tests: 3NF Schema, Constraints, Live Triggers, Column Grants & RLS
-- Run locally with: supabase test db
-- =============================================================================
begin;
select plan(55);

-- 1. Core tables exist
select has_table('public', 'profiles', 'profiles table exists');
select has_table('public', 'public_profiles', 'public_profiles table exists');
select has_table('public', 'user_roles', 'user_roles table exists');
select has_table('public', 'cities', 'cities table exists');
select has_table('public', 'categories', 'categories table exists');
select has_table('public', 'places', 'places table exists');
select has_table('public', 'reviews', 'reviews table exists');
select has_table('public', 'review_helpful_votes', 'review_helpful_votes table exists');
select has_table('public', 'review_reports', 'review_reports table exists');
select has_table('public', 'favorites', 'favorites table exists');
select has_table('public', 'visit_plans', 'visit_plans table exists');
select has_table('public', 'visitor_photos', 'visitor_photos table exists');

-- 2. Denormalized duplicate columns removed (3NF verification)
select hasnt_column('public', 'reviews', 'author_name', 'reviews no longer duplicates author_name');
select hasnt_column('public', 'reviews', 'author_avatar_url', 'reviews no longer duplicates author_avatar_url');
select hasnt_column('public', 'visitor_photos', 'uploader_name', 'visitor_photos no longer duplicates uploader_name');
select hasnt_column('public', 'visit_plans', 'place_name', 'visit_plans no longer duplicates place_name');
select hasnt_column('public', 'places', 'city_name', 'places no longer duplicates city_name');

-- 3. RLS enabled on all public tables & SECURITY DEFINER triggers locked down
select is(
    (select count(*)::int from pg_tables where schemaname = 'public' and rowsecurity = false),
    0,
    'RLS is enabled on all tables in public schema'
);
select is(
    (
        select count(*)::int
        from pg_proc p
        join pg_namespace n on n.oid = p.pronamespace
        where n.nspname = 'public'
          and p.prosecdef = true
          and has_function_privilege('anon', p.oid, 'EXECUTE')
    ),
    0,
    'anon cannot execute any SECURITY DEFINER function in public schema'
);
select is(
    (
        select count(*)::int
        from pg_proc p
        join pg_namespace n on n.oid = p.pronamespace
        where n.nspname = 'public'
          and p.prosecdef = true
          and has_function_privilege('authenticated', p.oid, 'EXECUTE')
    ),
    0,
    'authenticated cannot execute any SECURITY DEFINER function in public schema'
);

-- 4. Seeded users + unpublished test place
insert into auth.users (id, email, raw_user_meta_data, aud, role)
values
    ('11111111-1111-1111-1111-111111111111', 'user_a@jelajahkota.id', '{"full_name":"User A"}'::jsonb, 'authenticated', 'authenticated'),
    ('22222222-2222-2222-2222-222222222222', 'user_b@jelajahkota.id', '{"full_name":"User B"}'::jsonb, 'authenticated', 'authenticated')
on conflict (id) do nothing;

insert into public.places (id, city_id, category_id, name, location, is_published)
values ('place_hidden', 'malang', 'cat_city', 'Hidden Draft', 'Malang', false)
on conflict (id) do update set is_published = false;

-- 4b. Profile defaults, public_profiles sync, and CHECK constraints
select is(
    (select city from public.profiles where id = '11111111-1111-1111-1111-111111111111'),
    '',
    'new profile does not force a default city at signup'
);
select is(
    (select full_name from public.public_profiles where id = '11111111-1111-1111-1111-111111111111'),
    'User A',
    'trigger automatically populates public_profiles on signup'
);
select throws_ok(
    $$update public.profiles set gender = 'invalid_value' where id = '11111111-1111-1111-1111-111111111111'$$,
    '23514',
    null,
    'profiles rejects invalid gender value'
);
select throws_ok(
    $$update public.profiles set phone = 'not-a-phone' where id = '11111111-1111-1111-1111-111111111111'$$,
    '23514',
    null,
    'profiles rejects non-numeric phone value'
);
select throws_ok(
    $$update public.profiles set birth_date = date '2099-01-01' where id = '11111111-1111-1111-1111-111111111111'$$,
    '23514',
    null,
    'profiles rejects future birth_date'
);

-- 5. Anon can read published places & public_profiles, never PII profiles or private visit_plans
set local role anon;
select ok(
    (select count(*) >= 5 from public.places),
    'anon can read published Malang places'
);
select ok(
    (select count(*) >= 2 from public.public_profiles),
    'anon can read non-PII public_profiles'
);
select throws_ok(
    $$select * from public.profiles$$,
    '42501',
    null,
    'anon cannot read private PII profiles table'
);
select throws_ok(
    $$insert into public.places (id, city_id, category_id, name, location) values ('hack', 'malang', 'cat_city', 'Hack', 'Malang')$$,
    '42501',
    null,
    'anon cannot insert places'
);
select throws_ok(
    $$select * from public.visit_plans$$,
    '42501',
    null,
    'anon has no SELECT privilege on private visit_plans'
);
reset role;

-- 6. User A ownership, protected email column, live profile sync, 1 review per place, min 5 chars
set local role authenticated;
select set_config('request.jwt.claim.sub', '11111111-1111-1111-1111-111111111111', true);

select throws_ok(
    $$update public.profiles set email = 'spoofed@evil.test' where id = '11111111-1111-1111-1111-111111111111'$$,
    '42501',
    null,
    'authenticated user cannot directly modify profiles.email column'
);

update public.profiles set full_name = 'Arvian Live' where id = '11111111-1111-1111-1111-111111111111';
select is(
    (select full_name from public.public_profiles where id = '11111111-1111-1111-1111-111111111111'),
    'Arvian Live',
    'updating profiles.full_name automatically syncs public_profiles'
);

insert into public.favorites (user_id, place_id)
values ('11111111-1111-1111-1111-111111111111', 'place_jodipan');

insert into public.visit_plans (user_id, place_id, start_date, end_date, visitor_count, notes)
values ('11111111-1111-1111-1111-111111111111', 'place_jodipan', '2026-12-20', '2026-12-21', 2, 'Pagi hari');

select throws_ok(
    $$insert into public.reviews (place_id, user_id, rating, content)
      values ('place_jodipan', '11111111-1111-1111-1111-111111111111', 5.0, 'Ok')$$,
    '23514',
    null,
    'reviews rejects content shorter than 5 characters'
);

select throws_ok(
    $$insert into public.reviews (place_id, user_id, rating, content)
      values ('place_hidden', '11111111-1111-1111-1111-111111111111', 5.0, 'Coba komen hidden place')$$,
    '42501',
    null,
    'RLS rejects reviews on unpublished places'
);

insert into public.reviews (id, place_id, user_id, rating, content)
values ('aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa', 'place_jodipan', '11111111-1111-1111-1111-111111111111', 5.0, 'Sangat keren sekali!');

select throws_ok(
    $$insert into public.reviews (place_id, user_id, rating, content)
      values ('place_jodipan', '11111111-1111-1111-1111-111111111111', 4.0, 'Spam review kedua!')$$,
    '23505',
    null,
    'enforces 1 user = 1 review per destination'
);

select throws_ok(
    $$insert into public.review_helpful_votes (review_id, user_id)
      values ('aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa', '11111111-1111-1111-1111-111111111111')$$,
    '42501',
    null,
    'user cannot mark own review as helpful'
);

select throws_ok(
    $$insert into public.review_reports (review_id, reporter_id, reason)
      values ('aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa', '11111111-1111-1111-1111-111111111111', 'spam')$$,
    '42501',
    null,
    'user cannot report own review'
);

select is((select count(*)::int from public.favorites), 1, 'User A sees own favorite');
select is(
    (select review_count from public.places where id = 'place_jodipan'),
    1,
    'review insert trigger updates places.review_count live'
);
select is(
    (select rating from public.places where id = 'place_jodipan'),
    5.00::numeric(3, 2),
    'review insert trigger updates places.rating live'
);

-- 7. User B isolation, helpful vote trigger, and report privacy
select set_config('request.jwt.claim.sub', '22222222-2222-2222-2222-222222222222', true);

select is((select count(*)::int from public.favorites), 0, 'User B cannot read User A favorites');
select is((select count(*)::int from public.visit_plans), 0, 'User B cannot read User A visit plans');

insert into public.review_helpful_votes (review_id, user_id)
values ('aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa', '22222222-2222-2222-2222-222222222222');

select is(
    (select helpful_count from public.reviews where id = 'aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa'),
    1,
    'helpful vote trigger increments reviews.helpful_count live'
);

insert into public.review_reports (review_id, reporter_id, reason, details)
values ('aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa', '22222222-2222-2222-2222-222222222222', 'spam', 'Contoh laporan');

update public.reviews set content = 'Hijacked review!' where id = 'aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa';
select is(
    (select content from public.reviews where id = 'aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa'),
    'Sangat keren sekali!',
    'User B cannot update User A review'
);

-- User A cannot peek at User B moderation report
select set_config('request.jwt.claim.sub', '11111111-1111-1111-1111-111111111111', true);
select is(
    (select count(*)::int from public.review_reports),
    0,
    'User A cannot read User B moderation reports'
);

-- 8. Server-side review summary RPC returns accurate totals and star breakdown
select is(
    (select total_count from public.get_place_review_summary('place_jodipan')),
    1,
    'get_place_review_summary returns exact total_count'
);
select is(
    (select star_5 from public.get_place_review_summary('place_jodipan')),
    1,
    'get_place_review_summary returns exact star_5 count'
);

-- 9. Proposal V2: visit_plans.status explicit lifecycle & admin RBAC + ON DELETE RESTRICT
update public.visit_plans set status = 'visited' where user_id = '11111111-1111-1111-1111-111111111111';
select is(
    (select status from public.visit_plans where user_id = '11111111-1111-1111-1111-111111111111' limit 1),
    'visited',
    'owner can update visit_plans.status to visited'
);
select throws_ok(
    $$update public.visit_plans set status = 'bogus' where user_id = '11111111-1111-1111-1111-111111111111'$$,
    '23514',
    null,
    'visit_plans rejects invalid status value'
);

select throws_ok(
    $$insert into public.user_roles (user_id, role) values ('11111111-1111-1111-1111-111111111111', 'admin')$$,
    '42501',
    null,
    'authenticated user cannot self-promote to admin in user_roles'
);
select throws_ok(
    $$insert into public.places (id, city_id, category_id, name, location) values ('unauth_place', 'malang', 'cat_city', 'Hack Place', 'Malang')$$,
    '42501',
    null,
    'non-admin authenticated user cannot insert into places'
);
select is(
    (select count(*)::int from public.places where id = 'place_hidden'),
    0,
    'non-admin authenticated user cannot see unpublished draft places'
);

reset role;
insert into public.user_roles (user_id, role)
values ('22222222-2222-2222-2222-222222222222', 'admin')
on conflict (user_id) do nothing;

set local role authenticated;
select set_config('request.jwt.claim.sub', '22222222-2222-2222-2222-222222222222', true);

select is(
    (select count(*)::int from public.places where id = 'place_hidden'),
    1,
    'admin can inspect unpublished draft places'
);
insert into public.places (id, city_id, category_id, name, location, district, facilities, created_by, is_published)
values ('place_admin_tmp', 'malang', 'cat_public_space', 'Taman Uji Admin', 'Jl. Uji No. 1, Malang', 'Klojen', array['Area Parkir', 'Toilet Umum'], '22222222-2222-2222-2222-222222222222', false);

select throws_ok(
    $$delete from public.places where id = 'place_jodipan'$$,
    '23503',
    null,
    'ON DELETE RESTRICT blocks deleting a place that has user reviews/plans'
);

delete from public.places where id = 'place_admin_tmp';
select is(
    (select count(*)::int from public.places where id = 'place_admin_tmp'),
    0,
    'admin can delete an unreferenced place'
);

select * from finish();
rollback;
