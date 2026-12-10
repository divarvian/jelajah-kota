-- =============================================================================
-- pgTAP Tests: Storage Buckets & Visitor Photo Constraints (3NF + Caption Edit)
-- Run locally with: supabase test db
-- =============================================================================
begin;
select plan(7);

select ok(
    exists(select 1 from storage.buckets where id = 'catalog-media' and file_size_limit = 5242880),
    'catalog-media storage bucket configured with 5MB limit'
);

select ok(
    exists(select 1 from storage.buckets where id = 'avatars' and file_size_limit = 2097152),
    'avatars storage bucket configured with 2MB limit'
);

select ok(
    exists(select 1 from storage.buckets where id = 'visitor-photos' and file_size_limit = 5242880),
    'visitor-photos storage bucket configured with 5MB limit'
);

insert into auth.users (id, email, aud, role)
values ('33333333-3333-3333-3333-333333333333', 'photo_user@jelajahkota.id', 'authenticated', 'authenticated')
on conflict (id) do nothing;

set local role authenticated;
select set_config('request.jwt.claim.sub', '33333333-3333-3333-3333-333333333333', true);

select throws_ok(
    $$insert into public.visitor_photos (place_id, user_id, storage_path, image_url, mime_type, file_size_bytes)
      values ('place_jodipan', '33333333-3333-3333-3333-333333333333', 'wrong-folder/pic.jpg', 'https://example.com/pic.jpg', 'image/jpeg', 1024)$$,
    '42501',
    null,
    'RLS rejects visitor_photos insert when storage_path does not start with user_id/'
);

select throws_ok(
    $$insert into public.visitor_photos (place_id, user_id, storage_path, image_url, mime_type, file_size_bytes)
      values ('place_jodipan', '33333333-3333-3333-3333-333333333333', '33333333-3333-3333-3333-333333333333/pic.svg', 'https://example.com/pic.svg', 'image/svg+xml', 1024)$$,
    '23514',
    null,
    'CHECK constraint rejects disallowed MIME type image/svg+xml'
);

insert into public.visitor_photos (id, place_id, user_id, storage_path, image_url, caption, mime_type, file_size_bytes)
values (
    'bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb',
    'place_jodipan',
    '33333333-3333-3333-3333-333333333333',
    '33333333-3333-3333-3333-333333333333/place_jodipan/pic.jpg',
    'https://example.com/pic.jpg',
    'Awal',
    'image/jpeg',
    2048
);

update public.visitor_photos
set caption = 'Caption baru'
where id = 'bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb';

select is(
    (select caption from public.visitor_photos where id = 'bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb'),
    'Caption baru',
    'owner can update own visitor photo caption'
);

select throws_ok(
    $$update public.visitor_photos set storage_path = '33333333-3333-3333-3333-333333333333/hack.jpg'
      where id = 'bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb'$$,
    '42501',
    null,
    'authenticated user cannot update immutable storage_path column'
);

select * from finish();
rollback;
