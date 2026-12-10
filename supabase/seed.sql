-- =============================================================================
-- JelajahKota — Deterministic 26-Destination Malang Raya & Nusantara Catalog Seed (DML Only)
-- Kota Malang: 10 verified destinations across wisata kota, budaya, kuliner, kafe, belajar, ruang publik.
-- Bonus cities: Kota Batu (5), Kab. Malang (4), Yogyakarta (4), Semarang (3). Total = 26 places.
-- Schema: Full 3NF (places joins cities & categories by FK; official gallery in place_photos).
-- Coordinates: WGS84 Latitude & Longitude (OSM Nominatim / Wikidata / public geospatial references).
-- Media: Curated authentic WebP photos hosted on Supabase Storage bucket `catalog-media`.
-- Safe to re-run idempotently via ON CONFLICT DO UPDATE.
-- =============================================================================

-- 1. Cities (5 active cities with curated real cover photographs)
insert into public.cities (id, name, image_url, sort_order, is_published)
values
    (
        'malang',
        'Kota Malang',
        'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/cities/malang.webp',
        1, true
    ),
    (
        'batu',
        'Kota Batu',
        'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/cities/batu.webp',
        2, true
    ),
    (
        'kab_malang',
        'Kab. Malang',
        'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/cities/kab_malang.webp',
        3, true
    ),
    (
        'jogja',
        'Yogyakarta',
        'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/cities/jogja.webp',
        4, true
    ),
    (
        'semarang',
        'Semarang',
        'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/cities/semarang.webp',
        5, true
    )
on conflict (id) do update
set
    name = excluded.name,
    image_url = excluded.image_url,
    sort_order = excluded.sort_order,
    is_published = excluded.is_published;

-- Unpublish legacy placeholder cities that currently have zero destinations
update public.cities
set is_published = false
where id in ('jkt', 'solo', 'bdg', 'sby');

-- 2. Categories (9 categories aligned with Proposal V2 + discovery catalogue)
insert into public.categories (id, name, sort_order, is_published)
values
    ('cat_city', 'Wisata Kota', 1, true),
    ('cat_heritage', 'Budaya & Sejarah', 2, true),
    ('cat_culinary', 'Kuliner', 3, true),
    ('cat_cafe', 'Kafe', 4, true),
    ('cat_study', 'Tempat Belajar', 5, true),
    ('cat_public_space', 'Ruang Publik', 6, true),
    ('cat_nature', 'Wisata Alam', 7, true),
    ('cat_mountain', 'Pegunungan', 8, true),
    ('cat_family', 'Rekreasi Keluarga', 9, true)
on conflict (id) do update
set
    name = excluded.name,
    sort_order = excluded.sort_order,
    is_published = excluded.is_published;

-- 3. Places (26 curated destinations across 5 cities with district, facilities, coordinates & real cover photos)
insert into public.places (
    id, city_id, category_id, name, location, district,
    description, facilities, duration, min_duration_minutes, max_duration_minutes,
    ticket_price, ticket_price_amount, opening_hours, operational_days,
    image_url, latitude, longitude, rating, review_count, is_popular, is_published
)
values
    -- ===================== KOTA MALANG (10) =====================
    (
        'place_jodipan', 'malang', 'cat_city',
        'Kampung Warna-Warni Jodipan',
        'Jl. Ir. H. Juanda Gang 1, Jodipan, Kec. Blimbing, Kota Malang',
        'Kec. Blimbing',
        'Permukiman tepi Sungai Brantas yang disulap menjadi kanvas mural raksasa beraneka warna dengan jembatan kaca ikonik, lorong payung, dan ratusan spot foto kreatif karya mahasiswa serta seniman lokal.',
        array['Parkir', 'Toilet', 'Spot Foto', 'Kantin / Kuliner', 'Mushola'],
        '1-2 Jam', 60, 120,
        'Rp 5.000 / orang', 5000,
        '07.00 - 18.00 WIB', 'Setiap Hari (Senin - Minggu)',
        'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_jodipan_1.webp',
        -7.983345, 112.637738,
        0.00, 0, true, true
    ),
    (
        'place_kayutangan', 'malang', 'cat_heritage',
        'Kayutangan Heritage',
        'Jl. Jenderal Basuki Rahmat, Kauman, Kec. Klojen, Kota Malang',
        'Kec. Klojen',
        'Kawasan cagar budaya Kota Malang dengan deretan bangunan kolonial era Hindia Belanda, gang kampung heritage di tepi sungai, kafe vintage estetik, serta jalur pedestrian bergaya klasik yang hidup hingga malam hari.',
        array['Parkir', 'Toilet', 'Spot Foto', 'Kantin / Kuliner', 'Area Duduk', 'Mushola'],
        '2-3 Jam', 120, 180,
        'Gratis (Kampung Rp 5.000)', 0,
        '24 Jam (Kampung: 07.00 - 20.00 WIB)', 'Setiap Hari (Senin - Minggu)',
        'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_kayutangan_1.webp',
        -7.977810, 112.630510,
        0.00, 0, true, true
    ),
    (
        'place_alun_tugu', 'malang', 'cat_public_space',
        'Alun-Alun Tugu Malang',
        'Jl. Tugu, Kiduldalem, Kec. Klojen, Kota Malang',
        'Kec. Klojen',
        'Taman lingkar terbuka hijau di pusat pemerintahan Kota Malang yang dikelilingi kolam teratai, tugu kemerdekaan bersejarah, serta tata lampu taman klasik yang nyaman untuk bersantai pagi maupun malam hari.',
        array['Parkir', 'Area Duduk', 'Spot Foto', 'Akses Ramah Kursi Roda', 'Ramah Keluarga'],
        '1-2 Jam', 60, 120,
        'Gratis', 0,
        '24 Jam', 'Setiap Hari (Senin - Minggu)',
        'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_alun_tugu_1.webp',
        -7.977140, 112.634010,
        0.00, 0, false, true
    ),
    (
        'place_museum_brawijaya', 'malang', 'cat_heritage',
        'Museum Brawijaya Malang',
        'Jl. Besar Ijen No. 25A, Gading Kasri, Kec. Klojen, Kota Malang',
        'Kec. Klojen',
        'Museum sejarah perjuangan kemerdekaan di koridor teduh Jalan Ijen yang menyimpan koleksi senjata bersejarah, kendaraan perang, memorabilia Panglima Besar Jenderal Sudirman, hingga Gerbong Maut Bondowoso.',
        array['Parkir', 'Toilet', 'Mushola', 'Area Duduk', 'Spot Foto', 'Ramah Keluarga'],
        '1-2 Jam', 60, 120,
        'Rp 10.000 / orang', 10000,
        '08.00 - 15.00 WIB', 'Setiap Hari (Senin - Minggu)',
        'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_museum_brawijaya_1.webp',
        -7.971994, 112.620979,
        0.00, 0, false, true
    ),
    (
        'place_alun_malang', 'malang', 'cat_public_space',
        'Alun-Alun Kota Malang',
        'Jl. Merdeka Selatan, Kiduldalem, Kec. Klojen, Kota Malang',
        'Kec. Klojen',
        'Ruang terbuka hijau legendaris di jantung Kota Malang tepat di depan Masjid Agung Jami dengan area bermain anak, taman teduh, air mancur, serta kawasan santai favorit warga dan kawanan burung merpati.',
        array['Parkir', 'Toilet', 'Area Duduk', 'Ramah Keluarga', 'Akses Ramah Kursi Roda', 'Spot Foto'],
        '1-2 Jam', 60, 120,
        'Gratis', 0,
        '24 Jam', 'Setiap Hari (Senin - Minggu)',
        'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_alun_malang_1.webp',
        -7.982613, 112.630820,
        0.00, 0, true, true
    ),
    (
        'place_kampung_tridi', 'malang', 'cat_city',
        'Kampung Tridi Malang',
        'Jl. Temenggungan Ledok, Kesatrian, Kec. Blimbing, Kota Malang',
        'Kec. Blimbing',
        'Kampung wisata tematik penuh lukisan mural tiga dimensi interaktif di seberang Sungai Brantas yang terhubung langsung dengan Kampung Jodipan melalui Jembatan Kaca Ngalam Indonesia.',
        array['Parkir', 'Toilet', 'Spot Foto', 'Kantin / Kuliner', 'Mushola'],
        '1-2 Jam', 60, 120,
        'Rp 5.000 / orang', 5000,
        '07.00 - 18.00 WIB', 'Setiap Hari (Senin - Minggu)',
        'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_kampung_tridi_1.webp',
        -7.982290, 112.637833,
        0.00, 0, true, true
    ),
    (
        'place_toko_oen', 'malang', 'cat_culinary',
        'Toko Oen Malang',
        'Jl. Jenderal Basuki Rahmat No. 5, Kauman, Kec. Klojen, Kota Malang',
        'Kec. Klojen',
        'Restoran dan kedai es krim bersejarah yang berdiri sejak 1930 di koridor Kayutangan, mempertahankan interior kolonial autentik dengan menu es krim klasik, kue kering jadul, dan hidangan Nusantara-Eropa.',
        array['Parkir', 'Toilet', 'Kantin / Kuliner', 'Area Duduk', 'Ruang Ber-AC', 'Spot Foto'],
        '1-2 Jam', 60, 120,
        'Menu mulai Rp 25.000', 25000,
        '08.00 - 21.30 WIB', 'Setiap Hari (Senin - Minggu)',
        'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_toko_oen_1.webp',
        -7.980703, 112.630220,
        0.00, 0, true, true
    ),
    (
        'place_tuin_cafe', 'malang', 'cat_cafe',
        'Tuin Cafe Malang',
        'Jl. Selorejo No. 32A, Lowokwaru, Kec. Lowokwaru, Kota Malang',
        'Kec. Lowokwaru',
        'Kafe nyaman bernuansa hangat di kawasan Lowokwaru dengan pilihan kopi, minuman segar, dan makanan rumahan modern. Cocok untuk bersantai sore, berdiskusi santai, maupun bekerja dengan laptop.',
        array['Parkir', 'Toilet', 'Wi-Fi', 'Stop Kontak', 'Ruang Ber-AC', 'Area Duduk', 'Kantin / Kuliner'],
        '1-3 Jam', 60, 180,
        'Menu mulai Rp 20.000', 20000,
        '08.00 - 23.00 WIB', 'Setiap Hari (Senin - Minggu)',
        'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_tuin_cafe_1.webp',
        -7.956200, 112.634000,
        0.00, 0, false, true
    ),
    (
        'place_perpus_um', 'malang', 'cat_study',
        'Perpustakaan Universitas Negeri Malang',
        'Jl. Semarang No. 5, Sumbersari, Kec. Klojen, Kota Malang',
        'Kec. Klojen',
        'Perpustakaan pusat modern berlantai empat dengan ruang baca tenang, meja belajar luas, koleksi buku akademik serta literatur umum lengkap, konektivitas Wi-Fi, dan akses nyaman untuk belajar mandiri maupun kelompok.',
        array['Parkir', 'Toilet', 'Wi-Fi', 'Stop Kontak', 'Ruang Ber-AC', 'Area Duduk', 'Mushola'],
        '2-4 Jam', 120, 240,
        'Gratis (Tamu mendaftar di lobi)', 0,
        '08.00 - 16.00 WIB', 'Senin - Jumat (Tutup akhir pekan)',
        'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_perpus_um_1.webp',
        -7.961850, 112.617450,
        0.00, 0, false, true
    ),
    (
        'place_splendid_malang', 'malang', 'cat_public_space',
        'Pasar Bunga Splendid Malang',
        'Jl. Brawijaya, Kauman, Kec. Klojen, Kota Malang',
        'Kec. Klojen',
        'Pasar tanaman hias dan bunga segar ikonik di tepi aliran sungai dekat kawasan Balai Kota Malang. Menawarkan ratusan jenis anggrek, kaktus, tanaman tropis, hingga lorong hijau yang fotogenik di pagi hari.',
        array['Parkir', 'Toilet', 'Spot Foto', 'Kantin / Kuliner', 'Ramah Keluarga'],
        '1-2 Jam', 60, 120,
        'Gratis', 0,
        '07.00 - 17.00 WIB', 'Setiap Hari (Senin - Minggu)',
        'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_splendid_malang_1.webp',
        -7.977799, 112.631228,
        0.00, 0, false, true
    ),

    -- ===================== KOTA BATU (5) =====================
    (
        'place_museum_angkut', 'batu', 'cat_family',
        'Museum Angkut Batu',
        'Jl. Terusan Sultan Agung No. 2, Ngaglik, Kec. Batu, Kota Batu',
        'Kec. Batu',
        'Museum transportasi terbesar di Asia Tenggara yang memamerkan ratusan koleksi kendaraan antik hingga modern lintas zaman dengan zona tematik Eropa, Hollywood, Istana Buckingham, dan Pasar Apung Nusantara.',
        array['Parkir', 'Toilet', 'Mushola', 'Kantin / Kuliner', 'Spot Foto', 'Ramah Keluarga', 'Akses Ramah Kursi Roda'],
        '2-4 Jam', 120, 240,
        'Rp 100.000 / orang', 100000,
        '12.00 - 20.00 WIB', 'Setiap Hari (Senin - Minggu)',
        'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_museum_angkut_1.webp',
        -7.878829, 112.520139,
        0.00, 0, true, true
    ),
    (
        'place_alun_batu', 'batu', 'cat_public_space',
        'Alun-Alun Kota Wisata Batu',
        'Jl. Diponegoro, Sisir, Kec. Batu, Kota Batu',
        'Kec. Batu',
        'Ruang publik ikonik berhawa sejuk di pusat Kota Batu dengan wahana Bianglala raksasa, air mancur apel khas Batu, taman bermain keluarga, serta pusat kuliner malam legendaris seperti Pos Ketan.',
        array['Parkir', 'Toilet', 'Mushola', 'Kantin / Kuliner', 'Area Duduk', 'Ramah Keluarga', 'Spot Foto'],
        '1-2 Jam', 60, 120,
        'Gratis (Bianglala Rp 5.000)', 0,
        '24 Jam', 'Setiap Hari (Senin - Minggu)',
        'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_alun_batu_1.webp',
        -7.871184, 112.526898,
        0.00, 0, false, true
    ),
    (
        'place_jatim_park_1', 'batu', 'cat_family',
        'Jawa Timur Park 1',
        'Jl. Kartika No. 2, Sisir, Kec. Batu, Kota Batu',
        'Kec. Batu',
        'Taman rekreasi dan edukasi legendaris di Kota Batu yang menggabungkan wahana permainan seru, waterboom, Science Center interaktif, Galeri Etnik Nusantara, hingga Museum Tubuh dalam satu kawasan sejuk.',
        array['Parkir', 'Toilet', 'Mushola', 'Kantin / Kuliner', 'Area Duduk', 'Ramah Keluarga', 'Spot Foto'],
        '3-5 Jam', 180, 300,
        'Rp 100.000 / orang', 100000,
        '08.30 - 16.30 WIB', 'Setiap Hari (Senin - Minggu)',
        'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_jatim_park_1_1.webp',
        -7.884246, 112.524699,
        0.00, 0, true, true
    ),
    (
        'place_jatim_park_2', 'batu', 'cat_family',
        'Jawa Timur Park 2 (Batu Secret Zoo)',
        'Jl. Raya Oro-Oro Ombo No. 9, Temas, Kec. Batu, Kota Batu',
        'Kec. Batu',
        'Kawasan konservasi satwa modern berstandar internasional yang memadukan Batu Secret Zoo dengan ratusan spesies eksotis dari berbagai benua serta Museum Satwa megah bergaya arsitektur klasik.',
        array['Parkir', 'Toilet', 'Mushola', 'Kantin / Kuliner', 'Area Duduk', 'Ramah Keluarga', 'Akses Ramah Kursi Roda'],
        '3-5 Jam', 180, 300,
        'Rp 125.000 / orang', 125000,
        '08.30 - 16.30 WIB', 'Setiap Hari (Senin - Minggu)',
        'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_jatim_park_2_1.webp',
        -7.888993, 112.528153,
        0.00, 0, true, true
    ),
    (
        'place_jatim_park_3', 'batu', 'cat_family',
        'Jawa Timur Park 3 (Dino Park)',
        'Jl. Raya Ir. Soekarno No. 144, Beji, Kec. Junrejo, Kota Batu',
        'Kec. Junrejo',
        'Destinasi wisata keluarga bertema prasejarah dan teknologi modern dengan wahana Dino Park interaktif, Museum Musik Dunia, The Legend Stars, Fun Tech Plaza, serta taman cahaya Millennial Glow Garden.',
        array['Parkir', 'Toilet', 'Mushola', 'Kantin / Kuliner', 'Spot Foto', 'Ramah Keluarga', 'Akses Ramah Kursi Roda'],
        '3-5 Jam', 180, 300,
        'Rp 80.000 / zona', 80000,
        '11.00 - 20.00 WIB', 'Setiap Hari (Senin - Minggu)',
        'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_jatim_park_3_1.webp',
        -7.898121, 112.553979,
        0.00, 0, true, true
    ),

    -- ===================== KAB. MALANG (4) =====================
    (
        'place_bromo', 'kab_malang', 'cat_mountain',
        'Gunung Bromo & Lautan Pasir',
        'Taman Nasional Bromo Tengger Semeru, Kab. Malang',
        'Kec. Poncokusumo',
        'Kaldera vulkanik ikonik Jawa Timur dengan panorama matahari terbit dari Bukit Penanjakan, lautan pasir berbisik, Pura Luhur Poten, kawah aktif berlatar Gunung Batok, dan padang savana Bukit Teletubbies.',
        array['Parkir', 'Toilet', 'Kantin / Kuliner', 'Spot Foto', 'Mushola'],
        '4-6 Jam', 240, 360,
        'Rp 29.000 (Domestik) / Rp 320.000 (Mancanegara)', 29000,
        '00.00 - 18.00 WIB (Sunrise Tour)', 'Setiap Hari (Senin - Minggu)',
        'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_bromo_1.webp',
        -7.942069, 112.952977,
        0.00, 0, true, true
    ),
    (
        'place_waterfall', 'kab_malang', 'cat_nature',
        'Coban Rondo & Taman Labirin',
        'Jl. Coban Rondo, Pandesari, Kec. Pujon, Kabupaten Malang',
        'Kec. Pujon',
        'Air terjun alami setinggi 84 meter di lereng Gunung Panderman yang sejuk dan asri, dilengkapi taman labirin tanaman hijau, hutan pinus perkemahan, serta wahana rekreasi alam keluarga.',
        array['Parkir', 'Toilet', 'Mushola', 'Kantin / Kuliner', 'Area Duduk', 'Spot Foto', 'Ramah Keluarga'],
        '2-3 Jam', 120, 180,
        'Rp 35.000 / orang', 35000,
        '08.00 - 17.00 WIB', 'Setiap Hari (Senin - Minggu)',
        'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_waterfall_1.webp',
        -7.884910, 112.477380,
        0.00, 0, true, true
    ),
    (
        'place_balekambang', 'kab_malang', 'cat_nature',
        'Pantai Balekambang',
        'Desa Srigonco, Kec. Bantur, Kabupaten Malang',
        'Kec. Bantur',
        'Pantai pasir putih membentang luas di pesisir selatan Malang dengan ikon jembatan menuju Pulau Ismoyo dan Pura Amerta Jati yang memikat, sering dijuluki Tanah Lot-nya Jawa Timur.',
        array['Parkir', 'Toilet', 'Mushola', 'Kantin / Kuliner', 'Area Duduk', 'Spot Foto'],
        '2-4 Jam', 120, 240,
        'Rp 15.000 / orang', 15000,
        '24 Jam (Loket: 06.00 - 18.00 WIB)', 'Setiap Hari (Senin - Minggu)',
        'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_balekambang_1.webp',
        -8.403315, 112.539768,
        0.00, 0, true, true
    ),
    (
        'place_candi_singosari', 'kab_malang', 'cat_heritage',
        'Candi Singosari',
        'Jl. Kertanegara No. 148, Candirenggo, Kec. Singosari, Kabupaten Malang',
        'Kec. Singosari',
        'Situs candi bercorak Hindu-Buddha peninggalan Kerajaan Singhasari abad ke-13 yang dibangun untuk menghormati Raja Kertanegara, terkenal dengan pahatan kepala Kala detail dan halaman taman hijau yang tenang.',
        array['Parkir', 'Toilet', 'Area Duduk', 'Spot Foto', 'Ramah Keluarga'],
        '1-2 Jam', 60, 120,
        'Gratis', 0,
        '07.00 - 16.00 WIB', 'Setiap Hari (Senin - Minggu)',
        'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_candi_singosari_1.webp',
        -7.887744, 112.663909,
        0.00, 0, false, true
    ),

    -- ===================== YOGYAKARTA (4) =====================
    (
        'place_malioboro', 'jogja', 'cat_city',
        'Malioboro',
        'Jl. Malioboro, Sosromenduran, Gedong Tengen, Kota Yogyakarta',
        'Kemantren Gedong Tengen',
        'Koridor jalan ikonik di jantung Kota Yogyakarta dengan pedestrian rindang, deretan toko batik dan kerajinan lokal, kuliner gudeg dan angkringan malam, serta atraksi seniman jalanan yang hangat.',
        array['Parkir', 'Toilet', 'Area Duduk', 'Kantin / Kuliner', 'Spot Foto', 'Akses Ramah Kursi Roda'],
        '2-3 Jam', 120, 180,
        'Gratis', 0,
        '24 Jam', 'Setiap Hari (Senin - Minggu)',
        'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_malioboro_1.webp',
        -7.793249, 110.365775,
        0.00, 0, true, true
    ),
    (
        'place_taman_sari', 'jogja', 'cat_heritage',
        'Taman Sari Yogyakarta',
        'Kompleks Wisata Taman Sari, Patehan, Kec. Kraton, Kota Yogyakarta',
        'Kemantren Kraton',
        'Kompleks istana air bersejarah peninggalan Keraton Yogyakarta abad ke-18 yang terkenal dengan kolam pemandian Umbul Pasiraman, lorong bawah tanah, serta arsitektur ikonik Masjid Bawah Tanah Sumur Gumuling.',
        array['Parkir', 'Toilet', 'Mushola', 'Spot Foto', 'Kantin / Kuliner'],
        '1-2 Jam', 60, 120,
        'Rp 15.000 / orang', 15000,
        '09.00 - 15.00 WIB', 'Setiap Hari (Senin - Minggu)',
        'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_taman_sari_1.webp',
        -7.810151, 110.358946,
        0.00, 0, true, true
    ),
    (
        'place_ibarbo_park', 'jogja', 'cat_family',
        'Ibarbo Park Yogyakarta',
        'Jl. Magelang KM 14, Jetis, Caturharjo, Kec. Sleman, DI Yogyakarta',
        'Kapanewon Sleman',
        'Destinasi rekreasi keluarga dan pusat oleh-oleh terpadu bertema kota kartun di jalur Jogja-Magelang yang menghadirkan kubah Ibarbo Aviary berisi ratusan spesies burung, mini zoo interaktif, dan wahana Fun Town.',
        array['Parkir', 'Toilet', 'Mushola', 'Kantin / Kuliner', 'Area Duduk', 'Spot Foto', 'Ramah Keluarga'],
        '2-4 Jam', 120, 240,
        'Rp 30.000 / orang', 30000,
        '09.00 - 20.00 WIB', 'Setiap Hari (Senin - Minggu)',
        'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_ibarbo_park_1.webp',
        -7.685141, 110.339586,
        0.00, 0, true, true
    ),
    (
        'place_prambanan', 'jogja', 'cat_heritage',
        'Candi Prambanan',
        'Jl. Raya Solo - Yogyakarta No. 16, Bokoharjo, Prambanan, Sleman',
        'Kapanewon Prambanan',
        'Kompleks candi Hindu terbesar di Indonesia sekaligus Warisan Dunia UNESCO dari abad ke-9 dengan menara utama Candi Siwa setinggi 47 meter, relief epik Ramayana, dan panorama senja yang megah.',
        array['Parkir', 'Toilet', 'Mushola', 'Kantin / Kuliner', 'Area Duduk', 'Spot Foto', 'Ramah Keluarga'],
        '2-4 Jam', 120, 240,
        'Rp 50.000 / orang', 50000,
        '06.30 - 17.30 WIB', 'Setiap Hari (Pelataran utama tutup Senin)',
        'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_prambanan_1.webp',
        -7.752227, 110.491533,
        0.00, 0, true, true
    ),

    -- ===================== SEMARANG (3) =====================
    (
        'place_kota_lama', 'semarang', 'cat_heritage',
        'Kota Lama Semarang',
        'Jl. Letjen Suprapto, Tanjung Mas, Kec. Semarang Utara, Kota Semarang',
        'Kec. Semarang Utara',
        'Kawasan cagar budaya Little Netherland seluas 31 hektare dengan puluhan gedung kolonial terawat, ikon Gereja Blenduk berkubah perunggu, Taman Srigunting, galeri seni, dan kafe bersejarah.',
        array['Parkir', 'Toilet', 'Area Duduk', 'Kantin / Kuliner', 'Spot Foto', 'Akses Ramah Kursi Roda'],
        '2-3 Jam', 120, 180,
        'Gratis', 0,
        '08.00 - 22.00 WIB', 'Setiap Hari (Senin - Minggu)',
        'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_kota_lama_1.webp',
        -6.967230, 110.426898,
        0.00, 0, true, true
    ),
    (
        'place_lawang_sewu', 'semarang', 'cat_heritage',
        'Lawang Sewu',
        'Jl. Pemuda No. 160, Sekayu, Kec. Semarang Tengah, Kota Semarang',
        'Kec. Semarang Tengah',
        'Gedung bersejarah peninggalan Nederlandsch-Indische Spoorweg Maatschappij tahun 1904 yang memukau dengan deretan pintu lengkung simetris, kaca patri artistik, dan museum sejarah perkeretaapian Indonesia.',
        array['Parkir', 'Toilet', 'Mushola', 'Area Duduk', 'Spot Foto', 'Ramah Keluarga'],
        '1-2 Jam', 60, 120,
        'Rp 20.000 / orang', 20000,
        '08.00 - 20.00 WIB', 'Setiap Hari (Senin - Minggu)',
        'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_lawang_sewu_1.webp',
        -6.983979, 110.410791,
        0.00, 0, true, true
    ),
    (
        'place_sam_poo_kong', 'semarang', 'cat_heritage',
        'Klenteng Sam Poo Kong',
        'Jl. Simongan No. 129, Bongsari, Kec. Semarang Barat, Kota Semarang',
        'Kec. Semarang Barat',
        'Kompleks klenteng bersejarah bernuansa arsitektur Tionghoa dan Jawa peninggalan persinggahan Laksamana Cheng Ho di Semarang, dihiasi atap pagoda merah megah, relief batu, dan halaman luas yang fotogenik.',
        array['Parkir', 'Toilet', 'Kantin / Kuliner', 'Area Duduk', 'Spot Foto', 'Ramah Keluarga'],
        '1-2 Jam', 60, 120,
        'Rp 20.000 / orang', 20000,
        '08.00 - 20.00 WIB', 'Setiap Hari (Senin - Minggu)',
        'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_sam_poo_kong_1.webp',
        -6.995872, 110.398384,
        0.00, 0, true, true
    )
on conflict (id) do update
set
    city_id = excluded.city_id,
    category_id = excluded.category_id,
    name = excluded.name,
    location = excluded.location,
    district = excluded.district,
    description = excluded.description,
    facilities = excluded.facilities,
    duration = excluded.duration,
    min_duration_minutes = excluded.min_duration_minutes,
    max_duration_minutes = excluded.max_duration_minutes,
    ticket_price = excluded.ticket_price,
    ticket_price_amount = excluded.ticket_price_amount,
    opening_hours = excluded.opening_hours,
    operational_days = excluded.operational_days,
    image_url = excluded.image_url,
    latitude = excluded.latitude,
    longitude = excluded.longitude,
    is_popular = excluded.is_popular,
    is_published = excluded.is_published;

-- 4. Official Place Gallery Photos (Idempotent refresh per seeded destination — 69 WebP items)
delete from public.place_photos
where place_id in (
    'place_jodipan', 'place_kayutangan', 'place_alun_tugu', 'place_museum_brawijaya',
    'place_alun_malang', 'place_kampung_tridi', 'place_toko_oen', 'place_tuin_cafe',
    'place_perpus_um', 'place_splendid_malang',
    'place_museum_angkut', 'place_alun_batu', 'place_jatim_park_1', 'place_jatim_park_2', 'place_jatim_park_3',
    'place_bromo', 'place_waterfall', 'place_balekambang', 'place_candi_singosari',
    'place_malioboro', 'place_taman_sari', 'place_ibarbo_park', 'place_prambanan',
    'place_kota_lama', 'place_lawang_sewu', 'place_sam_poo_kong'
);

insert into public.place_photos (place_id, image_url, sort_order)
values
    -- Kota Malang (22 photos across 10 destinations)
    ('place_jodipan', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_jodipan_1.webp', 0),
    ('place_jodipan', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_jodipan_2.webp', 1),
    ('place_jodipan', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_jodipan_3.webp', 2),

    ('place_kayutangan', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_kayutangan_1.webp', 0),
    ('place_kayutangan', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_kayutangan_2.webp', 1),

    ('place_alun_tugu', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_alun_tugu_1.webp', 0),
    ('place_alun_tugu', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_alun_tugu_2.webp', 1),
    ('place_alun_tugu', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_alun_tugu_3.webp', 2),

    ('place_museum_brawijaya', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_museum_brawijaya_1.webp', 0),
    ('place_museum_brawijaya', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_museum_brawijaya_2.webp', 1),
    ('place_museum_brawijaya', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_museum_brawijaya_3.webp', 2),

    ('place_alun_malang', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_alun_malang_1.webp', 0),
    ('place_alun_malang', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_alun_malang_2.webp', 1),

    ('place_kampung_tridi', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_kampung_tridi_1.webp', 0),
    ('place_kampung_tridi', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_kampung_tridi_2.webp', 1),
    ('place_kampung_tridi', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_kampung_tridi_3.webp', 2),

    ('place_toko_oen', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_toko_oen_1.webp', 0),

    ('place_tuin_cafe', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_tuin_cafe_1.webp', 0),

    ('place_perpus_um', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_perpus_um_1.webp', 0),
    ('place_perpus_um', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_perpus_um_2.webp', 1),

    ('place_splendid_malang', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_splendid_malang_1.webp', 0),
    ('place_splendid_malang', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_splendid_malang_2.webp', 1),

    -- Kota Batu
    ('place_museum_angkut', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_museum_angkut_1.webp', 0),
    ('place_museum_angkut', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_museum_angkut_2.webp', 1),
    ('place_museum_angkut', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_museum_angkut_3.webp', 2),

    ('place_alun_batu', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_alun_batu_1.webp', 0),
    ('place_alun_batu', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_alun_batu_2.webp', 1),
    ('place_alun_batu', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_alun_batu_3.webp', 2),

    ('place_jatim_park_1', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_jatim_park_1_1.webp', 0),
    ('place_jatim_park_1', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_jatim_park_1_2.webp', 1),
    ('place_jatim_park_1', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_jatim_park_1_3.webp', 2),

    ('place_jatim_park_2', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_jatim_park_2_1.webp', 0),
    ('place_jatim_park_2', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_jatim_park_2_2.webp', 1),
    ('place_jatim_park_2', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_jatim_park_2_3.webp', 2),

    ('place_jatim_park_3', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_jatim_park_3_1.webp', 0),
    ('place_jatim_park_3', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_jatim_park_3_2.webp', 1),
    ('place_jatim_park_3', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_jatim_park_3_3.webp', 2),

    -- Kab. Malang
    ('place_bromo', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_bromo_1.webp', 0),
    ('place_bromo', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_bromo_2.webp', 1),
    ('place_bromo', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_bromo_3.webp', 2),

    ('place_waterfall', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_waterfall_1.webp', 0),
    ('place_waterfall', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_waterfall_2.webp', 1),
    ('place_waterfall', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_waterfall_3.webp', 2),

    ('place_balekambang', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_balekambang_1.webp', 0),
    ('place_balekambang', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_balekambang_2.webp', 1),
    ('place_balekambang', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_balekambang_3.webp', 2),

    ('place_candi_singosari', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_candi_singosari_1.webp', 0),
    ('place_candi_singosari', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_candi_singosari_2.webp', 1),
    ('place_candi_singosari', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_candi_singosari_3.webp', 2),

    -- Yogyakarta
    ('place_malioboro', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_malioboro_1.webp', 0),
    ('place_malioboro', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_malioboro_2.webp', 1),
    ('place_malioboro', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_malioboro_3.webp', 2),

    ('place_taman_sari', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_taman_sari_1.webp', 0),
    ('place_taman_sari', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_taman_sari_2.webp', 1),
    ('place_taman_sari', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_taman_sari_3.webp', 2),

    ('place_ibarbo_park', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_ibarbo_park_1.webp', 0),
    ('place_ibarbo_park', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_ibarbo_park_2.webp', 1),

    ('place_prambanan', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_prambanan_1.webp', 0),
    ('place_prambanan', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_prambanan_2.webp', 1),
    ('place_prambanan', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_prambanan_3.webp', 2),

    -- Semarang
    ('place_kota_lama', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_kota_lama_1.webp', 0),
    ('place_kota_lama', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_kota_lama_2.webp', 1),
    ('place_kota_lama', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_kota_lama_3.webp', 2),

    ('place_lawang_sewu', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_lawang_sewu_1.webp', 0),
    ('place_lawang_sewu', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_lawang_sewu_2.webp', 1),
    ('place_lawang_sewu', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_lawang_sewu_3.webp', 2),

    ('place_sam_poo_kong', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_sam_poo_kong_1.webp', 0),
    ('place_sam_poo_kong', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_sam_poo_kong_2.webp', 1),
    ('place_sam_poo_kong', 'https://vixnpuvzdfneoeniyosl.supabase.co/storage/v1/object/public/catalog-media/places/place_sam_poo_kong_3.webp', 2);

-- 5. Re-sync place ratings/review counts from actual reviews so zero fake counts remain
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
