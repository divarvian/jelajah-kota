# JelajahKota

[![Android CI](https://github.com/divarvian/jelajah-kota/actions/workflows/android-ci.yml/badge.svg)](https://github.com/divarvian/jelajah-kota/actions/workflows/android-ci.yml)
[![Latest Release](https://img.shields.io/github/v/release/divarvian/jelajah-kota?label=Release%20APK)](https://github.com/divarvian/jelajah-kota/releases/latest)
[![Platform](https://img.shields.io/badge/Android-API%2026%2B-3DDC84?logo=android&logoColor=white)](https://developer.android.com/)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.2.10-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org/)

**JelajahKota** adalah aplikasi Android panduan eksplorasi tempat (*travel & local discovery*) untuk mencari destinasi wisata, ruang publik, kuliner, kafe, bangunan bersejarah, hingga tempat belajar. Data awal berfokus di **Kota Malang, Jawa Timur**, disertai beberapa destinasi tambahan di Malang Raya, Yogyakarta, dan Semarang.

Aplikasi ini ditulis dengan Kotlin, Jetpack Compose, Material 3 (tema terang dan gelap), arsitektur **MVVM + Unidirectional Data Flow (UDF)** dalam single module `:app` (package-by-feature), Type-Safe Navigation Compose, Coil 3, OpenStreetMap (`osmdroid`), WorkManager, serta backend **Supabase** (Auth, PostgreSQL dengan RLS, Storage, dan Edge Functions).

---

## Unduh APK

APK siap pasang tersedia di halaman **GitHub Releases**:

- **Rilis terbaru:** [github.com/divarvian/jelajah-kota/releases/latest](https://github.com/divarvian/jelajah-kota/releases/latest)
- **Minimal Android:** Android 8.0 Oreo (`minSdk 26`).
- **Verifikasi berkas:** Setiap rilis melampirkan `JelajahKota-<tag>.apk` beserta file checksum `SHA-256`.

---

## Tim & Pembagian Fitur

| No | NIM | Anggota | Fitur Utama | Paket |
| :-: | --- | --- | --- | --- |
| 1 | `245150600111038` | Muhammad Ahmad Rofi'us Su'ud | Direktori Tempat, Detail & Kelola Katalog Admin | `feature/places` |
| 2 | `245150600111028` | Diva Arviansyah | Ulasan & Rating | `feature/reviews` |
| 3 | `245150601111011` | Mohammad Yan Hasby | Tempat Favorit | `feature/favorites` |
| 4 | `245150600111031` | Rafi Zhevirgi Alwafa | Rencana Kunjungan | `feature/plans` |
| 5 | `245150600111028` | Diva Arviansyah | Galeri Foto Pengunjung | `feature/gallery` |

Fondasi bersama (Splash, Onboarding, Autentikasi, Profil, Pengaturan, Navigasi, dan skema database) dikerjakan bersama sebagai dasar seluruh fitur.

---

## Fitur Aplikasi

### Fondasi Bersama (`feature/onboarding`, `feature/auth`, `feature/profile`)
- **Splash & Onboarding:** Layar splash tampil setiap kali aplikasi dibuka sambil menyinkronkan preferensi DataStore dan sesi Supabase. Onboarding terdiri dari 3 slide (`HorizontalPager`) dengan tombol **Berikutnya**, pilihan **Masuk / Daftar** di slide terakhir, dan tombol **Lewati** langsung ke halaman Masuk.
- **Autentikasi:** Masuk, Daftar Akun (termasuk kirim ulang email verifikasi dengan batas tunggu), Lupa Kata Sandi, verifikasi OTP 6 digit, reset kata sandi, ubah kata sandi, simpan email lewat DataStore, keluar, dan hapus akun permanen melalui Edge Function `delete-account`.
- **Mode Tamu:** Pengguna tanpa login tetap dapat membuka Beranda, Eksplorasi, Detail Tempat, Ulasan, dan Galeri. Jika menekan aksi yang memerlukan akun, aplikasi menampilkan dialog login lalu melanjutkan aksi tersebut setelah berhasil masuk lewat `PendingPostAuthAction`.
- **Profil & Pengaturan:** Avatar (`JelajahKotaUserAvatar`) menampilkan foto profil, inisial monogram, atau ikon tamu. Pengguna bisa mengunggah atau menghapus foto profil di bucket `avatars` (maks. 2 MB), mengubah data profil yang divalidasi per kolom (`ProfileValidator`), mengaktifkan deteksi kota berbasis izin lokasi (`ACCESS_COARSE_LOCATION`), serta berganti tema terang dan gelap.

### 1. Direktori Tempat, Detail & Kelola Katalog (`feature/places`)
- **Beranda (`HomeScreen`):** Pencarian cepat, filter kategori, destinasi populer, pemilih wilayah, rekomendasi, dan cuplikan **Momen Pengunjung**.
- **Eksplorasi (`ExploreScreen`):** Daftar destinasi dalam mode Grid 2 kolom atau List 1 kolom (`LazyVerticalGrid`), chip filter kategori dan kota (`LazyRow`), sortir (*Populer*, *Terdekat*, *Rating Tertinggi*, *Harga Termurah*, *Nama A-Z*), serta perkiraan jarak `km` bila izin lokasi aktif.
- **Detail Destinasi (`PlaceDetailScreen`):** Foto sampul dan strip galeri resmi, jam buka, harga tiket, estimasi durasi, fasilitas, tombol buka di aplikasi peta, tombol bagikan, serta pintasan ke Ulasan, Favorit, Rencana Kunjungan, dan Galeri Pengunjung.
- **Kelola Katalog Admin (`ManagePlacesScreen`, `PlaceFormScreen`, `PlaceMapPickerDialog`):** Khusus akun dengan peran `admin` pada tabel `public.user_roles`. Mendukung tambah, ubah, publikasi/arsip, dan hapus destinasi dengan:
  - Unggah hingga 8 foto resmi ke bucket `catalog-media` (maks. 5 MB per foto).
  - Pemilih titik lokasi berbasis peta OpenStreetMap (`osmdroid`) lengkap dengan pencarian alamat dan *reverse geocoding* Nominatim.
  - Pengaturan hari dan jam operasional terstruktur memakai Material 3 `TimePicker` (`PlaceScheduleFormatter`).
  - Proteksi relasi (`ON DELETE RESTRICT`): destinasi yang sudah memiliki ulasan, rencana, atau foto pengunjung akan ditawarkan opsi **Nonaktifkan Publikasi** (`is_published = false`).

### 2. Ulasan & Rating (`feature/reviews`)
- **Daftar Ulasan (`ReviewsScreen`):** Daftar berpaginasi (`LazyColumn`), ringkasan rata-rata dan distribusi bintang 1 sampai 5 dari RPC `get_place_review_summary`, filter rating, pilihan urutan, tombol **Membantu**, serta pelaporan ulasan.
- **Aturan Kepemilikan:** Satu pengguna hanya dapat menulis satu ulasan per destinasi (`UNIQUE(place_id, user_id)`). Ulasan sendiri tampil di urutan teratas dan dapat diubah atau dihapus, baik dari halaman destinasi maupun halaman **Ulasan Saya (`MyReviewsScreen`)**. Nama dan avatar penulis dibaca dari `public.public_profiles` agar ikut terbarui saat profil diganti.

### 3. Tempat Favorit (`feature/favorites`)
- Menampilkan tempat tersimpan dalam grid 2 kolom (`LazyVerticalGrid`) lengkap dengan pencarian lokal. Tabel `favorites` hanya menyimpan relasi `(user_id, place_id)` tanpa menyalin data tempat, sehingga info destinasi selalu mengikuti tabel `places`. Perubahan status favorit memakai *optimistic update* dan menyediakan tombol **Urungkan** saat item dihapus.

### 4. Rencana Kunjungan (`feature/plans`)
- **Daftar & Detail (`PlansListScreen`, `VisitPlanDetailScreen`):** Daftar rencana (`LazyColumn`) dengan filter status **Direncanakan**, **Dikunjungi**, dan **Dibatalkan**, ubah status cepat, dialog edit, hapus dengan konfirmasi, serta tombol FAB untuk membuat jadwal baru.
- **Penjadwalan & Pengingat (`DatePickerScreen`, `PlanConfirmationScreen`):** Pilihan rentang tanggal tanpa tanggal lampau, jumlah pengunjung, catatan kunjungan, serta pengingat notifikasi lokal H-1 dan Hari-H lewat **WorkManager** khusus jadwal berstatus `PLANNED`.

### 5. Galeri Foto Pengunjung (`feature/gallery`)
- **Per Destinasi & Komunitas Global (`PlaceGalleryScreen`):** Bisa dibuka dari halaman detail destinasi maupun mode galeri global (`Semua Foto`, `Foto Saya`, dan filter destinasi).
- **Unggah, Edit & Hapus:** Grid 2 kolom (`LazyVerticalGrid`), penampil foto layar penuh (`PhotoLightboxDialog`) dengan tautan ke destinasi terkait, validasi ukuran dan *magic bytes* (JPEG, PNG, WebP maks. 5 MB) sebelum masuk ke bucket `visitor-photos`, ubah keterangan foto, *rollback* file Storage bila simpan database gagal, serta notifikasi jika pembersihan berkas lama gagal sebagian.

---

## Struktur Proyek

```text
.github/workflows/
├── android-ci.yml                              # CI: unit test, lint, debug & release build
└── release.yml                                 # Build APK R8 & GitHub Release saat push tag v*
.env.example                                    # Contoh variabel lingkungan Supabase
supabase/
├── config.toml                                 # Konfigurasi Supabase CLI lokal
├── functions/delete-account/index.ts           # Edge Function hapus akun pengguna
├── migrations/                                 # 7 migrasi SQL (13 tabel, 1 RPC, 6 trigger, RLS & Storage)
├── seed.sql                                    # 5 wilayah, 9 kategori, 26 destinasi (10 Kota Malang), 69 foto
├── seed_media/catalog-media/                   # Foto WebP katalog kota & destinasi + SOURCES.md
└── tests/                                      # Uji pgTAP (01_schema_and_rls.sql, 02_storage_policies.sql)
app/src/
├── debug/res/xml/network_security_config.xml   # Izin HTTP lokal 10.0.2.2/localhost khusus debug
├── test/java/com/arvian/jelajahkota/           # 27 berkas unit test (JUnit 4 & Coroutines Test)
└── main/
    ├── assets/OFL.txt                          # Lisensi SIL OFL untuk Josefin Sans & Lato
    ├── keepRules/rules.keep                    # Aturan R8 (Serialization, Navigation, Supabase, Ktor, Coil, osmdroid)
    └── java/com/arvian/jelajahkota/
        ├── di/AppContainer.kt                  # Container DI manual (Supabase / fallback lokal)
        ├── navigation/                         # 22 rute @Serializable, MainShell & 7 NavGraph
        ├── core/
        │   ├── common/                         # date, dispatcher, location, media, notification, result
        │   ├── designsystem/                   # Tema terang/gelap & komponen UI bersama
        │   ├── domain/                         # Model, interface repository & validator
        │   └── data/                           # Implementasi Supabase, Nominatim, DataStore & demo lokal
        └── feature/
            ├── onboarding/                     # Splash & Onboarding
            ├── auth/                           # SignIn, SignUp, Forgot, OTP, Reset
            ├── places/                         # Home, Explore, PlaceDetail, ManagePlaces, PlaceForm, MapPicker
            ├── reviews/                        # ReviewsScreen & MyReviewsScreen
            ├── favorites/                      # FavoritesScreen
            ├── plans/                          # PlansList, VisitPlanDetail, DatePicker, PlanConfirmation
            ├── gallery/                        # PlaceGalleryScreen
            └── profile/                        # Profile, EditProfile, AvatarUpload, Settings
```

---

## Tech Stack

| Bagian | Library & Versi |
| --- | --- |
| **Toolchain** | Kotlin `2.2.10`, Gradle `9.6.0`, AGP `9.4.1`, JDK `25` (target Java 11), `minSdk 26`, `compileSdk/targetSdk 37` |
| **UI & Navigasi** | Jetpack Compose BOM `2026.02.01`, Material 3, Activity Compose `1.13.0`, Core SplashScreen `1.2.0`, Navigation Compose `2.10.2` |
| **State & Lokal** | Lifecycle `2.11.0`, Coroutines `1.10.1`, Kotlinx Serialization `1.8.0`, DataStore Preferences `1.1.3`, WorkManager `2.11.2` |
| **Backend** | Supabase Kotlin SDK BOM `3.1.1` (`postgrest-kt`, `auth-kt`, `storage-kt`, `functions-kt`), Ktor Client Android `3.1.1` |
| **Media & Peta** | Coil 3 `3.1.0` (`coil-compose`, `coil-network-ktor3`), `osmdroid-android` `6.1.20`, OpenStreetMap Nominatim |
| **Testing** | JUnit `4.13.2`, Coroutines Test `1.10.1`, Compose UI Test, pgTAP |

---

## Setup Supabase (`.env`)

1. Salin `.env.example` menjadi `.env` di root proyek (berkas `.env` tidak di-track Git):
   ```bash
   cp .env.example .env
   ```
   ```env
   SUPABASE_URL=https://your-project-ref.supabase.co
   SUPABASE_PUBLISHABLE_KEY=sb_publishable_replace_me
   ```
   Gunakan hanya `SUPABASE_URL` dan **publishable key**. Jangan masukkan `service_role` atau *secret key* ke `.env` maupun kode Android. Urutan pembacaan di `app/build.gradle.kts` adalah `.env`, lalu `local.properties`, lalu variabel lingkungan sistem.

2. Jika `.env` belum diisi, aplikasi otomatis berjalan memakai data demo lokal.

3. Untuk menyiapkan proyek Supabase baru lewat Supabase CLI:
   ```bash
   # Cek lokal (perlu Docker atau Podman)
   supabase start
   supabase db reset
   supabase test db

   # Terapkan migrasi, aset gambar katalog, dan seed ke proyek remote
   supabase link --project-ref <project-ref>
   supabase db push --remote
   supabase storage cp -r supabase/seed_media/catalog-media/cities ss:///catalog-media --experimental
   supabase storage cp -r supabase/seed_media/catalog-media/places ss:///catalog-media --experimental
   supabase db query --remote --file supabase/seed.sql
   ```

4. Untuk memberi hak **admin katalog** ke akun yang sudah mendaftar, jalankan query berikut di **Supabase Dashboard -> SQL Editor**:
   ```sql
   insert into public.user_roles (user_id, role)
   select id, 'admin'
   from auth.users
   where email = 'admin@contoh.com'
   on conflict (user_id) do nothing;
   ```

---

## Perintah Build, Test & Rilis APK

### Build & Test Lokal

```bash
# Unit test, lint, debug APK, dan kompilasi instrumentation test
./gradlew testDebugUnitTest lintDebug assembleDebug compileDebugAndroidTestKotlin --console=plain

# Install APK R8 ke perangkat fisik yang terhubung
./gradlew installBenchmark

# Build APK R8 siap pasang di app/build/outputs/apk/benchmark/app-benchmark.apk
./gradlew assembleBenchmark
```

### Rilis APK Otomatis via Git Tag

Workflow [`.github/workflows/release.yml`](.github/workflows/release.yml) akan menjalankan unit test, membangun `JelajahKota-<tag>.apk` beserta checksum `SHA-256`, lalu membuat **GitHub Release** setiap kali tag `v*` di-push:

1. Buka **Settings -> Secrets and variables -> Actions** di repositori GitHub, lalu tambahkan:
   - **Wajib** (tab *Secrets* atau *Variables*): `SUPABASE_URL` dan `SUPABASE_PUBLISHABLE_KEY`.
   - **Opsional** (tab *Secrets*, untuk keystore produksi): `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`. Tanpa secret keystore, workflow otomatis memakai build `benchmark` (R8, non-debuggable, langsung bisa dipasang di Android 8.0+).
2. Buat dan push tag versi:
   ```bash
   git tag -a v1.0.0 -m "Release JelajahKota v1.0.0"
   git push origin v1.0.0
   ```
3. Cek progres build di tab **Actions -> Release APK** sampai APK muncul di halaman **Releases**.

---

## Lisensi Tipografi

Aplikasi ini memakai font **Josefin Sans** dan **Lato** berlisensi [SIL Open Font License (OFL)](https://scripts.sil.org/OFL), yang disimpan di [`app/src/main/assets/OFL.txt`](app/src/main/assets/OFL.txt).
