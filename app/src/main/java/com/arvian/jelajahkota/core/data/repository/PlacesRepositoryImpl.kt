package com.arvian.jelajahkota.core.data.repository

import com.arvian.jelajahkota.R
import com.arvian.jelajahkota.core.domain.model.CategoryItem
import com.arvian.jelajahkota.core.domain.model.CityDestination
import com.arvian.jelajahkota.core.domain.model.MAX_OFFICIAL_PLACE_PHOTOS
import com.arvian.jelajahkota.core.domain.model.Place
import com.arvian.jelajahkota.core.domain.model.PlacePhotoSubmission
import com.arvian.jelajahkota.core.domain.model.PlaceUpsertInput
import com.arvian.jelajahkota.core.domain.repository.PlacesRepository
import com.arvian.jelajahkota.core.domain.validation.PlaceValidator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.util.UUID

class PlacesRepositoryImpl : PlacesRepository {

    private val cities = listOf(
        CityDestination(id = "malang", name = "Kota Malang", imageResId = R.drawable.img_destination_kayutangan),
        CityDestination(id = "batu", name = "Kota Batu", imageResId = R.drawable.img_destination_night_view),
        CityDestination(id = "kab_malang", name = "Kab. Malang", imageResId = R.drawable.img_destination_bromo),
        CityDestination(id = "jogja", name = "Yogyakarta", imageResId = R.drawable.img_city_yogyakarta),
        CityDestination(id = "semarang", name = "Semarang", imageResId = R.drawable.img_place_kota_lama)
    )

    private val categories = listOf(
        CategoryItem(id = "cat_city", name = "Wisata Kota", iconResId = R.drawable.img_category_beach),
        CategoryItem(id = "cat_heritage", name = "Budaya & Sejarah", iconResId = R.drawable.img_destination_kayutangan),
        CategoryItem(id = "cat_culinary", name = "Kuliner", iconResId = R.drawable.img_destination_culinary),
        CategoryItem(id = "cat_cafe", name = "Kafe", iconResId = R.drawable.img_destination_cafe),
        CategoryItem(id = "cat_study", name = "Tempat Belajar", iconResId = R.drawable.img_destination_kayutangan),
        CategoryItem(id = "cat_public_space", name = "Ruang Publik", iconResId = R.drawable.img_destination_alun_tugu),
        CategoryItem(id = "cat_nature", name = "Wisata Alam", iconResId = R.drawable.img_destination_waterfall),
        CategoryItem(id = "cat_mountain", name = "Pegunungan", iconResId = R.drawable.img_category_mountain),
        CategoryItem(id = "cat_family", name = "Rekreasi Keluarga", iconResId = R.drawable.img_destination_photo)
    )

    private val allPlaces = MutableStateFlow(
        listOf(
            // Kota Malang (10)
            Place(
                id = "place_jodipan",
                name = "Kampung Warna-Warni Jodipan",
                location = "Jl. Ir. H. Juanda Gang 1, Jodipan, Kec. Blimbing, Kota Malang",
                district = "Kec. Blimbing",
                city = "Kota Malang",
                rating = 4.8,
                reviewCount = 2,
                imageResId = R.drawable.img_destination_jodipan,
                galleryImageResIds = listOf(
                    R.drawable.img_destination_jodipan,
                    R.drawable.img_destination_photo,
                    R.drawable.img_destination_cafe
                ),
                description = "Permukiman tepi Sungai Brantas yang disulap menjadi kanvas mural raksasa beraneka warna dengan jembatan kaca ikonik, lorong payung, dan ratusan spot foto kreatif karya mahasiswa serta seniman lokal.",
                facilities = listOf("Parkir", "Toilet", "Spot Foto", "Kantin / Kuliner", "Mushola"),
                duration = "1-2 Jam",
                minDurationMinutes = 60,
                maxDurationMinutes = 120,
                ticketPrice = "Rp 5.000 / orang",
                ticketPriceAmount = 5_000,
                openingHours = "07.00 - 18.00 WIB",
                operationalDays = "Setiap Hari (Senin - Minggu)",
                latitude = -7.983345,
                longitude = 112.637738,
                isPopular = true,
                category = "Wisata Kota",
                cityId = "malang",
                categoryId = "cat_city"
            ),
            Place(
                id = "place_kayutangan",
                name = "Kayutangan Heritage",
                location = "Jl. Jenderal Basuki Rahmat, Kauman, Kec. Klojen, Kota Malang",
                district = "Kec. Klojen",
                city = "Kota Malang",
                rating = 4.8,
                reviewCount = 1,
                imageResId = R.drawable.img_destination_kayutangan,
                galleryImageResIds = listOf(
                    R.drawable.img_destination_kayutangan,
                    R.drawable.img_destination_cafe,
                    R.drawable.img_destination_night_view
                ),
                description = "Kawasan cagar budaya Kota Malang dengan deretan bangunan kolonial era Hindia Belanda, gang kampung heritage di tepi sungai, kafe vintage estetik, serta jalur pedestrian bergaya klasik yang hidup hingga malam hari.",
                facilities = listOf("Parkir", "Toilet", "Spot Foto", "Kantin / Kuliner", "Area Duduk", "Mushola"),
                duration = "2-3 Jam",
                minDurationMinutes = 120,
                maxDurationMinutes = 180,
                ticketPrice = "Gratis (Kampung Rp 5.000)",
                ticketPriceAmount = 0,
                openingHours = "24 Jam (Kampung: 07.00 - 20.00 WIB)",
                operationalDays = "Setiap Hari (Senin - Minggu)",
                latitude = -7.977810,
                longitude = 112.630510,
                isPopular = true,
                category = "Budaya & Sejarah",
                cityId = "malang",
                categoryId = "cat_heritage"
            ),
            Place(
                id = "place_alun_tugu",
                name = "Alun-Alun Tugu Malang",
                location = "Jl. Tugu, Kiduldalem, Kec. Klojen, Kota Malang",
                district = "Kec. Klojen",
                city = "Kota Malang",
                rating = 4.6,
                reviewCount = 1,
                imageResId = R.drawable.img_destination_alun_tugu,
                galleryImageResIds = listOf(
                    R.drawable.img_destination_alun_tugu,
                    R.drawable.img_destination_night_view
                ),
                description = "Taman lingkar terbuka hijau di pusat pemerintahan Kota Malang yang dikelilingi kolam teratai, tugu kemerdekaan bersejarah, serta tata lampu taman klasik yang nyaman untuk bersantai pagi maupun malam hari.",
                facilities = listOf("Parkir", "Area Duduk", "Spot Foto", "Akses Ramah Kursi Roda", "Ramah Keluarga"),
                duration = "1-2 Jam",
                minDurationMinutes = 60,
                maxDurationMinutes = 120,
                ticketPrice = "Gratis",
                ticketPriceAmount = 0,
                openingHours = "24 Jam",
                operationalDays = "Setiap Hari (Senin - Minggu)",
                latitude = -7.977140,
                longitude = 112.634010,
                isPopular = false,
                category = "Ruang Publik",
                cityId = "malang",
                categoryId = "cat_public_space"
            ),
            Place(
                id = "place_museum_brawijaya",
                name = "Museum Brawijaya Malang",
                location = "Jl. Besar Ijen No. 25A, Gading Kasri, Kec. Klojen, Kota Malang",
                district = "Kec. Klojen",
                city = "Kota Malang",
                rating = 0.0,
                reviewCount = 0,
                imageResId = R.drawable.img_destination_kayutangan,
                description = "Museum sejarah perjuangan kemerdekaan di koridor teduh Jalan Ijen yang menyimpan koleksi senjata bersejarah, kendaraan perang, memorabilia Panglima Besar Jenderal Sudirman, hingga Gerbong Maut Bondowoso.",
                facilities = listOf("Parkir", "Toilet", "Mushola", "Area Duduk", "Spot Foto", "Ramah Keluarga"),
                duration = "1-2 Jam",
                minDurationMinutes = 60,
                maxDurationMinutes = 120,
                ticketPrice = "Rp 10.000 / orang",
                ticketPriceAmount = 10_000,
                openingHours = "08.00 - 15.00 WIB",
                operationalDays = "Setiap Hari (Senin - Minggu)",
                latitude = -7.971994,
                longitude = 112.620979,
                isPopular = false,
                category = "Budaya & Sejarah",
                cityId = "malang",
                categoryId = "cat_heritage"
            ),
            Place(
                id = "place_alun_malang",
                name = "Alun-Alun Kota Malang",
                location = "Jl. Merdeka Selatan, Kiduldalem, Kec. Klojen, Kota Malang",
                district = "Kec. Klojen",
                city = "Kota Malang",
                rating = 0.0,
                reviewCount = 0,
                imageResId = R.drawable.img_destination_alun_tugu,
                description = "Ruang terbuka hijau legendaris di jantung Kota Malang tepat di depan Masjid Agung Jami dengan area bermain anak, taman teduh, air mancur, serta kawasan santai favorit warga dan kawanan burung merpati.",
                facilities = listOf("Parkir", "Toilet", "Area Duduk", "Ramah Keluarga", "Akses Ramah Kursi Roda", "Spot Foto"),
                duration = "1-2 Jam",
                minDurationMinutes = 60,
                maxDurationMinutes = 120,
                ticketPrice = "Gratis",
                ticketPriceAmount = 0,
                openingHours = "24 Jam",
                operationalDays = "Setiap Hari (Senin - Minggu)",
                latitude = -7.982613,
                longitude = 112.630820,
                isPopular = true,
                category = "Ruang Publik",
                cityId = "malang",
                categoryId = "cat_public_space"
            ),
            Place(
                id = "place_kampung_tridi",
                name = "Kampung Tridi Malang",
                location = "Jl. Temenggungan Ledok, Kesatrian, Kec. Blimbing, Kota Malang",
                district = "Kec. Blimbing",
                city = "Kota Malang",
                rating = 0.0,
                reviewCount = 0,
                imageResId = R.drawable.img_destination_jodipan,
                description = "Kampung wisata tematik penuh lukisan mural tiga dimensi interaktif di seberang Sungai Brantas yang terhubung langsung dengan Kampung Jodipan melalui Jembatan Kaca Ngalam Indonesia.",
                facilities = listOf("Parkir", "Toilet", "Spot Foto", "Kantin / Kuliner", "Mushola"),
                duration = "1-2 Jam",
                minDurationMinutes = 60,
                maxDurationMinutes = 120,
                ticketPrice = "Rp 5.000 / orang",
                ticketPriceAmount = 5_000,
                openingHours = "07.00 - 18.00 WIB",
                operationalDays = "Setiap Hari (Senin - Minggu)",
                latitude = -7.982290,
                longitude = 112.637833,
                isPopular = true,
                category = "Wisata Kota",
                cityId = "malang",
                categoryId = "cat_city"
            ),
            Place(
                id = "place_toko_oen",
                name = "Toko Oen Malang",
                location = "Jl. Jenderal Basuki Rahmat No. 5, Kauman, Kec. Klojen, Kota Malang",
                district = "Kec. Klojen",
                city = "Kota Malang",
                rating = 0.0,
                reviewCount = 0,
                imageResId = R.drawable.img_destination_culinary,
                description = "Restoran dan kedai es krim bersejarah yang berdiri sejak 1930 di koridor Kayutangan, mempertahankan interior kolonial autentik dengan menu es krim klasik, kue kering jadul, dan hidangan Nusantara-Eropa.",
                facilities = listOf("Parkir", "Toilet", "Kantin / Kuliner", "Area Duduk", "Ruang Ber-AC", "Spot Foto"),
                duration = "1-2 Jam",
                minDurationMinutes = 60,
                maxDurationMinutes = 120,
                ticketPrice = "Menu mulai Rp 25.000",
                ticketPriceAmount = 25_000,
                openingHours = "08.00 - 21.30 WIB",
                operationalDays = "Setiap Hari (Senin - Minggu)",
                latitude = -7.980703,
                longitude = 112.630220,
                isPopular = true,
                category = "Kuliner",
                cityId = "malang",
                categoryId = "cat_culinary"
            ),
            Place(
                id = "place_tuin_cafe",
                name = "Tuin Cafe Malang",
                location = "Jl. Selorejo No. 32A, Lowokwaru, Kec. Lowokwaru, Kota Malang",
                district = "Kec. Lowokwaru",
                city = "Kota Malang",
                rating = 0.0,
                reviewCount = 0,
                imageResId = R.drawable.img_destination_cafe,
                description = "Kafe nyaman bernuansa hangat di kawasan Lowokwaru dengan pilihan kopi, minuman segar, dan makanan rumahan modern. Cocok untuk bersantai sore, berdiskusi santai, maupun bekerja dengan laptop.",
                facilities = listOf("Parkir", "Toilet", "Wi-Fi", "Stop Kontak", "Ruang Ber-AC", "Area Duduk", "Kantin / Kuliner"),
                duration = "1-3 Jam",
                minDurationMinutes = 60,
                maxDurationMinutes = 180,
                ticketPrice = "Menu mulai Rp 20.000",
                ticketPriceAmount = 20_000,
                openingHours = "08.00 - 23.00 WIB",
                operationalDays = "Setiap Hari (Senin - Minggu)",
                latitude = -7.956200,
                longitude = 112.634000,
                isPopular = false,
                category = "Kafe",
                cityId = "malang",
                categoryId = "cat_cafe"
            ),
            Place(
                id = "place_perpus_um",
                name = "Perpustakaan Universitas Negeri Malang",
                location = "Jl. Semarang No. 5, Sumbersari, Kec. Klojen, Kota Malang",
                district = "Kec. Klojen",
                city = "Kota Malang",
                rating = 0.0,
                reviewCount = 0,
                imageResId = R.drawable.img_destination_kayutangan,
                description = "Perpustakaan pusat modern berlantai empat dengan ruang baca tenang, meja belajar luas, koleksi buku akademik serta literatur umum lengkap, konektivitas Wi-Fi, dan akses nyaman untuk belajar mandiri maupun kelompok.",
                facilities = listOf("Parkir", "Toilet", "Wi-Fi", "Stop Kontak", "Ruang Ber-AC", "Area Duduk", "Mushola"),
                duration = "2-4 Jam",
                minDurationMinutes = 120,
                maxDurationMinutes = 240,
                ticketPrice = "Gratis (Tamu mendaftar di lobi)",
                ticketPriceAmount = 0,
                openingHours = "08.00 - 16.00 WIB",
                operationalDays = "Senin - Jumat (Tutup akhir pekan)",
                latitude = -7.961850,
                longitude = 112.617450,
                isPopular = false,
                category = "Tempat Belajar",
                cityId = "malang",
                categoryId = "cat_study"
            ),
            Place(
                id = "place_splendid_malang",
                name = "Pasar Bunga Splendid Malang",
                location = "Jl. Brawijaya, Kauman, Kec. Klojen, Kota Malang",
                district = "Kec. Klojen",
                city = "Kota Malang",
                rating = 0.0,
                reviewCount = 0,
                imageResId = R.drawable.img_destination_alun_tugu,
                description = "Pasar tanaman hias dan bunga segar ikonik di tepi aliran sungai dekat kawasan Balai Kota Malang. Menawarkan ratusan jenis anggrek, kaktus, tanaman tropis, hingga lorong hijau yang fotogenik di pagi hari.",
                facilities = listOf("Parkir", "Toilet", "Spot Foto", "Kantin / Kuliner", "Ramah Keluarga"),
                duration = "1-2 Jam",
                minDurationMinutes = 60,
                maxDurationMinutes = 120,
                ticketPrice = "Gratis",
                ticketPriceAmount = 0,
                openingHours = "07.00 - 17.00 WIB",
                operationalDays = "Setiap Hari (Senin - Minggu)",
                latitude = -7.977799,
                longitude = 112.631228,
                isPopular = false,
                category = "Ruang Publik",
                cityId = "malang",
                categoryId = "cat_public_space"
            ),
            // Kota Batu (5)
            Place(
                id = "place_museum_angkut",
                name = "Museum Angkut Batu",
                location = "Jl. Terusan Sultan Agung No. 2, Ngaglik, Kec. Batu, Kota Batu",
                district = "Kec. Batu",
                city = "Kota Batu",
                rating = 4.8,
                reviewCount = 1,
                imageResId = R.drawable.img_destination_photo,
                galleryImageResIds = listOf(
                    R.drawable.img_destination_photo,
                    R.drawable.img_destination_night_view,
                    R.drawable.img_destination_cafe
                ),
                description = "Museum transportasi terbesar di Asia Tenggara yang memamerkan ratusan koleksi kendaraan antik hingga modern lintas zaman dengan zona tematik Eropa, Hollywood, Istana Buckingham, dan Pasar Apung Nusantara.",
                facilities = listOf("Parkir", "Toilet", "Mushola", "Kantin / Kuliner", "Spot Foto", "Ramah Keluarga", "Akses Ramah Kursi Roda"),
                duration = "2-4 Jam",
                minDurationMinutes = 120,
                maxDurationMinutes = 240,
                ticketPrice = "Rp 100.000 / orang",
                ticketPriceAmount = 100_000,
                openingHours = "12.00 - 20.00 WIB",
                operationalDays = "Setiap Hari (Senin - Minggu)",
                latitude = -7.878829,
                longitude = 112.520139,
                isPopular = true,
                category = "Rekreasi Keluarga",
                cityId = "batu",
                categoryId = "cat_family"
            ),
            Place(
                id = "place_alun_batu",
                name = "Alun-Alun Kota Wisata Batu",
                location = "Jl. Diponegoro, Sisir, Kec. Batu, Kota Batu",
                district = "Kec. Batu",
                city = "Kota Batu",
                rating = 4.7,
                reviewCount = 1,
                imageResId = R.drawable.img_destination_night_view,
                galleryImageResIds = listOf(
                    R.drawable.img_destination_night_view,
                    R.drawable.img_destination_culinary
                ),
                description = "Ruang publik ikonik berhawa sejuk di pusat Kota Batu dengan wahana Bianglala raksasa, air mancur apel khas Batu, taman bermain keluarga, serta pusat kuliner malam legendaris seperti Pos Ketan.",
                facilities = listOf("Parkir", "Toilet", "Mushola", "Kantin / Kuliner", "Area Duduk", "Ramah Keluarga", "Spot Foto"),
                duration = "1-2 Jam",
                minDurationMinutes = 60,
                maxDurationMinutes = 120,
                ticketPrice = "Gratis (Bianglala Rp 5.000)",
                ticketPriceAmount = 0,
                openingHours = "24 Jam",
                operationalDays = "Setiap Hari (Senin - Minggu)",
                latitude = -7.871184,
                longitude = 112.526898,
                isPopular = false,
                category = "Ruang Publik",
                cityId = "batu",
                categoryId = "cat_public_space"
            ),
            Place(
                id = "place_jatim_park_1",
                name = "Jawa Timur Park 1",
                location = "Jl. Kartika No. 2, Sisir, Kec. Batu, Kota Batu",
                district = "Kec. Batu",
                city = "Kota Batu",
                rating = 0.0,
                reviewCount = 0,
                imageResId = R.drawable.img_destination_photo,
                description = "Taman rekreasi dan edukasi legendaris di Kota Batu yang menggabungkan wahana permainan seru, waterboom, Science Center interaktif, Galeri Etnik Nusantara, hingga Museum Tubuh dalam satu kawasan sejuk.",
                facilities = listOf("Parkir", "Toilet", "Mushola", "Kantin / Kuliner", "Area Duduk", "Ramah Keluarga", "Spot Foto"),
                duration = "3-5 Jam",
                minDurationMinutes = 180,
                maxDurationMinutes = 300,
                ticketPrice = "Rp 100.000 / orang",
                ticketPriceAmount = 100_000,
                openingHours = "08.30 - 16.30 WIB",
                operationalDays = "Setiap Hari (Senin - Minggu)",
                latitude = -7.884246,
                longitude = 112.524699,
                isPopular = true,
                category = "Rekreasi Keluarga",
                cityId = "batu",
                categoryId = "cat_family"
            ),
            Place(
                id = "place_jatim_park_2",
                name = "Jawa Timur Park 2 (Batu Secret Zoo)",
                location = "Jl. Raya Oro-Oro Ombo No. 9, Temas, Kec. Batu, Kota Batu",
                district = "Kec. Batu",
                city = "Kota Batu",
                rating = 0.0,
                reviewCount = 0,
                imageResId = R.drawable.img_destination_photo,
                description = "Kawasan konservasi satwa modern berstandar internasional yang memadukan Batu Secret Zoo dengan ratusan spesies eksotis dari berbagai benua serta Museum Satwa megah bergaya arsitektur klasik.",
                facilities = listOf("Parkir", "Toilet", "Mushola", "Kantin / Kuliner", "Area Duduk", "Ramah Keluarga", "Akses Ramah Kursi Roda"),
                duration = "3-5 Jam",
                minDurationMinutes = 180,
                maxDurationMinutes = 300,
                ticketPrice = "Rp 125.000 / orang",
                ticketPriceAmount = 125_000,
                openingHours = "08.30 - 16.30 WIB",
                operationalDays = "Setiap Hari (Senin - Minggu)",
                latitude = -7.888993,
                longitude = 112.528153,
                isPopular = true,
                category = "Rekreasi Keluarga",
                cityId = "batu",
                categoryId = "cat_family"
            ),
            Place(
                id = "place_jatim_park_3",
                name = "Jawa Timur Park 3 (Dino Park)",
                location = "Jl. Raya Ir. Soekarno No. 144, Beji, Kec. Junrejo, Kota Batu",
                district = "Kec. Junrejo",
                city = "Kota Batu",
                rating = 0.0,
                reviewCount = 0,
                imageResId = R.drawable.img_destination_night_view,
                description = "Destinasi wisata keluarga bertema prasejarah dan teknologi modern dengan wahana Dino Park interaktif, Museum Musik Dunia, The Legend Stars, Fun Tech Plaza, serta taman cahaya Millennial Glow Garden.",
                facilities = listOf("Parkir", "Toilet", "Mushola", "Kantin / Kuliner", "Spot Foto", "Ramah Keluarga", "Akses Ramah Kursi Roda"),
                duration = "3-5 Jam",
                minDurationMinutes = 180,
                maxDurationMinutes = 300,
                ticketPrice = "Rp 80.000 / zona",
                ticketPriceAmount = 80_000,
                openingHours = "11.00 - 20.00 WIB",
                operationalDays = "Setiap Hari (Senin - Minggu)",
                latitude = -7.898121,
                longitude = 112.553979,
                isPopular = true,
                category = "Rekreasi Keluarga",
                cityId = "batu",
                categoryId = "cat_family"
            ),
            // Kab. Malang (4)
            Place(
                id = "place_bromo",
                name = "Gunung Bromo & Lautan Pasir",
                location = "Taman Nasional Bromo Tengger Semeru, Kab. Malang",
                district = "Kec. Poncokusumo",
                city = "Kab. Malang",
                rating = 5.0,
                reviewCount = 1,
                imageResId = R.drawable.img_destination_bromo,
                galleryImageResIds = listOf(
                    R.drawable.img_destination_bromo,
                    R.drawable.img_destination_photo,
                    R.drawable.img_destination_night_view
                ),
                description = "Kaldera vulkanik ikonik Jawa Timur dengan panorama matahari terbit dari Bukit Penanjakan, lautan pasir berbisik, Pura Luhur Poten, kawah aktif berlatar Gunung Batok, dan padang savana Bukit Teletubbies.",
                facilities = listOf("Parkir", "Toilet", "Kantin / Kuliner", "Spot Foto", "Mushola"),
                duration = "4-6 Jam",
                minDurationMinutes = 240,
                maxDurationMinutes = 360,
                ticketPrice = "Rp 29.000 (Domestik) / Rp 320.000 (Mancanegara)",
                ticketPriceAmount = 29_000,
                openingHours = "00.00 - 18.00 WIB (Sunrise Tour)",
                operationalDays = "Setiap Hari (Senin - Minggu)",
                latitude = -7.942069,
                longitude = 112.952977,
                isPopular = true,
                category = "Pegunungan",
                cityId = "kab_malang",
                categoryId = "cat_mountain"
            ),
            Place(
                id = "place_waterfall",
                name = "Coban Rondo & Taman Labirin",
                location = "Jl. Coban Rondo, Pandesari, Kec. Pujon, Kabupaten Malang",
                district = "Kec. Pujon",
                city = "Kab. Malang",
                rating = 4.7,
                reviewCount = 1,
                imageResId = R.drawable.img_destination_waterfall,
                galleryImageResIds = listOf(
                    R.drawable.img_destination_waterfall,
                    R.drawable.img_destination_photo
                ),
                description = "Air terjun alami setinggi 84 meter di lereng Gunung Panderman yang sejuk dan asri, dilengkapi taman labirin tanaman hijau, hutan pinus perkemahan, serta wahana rekreasi alam keluarga.",
                facilities = listOf("Parkir", "Toilet", "Mushola", "Kantin / Kuliner", "Area Duduk", "Spot Foto", "Ramah Keluarga"),
                duration = "2-3 Jam",
                minDurationMinutes = 120,
                maxDurationMinutes = 180,
                ticketPrice = "Rp 35.000 / orang",
                ticketPriceAmount = 35_000,
                openingHours = "08.00 - 17.00 WIB",
                operationalDays = "Setiap Hari (Senin - Minggu)",
                latitude = -7.884910,
                longitude = 112.477380,
                isPopular = true,
                category = "Wisata Alam",
                cityId = "kab_malang",
                categoryId = "cat_nature"
            ),
            Place(
                id = "place_balekambang",
                name = "Pantai Balekambang",
                location = "Desa Srigonco, Kec. Bantur, Kabupaten Malang",
                district = "Kec. Bantur",
                city = "Kab. Malang",
                rating = 0.0,
                reviewCount = 0,
                imageResId = R.drawable.img_category_beach,
                description = "Pantai pasir putih membentang luas di pesisir selatan Malang dengan ikon jembatan menuju Pulau Ismoyo dan Pura Amerta Jati yang memikat, sering dijuluki Tanah Lot-nya Jawa Timur.",
                facilities = listOf("Parkir", "Toilet", "Mushola", "Kantin / Kuliner", "Area Duduk", "Spot Foto"),
                duration = "2-4 Jam",
                minDurationMinutes = 120,
                maxDurationMinutes = 240,
                ticketPrice = "Rp 15.000 / orang",
                ticketPriceAmount = 15_000,
                openingHours = "24 Jam (Loket: 06.00 - 18.00 WIB)",
                operationalDays = "Setiap Hari (Senin - Minggu)",
                latitude = -8.403315,
                longitude = 112.539768,
                isPopular = true,
                category = "Wisata Alam",
                cityId = "kab_malang",
                categoryId = "cat_nature"
            ),
            Place(
                id = "place_candi_singosari",
                name = "Candi Singosari",
                location = "Jl. Kertanegara No. 148, Candirenggo, Kec. Singosari, Kabupaten Malang",
                district = "Kec. Singosari",
                city = "Kab. Malang",
                rating = 0.0,
                reviewCount = 0,
                imageResId = R.drawable.img_destination_kayutangan,
                description = "Situs candi bercorak Hindu-Buddha peninggalan Kerajaan Singhasari abad ke-13 yang dibangun untuk menghormati Raja Kertanegara, terkenal dengan pahatan kepala Kala detail dan halaman taman hijau yang tenang.",
                facilities = listOf("Parkir", "Toilet", "Area Duduk", "Spot Foto", "Ramah Keluarga"),
                duration = "1-2 Jam",
                minDurationMinutes = 60,
                maxDurationMinutes = 120,
                ticketPrice = "Gratis",
                ticketPriceAmount = 0,
                openingHours = "07.00 - 16.00 WIB",
                operationalDays = "Setiap Hari (Senin - Minggu)",
                latitude = -7.887744,
                longitude = 112.663909,
                isPopular = false,
                category = "Budaya & Sejarah",
                cityId = "kab_malang",
                categoryId = "cat_heritage"
            ),
            // Yogyakarta (4)
            Place(
                id = "place_malioboro",
                name = "Malioboro",
                location = "Jl. Malioboro, Sosromenduran, Gedong Tengen, Kota Yogyakarta",
                district = "Kemantren Gedong Tengen",
                city = "Yogyakarta",
                rating = 4.9,
                reviewCount = 1,
                imageResId = R.drawable.img_place_malioboro,
                galleryImageResIds = listOf(
                    R.drawable.img_place_malioboro,
                    R.drawable.img_destination_night_view,
                    R.drawable.img_destination_culinary
                ),
                description = "Koridor jalan ikonik di jantung Kota Yogyakarta dengan pedestrian rindang, deretan toko batik dan kerajinan lokal, kuliner gudeg dan angkringan malam, serta atraksi seniman jalanan yang hangat.",
                facilities = listOf("Parkir", "Toilet", "Area Duduk", "Kantin / Kuliner", "Spot Foto", "Akses Ramah Kursi Roda"),
                duration = "2-3 Jam",
                minDurationMinutes = 120,
                maxDurationMinutes = 180,
                ticketPrice = "Gratis",
                ticketPriceAmount = 0,
                openingHours = "24 Jam",
                operationalDays = "Setiap Hari (Senin - Minggu)",
                latitude = -7.793249,
                longitude = 110.365775,
                isPopular = true,
                category = "Wisata Kota",
                cityId = "jogja",
                categoryId = "cat_city"
            ),
            Place(
                id = "place_taman_sari",
                name = "Taman Sari Yogyakarta",
                location = "Kompleks Wisata Taman Sari, Patehan, Kec. Kraton, Kota Yogyakarta",
                district = "Kemantren Kraton",
                city = "Yogyakarta",
                rating = 0.0,
                reviewCount = 0,
                imageResId = R.drawable.img_city_yogyakarta,
                description = "Kompleks istana air bersejarah peninggalan Keraton Yogyakarta abad ke-18 yang terkenal dengan kolam pemandian Umbul Pasiraman, lorong bawah tanah, serta arsitektur ikonik Masjid Bawah Tanah Sumur Gumuling.",
                facilities = listOf("Parkir", "Toilet", "Mushola", "Spot Foto", "Kantin / Kuliner"),
                duration = "1-2 Jam",
                minDurationMinutes = 60,
                maxDurationMinutes = 120,
                ticketPrice = "Rp 15.000 / orang",
                ticketPriceAmount = 15_000,
                openingHours = "09.00 - 15.00 WIB",
                operationalDays = "Setiap Hari (Senin - Minggu)",
                latitude = -7.810151,
                longitude = 110.358946,
                isPopular = true,
                category = "Budaya & Sejarah",
                cityId = "jogja",
                categoryId = "cat_heritage"
            ),
            Place(
                id = "place_ibarbo_park",
                name = "Ibarbo Park Yogyakarta",
                location = "Jl. Magelang KM 14, Jetis, Caturharjo, Kec. Sleman, DI Yogyakarta",
                district = "Kapanewon Sleman",
                city = "Yogyakarta",
                rating = 0.0,
                reviewCount = 0,
                imageResId = R.drawable.img_destination_photo,
                description = "Destinasi rekreasi keluarga dan pusat oleh-oleh terpadu bertema kota kartun di jalur Jogja-Magelang yang menghadirkan kubah Ibarbo Aviary berisi ratusan spesies burung, mini zoo interaktif, dan wahana Fun Town.",
                facilities = listOf("Parkir", "Toilet", "Mushola", "Kantin / Kuliner", "Area Duduk", "Spot Foto", "Ramah Keluarga"),
                duration = "2-4 Jam",
                minDurationMinutes = 120,
                maxDurationMinutes = 240,
                ticketPrice = "Rp 30.000 / orang",
                ticketPriceAmount = 30_000,
                openingHours = "09.00 - 20.00 WIB",
                operationalDays = "Setiap Hari (Senin - Minggu)",
                latitude = -7.685141,
                longitude = 110.339586,
                isPopular = true,
                category = "Rekreasi Keluarga",
                cityId = "jogja",
                categoryId = "cat_family"
            ),
            Place(
                id = "place_prambanan",
                name = "Candi Prambanan",
                location = "Jl. Raya Solo - Yogyakarta No. 16, Bokoharjo, Prambanan, Sleman",
                district = "Kapanewon Prambanan",
                city = "Yogyakarta",
                rating = 0.0,
                reviewCount = 0,
                imageResId = R.drawable.img_city_yogyakarta,
                description = "Kompleks candi Hindu terbesar di Indonesia sekaligus Warisan Dunia UNESCO dari abad ke-9 dengan menara utama Candi Siwa setinggi 47 meter, relief epik Ramayana, dan panorama senja yang megah.",
                facilities = listOf("Parkir", "Toilet", "Mushola", "Kantin / Kuliner", "Area Duduk", "Spot Foto", "Ramah Keluarga"),
                duration = "2-4 Jam",
                minDurationMinutes = 120,
                maxDurationMinutes = 240,
                ticketPrice = "Rp 50.000 / orang",
                ticketPriceAmount = 50_000,
                openingHours = "06.30 - 17.30 WIB",
                operationalDays = "Setiap Hari (Pelataran utama tutup Senin)",
                latitude = -7.752227,
                longitude = 110.491533,
                isPopular = true,
                category = "Budaya & Sejarah",
                cityId = "jogja",
                categoryId = "cat_heritage"
            ),
            // Semarang (3)
            Place(
                id = "place_kota_lama",
                name = "Kota Lama Semarang",
                location = "Jl. Letjen Suprapto, Tanjung Mas, Kec. Semarang Utara, Kota Semarang",
                district = "Kec. Semarang Utara",
                city = "Semarang",
                rating = 4.7,
                reviewCount = 1,
                imageResId = R.drawable.img_place_kota_lama,
                galleryImageResIds = listOf(
                    R.drawable.img_place_kota_lama,
                    R.drawable.img_destination_cafe
                ),
                description = "Kawasan cagar budaya Little Netherland seluas 31 hektare dengan puluhan gedung kolonial terawat, ikon Gereja Blenduk berkubah perunggu, Taman Srigunting, galeri seni, dan kafe bersejarah.",
                facilities = listOf("Parkir", "Toilet", "Area Duduk", "Kantin / Kuliner", "Spot Foto", "Akses Ramah Kursi Roda"),
                duration = "2-3 Jam",
                minDurationMinutes = 120,
                maxDurationMinutes = 180,
                ticketPrice = "Gratis",
                ticketPriceAmount = 0,
                openingHours = "08.00 - 22.00 WIB",
                operationalDays = "Setiap Hari (Senin - Minggu)",
                latitude = -6.967230,
                longitude = 110.426898,
                isPopular = true,
                category = "Budaya & Sejarah",
                cityId = "semarang",
                categoryId = "cat_heritage"
            ),
            Place(
                id = "place_lawang_sewu",
                name = "Lawang Sewu",
                location = "Jl. Pemuda No. 160, Sekayu, Kec. Semarang Tengah, Kota Semarang",
                district = "Kec. Semarang Tengah",
                city = "Semarang",
                rating = 0.0,
                reviewCount = 0,
                imageResId = R.drawable.img_place_kota_lama,
                description = "Gedung bersejarah peninggalan Nederlandsch-Indische Spoorweg Maatschappij tahun 1904 yang memukau dengan deretan pintu lengkung simetris, kaca patri artistik, dan museum sejarah perkeretaapian Indonesia.",
                facilities = listOf("Parkir", "Toilet", "Mushola", "Area Duduk", "Spot Foto", "Ramah Keluarga"),
                duration = "1-2 Jam",
                minDurationMinutes = 60,
                maxDurationMinutes = 120,
                ticketPrice = "Rp 20.000 / orang",
                ticketPriceAmount = 20_000,
                openingHours = "08.00 - 20.00 WIB",
                operationalDays = "Setiap Hari (Senin - Minggu)",
                latitude = -6.983979,
                longitude = 110.410791,
                isPopular = true,
                category = "Budaya & Sejarah",
                cityId = "semarang",
                categoryId = "cat_heritage"
            ),
            Place(
                id = "place_sam_poo_kong",
                name = "Klenteng Sam Poo Kong",
                location = "Jl. Simongan No. 129, Bongsari, Kec. Semarang Barat, Kota Semarang",
                district = "Kec. Semarang Barat",
                city = "Semarang",
                rating = 0.0,
                reviewCount = 0,
                imageResId = R.drawable.img_place_kota_lama,
                description = "Kompleks klenteng bersejarah bernuansa arsitektur Tionghoa dan Jawa peninggalan persinggahan Laksamana Cheng Ho di Semarang, dihiasi atap pagoda merah megah, relief batu, dan halaman luas yang fotogenik.",
                facilities = listOf("Parkir", "Toilet", "Kantin / Kuliner", "Area Duduk", "Spot Foto", "Ramah Keluarga"),
                duration = "1-2 Jam",
                minDurationMinutes = 60,
                maxDurationMinutes = 120,
                ticketPrice = "Rp 20.000 / orang",
                ticketPriceAmount = 20_000,
                openingHours = "08.00 - 20.00 WIB",
                operationalDays = "Setiap Hari (Senin - Minggu)",
                latitude = -6.995872,
                longitude = 110.398384,
                isPopular = true,
                category = "Budaya & Sejarah",
                cityId = "semarang",
                categoryId = "cat_heritage"
            )
        )
    )

    override fun getCityDestinations(): Flow<List<CityDestination>> = flowOf(cities)

    override fun getPopularPlaces(): Flow<List<Place>> = allPlaces.map { list ->
        list.filter { it.isPublished && it.isPopular }
    }

    override fun getCategories(): Flow<List<CategoryItem>> = flowOf(categories)

    override fun getPlaces(): Flow<List<Place>> = allPlaces.map { list ->
        list.filter { it.isPublished }
    }

    override fun getAllPlacesForAdmin(): Flow<List<Place>> = allPlaces.asStateFlow()

    override fun getPlaceById(id: String): Flow<Place?> = allPlaces.map { list ->
        list.find { it.id == id }
    }

    override fun getCachedCityDestinations(): List<CityDestination> = cities

    override fun getCachedCategories(): List<CategoryItem> = categories

    override fun getCachedPlaces(): List<Place> = allPlaces.value.filter { it.isPublished }

    override fun getCachedPlaceById(id: String): Place? = allPlaces.value.find { it.id == id }

    override fun searchPlaces(
        query: String,
        cityId: String?,
        categoryId: String?
    ): Flow<List<Place>> = getPlaces().map { list ->
        val resolvedCityName = cityId?.let { id ->
            cities.find { it.id.equals(id, ignoreCase = true) || it.name.equals(id, ignoreCase = true) }?.name ?: id
        }
        val resolvedCategoryName = categoryId?.let { id ->
            categories.find { it.id.equals(id, ignoreCase = true) || it.name.equals(id, ignoreCase = true) }?.name ?: id
        }

        list.filter { place ->
            val matchesQuery = query.isBlank() ||
                place.name.contains(query, ignoreCase = true) ||
                place.location.contains(query, ignoreCase = true) ||
                place.district.contains(query, ignoreCase = true) ||
                place.city.contains(query, ignoreCase = true) ||
                place.category.contains(query, ignoreCase = true) ||
                place.description.contains(query, ignoreCase = true)

            val matchesCity = resolvedCityName.isNullOrBlank() ||
                place.city.equals(resolvedCityName, ignoreCase = true)

            val matchesCategory = resolvedCategoryName.isNullOrBlank() ||
                place.category.equals(resolvedCategoryName, ignoreCase = true)

            matchesQuery && matchesCity && matchesCategory
        }
    }

    override suspend fun createPlace(
        input: PlaceUpsertInput,
        photos: List<PlacePhotoSubmission>
    ): Result<Place> {
        val cityName = cities.firstOrNull { it.id == input.cityId }?.name ?: "Kota Malang"
        val categoryName = categories.firstOrNull { it.id == input.categoryId }?.name ?: "Wisata Kota"
        val id = input.id?.takeIf { it.isNotBlank() }
            ?: PlaceValidator.generateSlugId(input.name, UUID.randomUUID().toString().take(6))
        val galleryUrls = resolveLocalPhotoUrls(id, photos).ifEmpty {
            listOfNotNull(input.imageUrl?.trim()?.takeIf { it.isNotBlank() })
        }
        val created = Place(
            id = id,
            name = input.name.trim(),
            location = input.location.trim(),
            district = input.district.trim(),
            city = cityName,
            rating = 0.0,
            imageResId = R.drawable.img_destination_photo,
            imageUrl = galleryUrls.firstOrNull(),
            galleryImageUrls = galleryUrls,
            description = input.description.trim(),
            facilities = input.facilities.map { it.trim() }.filter { it.isNotBlank() }.distinct(),
            duration = Place.formatDurationRange(input.minDurationMinutes, input.maxDurationMinutes, "1-2 Jam"),
            minDurationMinutes = input.minDurationMinutes,
            maxDurationMinutes = input.maxDurationMinutes,
            ticketPrice = input.ticketPrice.trim().ifBlank { if (input.ticketPriceAmount <= 0) "Gratis" else "Rp ${input.ticketPriceAmount}" },
            ticketPriceAmount = input.ticketPriceAmount.coerceAtLeast(0),
            openingHours = input.openingHours.trim(),
            operationalDays = input.operationalDays.trim(),
            latitude = input.latitude,
            longitude = input.longitude,
            isPopular = input.isPopular,
            isPublished = input.isPublished,
            category = categoryName,
            cityId = input.cityId,
            categoryId = input.categoryId
        )
        allPlaces.update { current -> listOf(created) + current.filterNot { it.id == id } }
        return Result.success(created)
    }

    override suspend fun updatePlace(
        input: PlaceUpsertInput,
        photos: List<PlacePhotoSubmission>?
    ): Result<Place> {
        val targetId = input.id?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalArgumentException("ID destinasi wajib diisi."))
        val existing = allPlaces.value.firstOrNull { it.id == targetId }
            ?: return Result.failure(NoSuchElementException("Destinasi tidak ditemukan."))
        val cityName = cities.firstOrNull { it.id == input.cityId }?.name ?: existing.city
        val categoryName = categories.firstOrNull { it.id == input.categoryId }?.name ?: existing.category
        val galleryUrls = if (photos != null) {
            resolveLocalPhotoUrls(targetId, photos)
        } else {
            existing.galleryImageUrls
        }
        val coverUrl = if (photos != null) galleryUrls.firstOrNull() else (input.imageUrl ?: existing.imageUrl)
        val updated = existing.copy(
            name = input.name.trim(),
            location = input.location.trim(),
            district = input.district.trim(),
            city = cityName,
            imageUrl = coverUrl,
            galleryImageUrls = galleryUrls,
            description = input.description.trim(),
            facilities = input.facilities.map { it.trim() }.filter { it.isNotBlank() }.distinct(),
            duration = Place.formatDurationRange(input.minDurationMinutes, input.maxDurationMinutes, existing.duration),
            minDurationMinutes = input.minDurationMinutes,
            maxDurationMinutes = input.maxDurationMinutes,
            ticketPrice = input.ticketPrice.trim().ifBlank { existing.ticketPrice },
            ticketPriceAmount = input.ticketPriceAmount.coerceAtLeast(0),
            openingHours = input.openingHours.trim(),
            operationalDays = input.operationalDays.trim(),
            latitude = input.latitude,
            longitude = input.longitude,
            isPopular = input.isPopular,
            isPublished = input.isPublished,
            category = categoryName,
            cityId = input.cityId,
            categoryId = input.categoryId
        )
        allPlaces.update { current -> current.map { if (it.id == targetId) updated else it } }
        return Result.success(updated)
    }

    private fun resolveLocalPhotoUrls(placeId: String, photos: List<PlacePhotoSubmission>): List<String> =
        photos.take(MAX_OFFICIAL_PLACE_PHOTOS).mapIndexedNotNull { index, item ->
            when (item) {
                is PlacePhotoSubmission.Existing -> item.imageUrl.trim().takeIf { it.isNotBlank() }
                is PlacePhotoSubmission.NewUpload -> "local://$placeId/photo_${index}_${UUID.randomUUID().toString().take(6)}.webp"
            }
        }.distinct()

    override suspend fun setPlacePublished(placeId: String, isPublished: Boolean): Result<Place> {
        val existing = allPlaces.value.firstOrNull { it.id == placeId }
            ?: return Result.failure(NoSuchElementException("Destinasi tidak ditemukan."))
        val updated = existing.copy(isPublished = isPublished)
        allPlaces.update { current -> current.map { if (it.id == placeId) updated else it } }
        return Result.success(updated)
    }

    override suspend fun deletePlace(placeId: String): Result<Unit> {
        if (allPlaces.value.none { it.id == placeId }) {
            return Result.failure(NoSuchElementException("Destinasi tidak ditemukan."))
        }
        allPlaces.update { current -> current.filterNot { it.id == placeId } }
        return Result.success(Unit)
    }
}
