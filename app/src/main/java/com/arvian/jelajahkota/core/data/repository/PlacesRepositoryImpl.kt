package com.arvian.jelajahkota.core.data.repository

import com.arvian.jelajahkota.R
import com.arvian.jelajahkota.core.domain.model.CategoryItem
import com.arvian.jelajahkota.core.domain.model.CityDestination
import com.arvian.jelajahkota.core.domain.model.Place
import com.arvian.jelajahkota.core.domain.repository.PlacesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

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
        CategoryItem(id = "cat_heritage", name = "Budaya & Sejarah", iconResId = R.drawable.img_destination_cafe),
        CategoryItem(id = "cat_mountain", name = "Pegunungan", iconResId = R.drawable.img_category_mountain),
        CategoryItem(id = "cat_nature", name = "Wisata Alam", iconResId = R.drawable.img_destination_waterfall),
        CategoryItem(id = "cat_family", name = "Rekreasi Keluarga", iconResId = R.drawable.img_destination_photo)
    )

    private val allPlaces = MutableStateFlow(
        listOf(
            Place(
                id = "place_jodipan",
                name = "Kampung Warna-Warni Jodipan",
                location = "Jl. Juanda, Jodipan, Kec. Blimbing, Kota Malang",
                city = "Kota Malang",
                rating = 4.8,
                reviewCount = 2,
                imageResId = R.drawable.img_destination_jodipan,
                galleryImageResIds = listOf(
                    R.drawable.img_destination_jodipan,
                    R.drawable.img_destination_photo,
                    R.drawable.img_destination_cafe
                ),
                description = "Permukiman tepi Sungai Brantas yang disulap menjadi kanvas mural raksasa beraneka warna dengan jembatan kaca ikonik, lorong payung, dan ratusan spot foto kreatif karya mahasiswa dan seniman lokal.",
                duration = "1-2 Jam",
                minDurationMinutes = 60,
                maxDurationMinutes = 120,
                ticketPrice = "Rp 5.000 / orang",
                ticketPriceAmount = 5_000,
                openingHours = "07.00 - 18.00 WIB",
                operationalDays = "Setiap Hari (Senin - Minggu)",
                latitude = -7.983010,
                longitude = 112.637510,
                isPopular = true,
                category = "Wisata Kota"
            ),
            Place(
                id = "place_kayutangan",
                name = "Kayutangan Heritage",
                location = "Jl. Jenderal Basuki Rahmat, Klojen, Kota Malang",
                city = "Kota Malang",
                rating = 4.8,
                reviewCount = 1,
                imageResId = R.drawable.img_destination_kayutangan,
                galleryImageResIds = listOf(
                    R.drawable.img_destination_kayutangan,
                    R.drawable.img_destination_cafe,
                    R.drawable.img_destination_night_view
                ),
                description = "Kawasan cagar budaya Kota Malang dengan deretan bangunan bersejarah peninggalan era Hindia Belanda, kafe vintage estetik, jalur pedestrian bergaya Eropa, dan pertunjukan musik jalanan akhir pekan.",
                duration = "2-3 Jam",
                minDurationMinutes = 120,
                maxDurationMinutes = 180,
                ticketPrice = "Gratis",
                ticketPriceAmount = 0,
                openingHours = "24 Jam (Kafe: 08.00 - 23.00 WIB)",
                operationalDays = "Setiap Hari (Senin - Minggu)",
                latitude = -7.977810,
                longitude = 112.630510,
                isPopular = true,
                category = "Budaya & Sejarah"
            ),
            Place(
                id = "place_alun_tugu",
                name = "Alun-Alun Tugu Malang",
                location = "Jl. Tugu, Kiduldalem, Kec. Klojen, Kota Malang",
                city = "Kota Malang",
                rating = 4.6,
                reviewCount = 1,
                imageResId = R.drawable.img_destination_alun_tugu,
                galleryImageResIds = listOf(
                    R.drawable.img_destination_alun_tugu,
                    R.drawable.img_destination_night_view
                ),
                description = "Taman lingkar terbuka hijau pusat pemerintahan Kota Malang yang dikelilingi kolam teratai indah, tugu kemerdekaan bersejarah, dan air mancur menari dengan tata cahaya warna-warni di malam hari.",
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
                category = "Wisata Kota"
            ),
            Place(
                id = "place_museum_angkut",
                name = "Museum Angkut Batu",
                location = "Jl. Terusan Sultan Agung No.2, Ngaglik, Kota Batu",
                city = "Kota Batu",
                rating = 4.8,
                reviewCount = 1,
                imageResId = R.drawable.img_destination_photo,
                galleryImageResIds = listOf(
                    R.drawable.img_destination_photo,
                    R.drawable.img_destination_night_view,
                    R.drawable.img_destination_cafe
                ),
                description = "Museum transportasi terbesar di Asia Tenggara yang memamerkan ratusan koleksi kendaraan antik dan modern lintas zaman dengan zona foto bertema Eropa, Hollywood, hingga Pasar Apung Nusantara.",
                duration = "2-4 Jam",
                minDurationMinutes = 120,
                maxDurationMinutes = 240,
                ticketPrice = "Rp 100.000 / orang",
                ticketPriceAmount = 100_000,
                openingHours = "12.00 - 20.00 WIB",
                operationalDays = "Setiap Hari (Senin - Minggu)",
                latitude = -7.878950,
                longitude = 112.520020,
                isPopular = true,
                category = "Rekreasi Keluarga"
            ),
            Place(
                id = "place_alun_batu",
                name = "Alun-Alun Kota Wisata Batu",
                location = "Jl. Diponegoro, Sisir, Kec. Batu, Kota Batu",
                city = "Kota Batu",
                rating = 4.7,
                reviewCount = 1,
                imageResId = R.drawable.img_destination_night_view,
                galleryImageResIds = listOf(
                    R.drawable.img_destination_night_view,
                    R.drawable.img_destination_culinary
                ),
                description = "Ruang publik ikonik berhawa sejuk di pusat Kota Batu dengan wahana Bianglala raksasa, taman bermain keluarga, air mancur interaktif, serta kuliner legendaris Pos Ketan Legenda.",
                duration = "1-2 Jam",
                minDurationMinutes = 60,
                maxDurationMinutes = 120,
                ticketPrice = "Gratis (Bianglala Rp 5.000)",
                ticketPriceAmount = 0,
                openingHours = "24 Jam",
                operationalDays = "Setiap Hari (Senin - Minggu)",
                latitude = -7.871180,
                longitude = 112.526920,
                isPopular = false,
                category = "Rekreasi Keluarga"
            ),
            Place(
                id = "place_bromo",
                name = "Gunung Bromo & Lautan Pasir",
                location = "Taman Nasional Bromo Tengger Semeru, Kab. Malang",
                city = "Kab. Malang",
                rating = 5.0,
                reviewCount = 1,
                imageResId = R.drawable.img_destination_bromo,
                galleryImageResIds = listOf(
                    R.drawable.img_destination_bromo,
                    R.drawable.img_destination_photo,
                    R.drawable.img_destination_night_view
                ),
                description = "Salah satu kaldera terindah di dunia dengan pemandangan magis matahari terbit dari Bukit Penanjakan, lautan pasir berbisik, Pura Luhur Poten, kawah belerang aktif, dan padang savana Bukit Teletubbies.",
                duration = "4-6 Jam",
                minDurationMinutes = 240,
                maxDurationMinutes = 360,
                ticketPrice = "Rp 29.000 (Domestik) / Rp 320.000 (Mancanegara)",
                ticketPriceAmount = 29_000,
                openingHours = "00.00 - 18.00 WIB (Sunrise Tour)",
                operationalDays = "Setiap Hari (Senin - Minggu)",
                latitude = -7.942490,
                longitude = 112.953010,
                isPopular = true,
                category = "Pegunungan"
            ),
            Place(
                id = "place_waterfall",
                name = "Coban Rondo & Taman Labirin",
                location = "Pandesari, Kec. Pujon, Kabupaten Malang",
                city = "Kab. Malang",
                rating = 4.7,
                reviewCount = 1,
                imageResId = R.drawable.img_destination_waterfall,
                galleryImageResIds = listOf(
                    R.drawable.img_destination_waterfall,
                    R.drawable.img_destination_photo
                ),
                description = "Air terjun alami dengan ketinggian 84 meter di lereng Gunung Panderman yang sejuk, dilengkapi taman labirin tanaman hijau, wahana outbound, perkemahan pinus, dan udara pegunungan segar.",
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
                category = "Wisata Alam"
            ),
            Place(
                id = "place_malioboro",
                name = "Malioboro",
                location = "Sosromenduran, Gedong Tengen, Kota Yogyakarta",
                city = "Yogyakarta",
                rating = 4.9,
                reviewCount = 1,
                imageResId = R.drawable.img_place_malioboro,
                galleryImageResIds = listOf(
                    R.drawable.img_place_malioboro,
                    R.drawable.img_destination_night_view,
                    R.drawable.img_destination_culinary
                ),
                description = "Kawasan jalan ikonik di jantung kota Yogyakarta dengan pedestrian rindang, deretan seniman jalanan, pertokoan khas batik, kuliner gudeg, dan suasana malam heritage tempo dulu yang memikat jutaan pelancong.",
                duration = "2-3 Jam",
                minDurationMinutes = 120,
                maxDurationMinutes = 180,
                ticketPrice = "Gratis",
                ticketPriceAmount = 0,
                openingHours = "24 Jam (Setiap Hari)",
                operationalDays = "Setiap Hari (Senin - Minggu)",
                latitude = -7.792580,
                longitude = 110.365840,
                isPopular = true,
                category = "Wisata Kota"
            ),
            Place(
                id = "place_kota_lama",
                name = "Kota Lama Semarang",
                location = "Tanjung Mas, Kec. Semarang Utara, Kota Semarang",
                city = "Semarang",
                rating = 4.7,
                reviewCount = 1,
                imageResId = R.drawable.img_place_kota_lama,
                galleryImageResIds = listOf(
                    R.drawable.img_place_kota_lama,
                    R.drawable.img_destination_cafe
                ),
                description = "Little Netherland Indonesia seluas 31 hektare dengan lebih dari 50 gedung kuno megah yang telah direstorasi, Gereja Blenduk beratap kubah perunggu, pasar seni barang antik, dan taman srigunting.",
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
                category = "Budaya & Sejarah"
            ),
            Place(
                id = "place_museum_brawijaya",
                name = "Museum Brawijaya Malang",
                location = "Jl. Besar Ijen No. 25A, Gading Kasri, Kec. Klojen, Kota Malang",
                city = "Kota Malang",
                rating = 0.0,
                reviewCount = 0,
                imageResId = R.drawable.img_destination_kayutangan,
                description = "Museum sejarah perjuangan kemerdekaan di koridor teduh Jalan Ijen yang menyimpan koleksi senjata bersejarah, kendaraan perang, memorabilia Panglima Besar Jenderal Sudirman, hingga Gerbong Maut Bondowoso.",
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
                category = "Budaya & Sejarah"
            ),
            Place(
                id = "place_jatim_park_1",
                name = "Jawa Timur Park 1",
                location = "Jl. Kartika No. 2, Sisir, Kec. Batu, Kota Batu",
                city = "Kota Batu",
                rating = 0.0,
                reviewCount = 0,
                imageResId = R.drawable.img_destination_photo,
                description = "Taman rekreasi dan edukasi legendaris di Kota Batu yang menggabungkan wahana permainan seru, waterboom, Science Center interaktif, Galeri Etnik Nusantara, hingga Museum Tubuh dalam satu kawasan sejuk.",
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
                category = "Rekreasi Keluarga"
            ),
            Place(
                id = "place_jatim_park_2",
                name = "Jawa Timur Park 2 (Batu Secret Zoo)",
                location = "Jl. Raya Oro-Oro Ombo No. 9, Temas, Kec. Batu, Kota Batu",
                city = "Kota Batu",
                rating = 0.0,
                reviewCount = 0,
                imageResId = R.drawable.img_destination_photo,
                description = "Kawasan konservasi satwa modern berstandar internasional yang memadukan Batu Secret Zoo dengan ratusan spesies eksotis dari berbagai benua serta Museum Satwa megah bergaya arsitektur klasik.",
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
                category = "Rekreasi Keluarga"
            ),
            Place(
                id = "place_jatim_park_3",
                name = "Jawa Timur Park 3 (Dino Park)",
                location = "Jl. Raya Ir. Soekarno No. 144, Beji, Kec. Junrejo, Kota Batu",
                city = "Kota Batu",
                rating = 0.0,
                reviewCount = 0,
                imageResId = R.drawable.img_destination_night_view,
                description = "Destinasi wisata keluarga bertema prasejarah dan teknologi modern dengan wahana Dino Park interaktif, Museum Musik Dunia, The Legend Stars, Fun Tech Plaza, serta taman cahaya Millennial Glow Garden.",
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
                category = "Rekreasi Keluarga"
            ),
            Place(
                id = "place_balekambang",
                name = "Pantai Balekambang",
                location = "Desa Srigonco, Kec. Bantur, Kabupaten Malang",
                city = "Kab. Malang",
                rating = 0.0,
                reviewCount = 0,
                imageResId = R.drawable.img_category_beach,
                description = "Pantai pasir putih membentang luas di pesisir selatan Malang dengan ikon jembatan menuju Pulau Ismoyo dan Pura Amerta Jati yang memikat, sering dijuluki Tanah Lot-nya Jawa Timur.",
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
                category = "Wisata Alam"
            ),
            Place(
                id = "place_candi_singosari",
                name = "Candi Singosari",
                location = "Jl. Kertanegara No. 148, Candirenggo, Kec. Singosari, Kabupaten Malang",
                city = "Kab. Malang",
                rating = 0.0,
                reviewCount = 0,
                imageResId = R.drawable.img_destination_kayutangan,
                description = "Situs candi bercorak Hindu-Buddha peninggalan Kerajaan Singhasari abad ke-13 yang dibangun untuk menghormati Raja Kertanegara, terkenal dengan pahatan kepala Kala detail dan halaman taman hijau yang tenang.",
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
                category = "Budaya & Sejarah"
            ),
            Place(
                id = "place_taman_sari",
                name = "Taman Sari Yogyakarta",
                location = "Kompleks Wisata Taman Sari, Patehan, Kec. Kraton, Kota Yogyakarta",
                city = "Yogyakarta",
                rating = 0.0,
                reviewCount = 0,
                imageResId = R.drawable.img_city_yogyakarta,
                description = "Kompleks istana air bersejarah peninggalan Keraton Yogyakarta abad ke-18 yang terkenal dengan kolam pemandian Umbul Pasiraman, lorong bawah tanah, serta arsitektur ikonik Masjid Bawah Tanah Sumur Gumuling.",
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
                category = "Budaya & Sejarah"
            ),
            Place(
                id = "place_ibarbo_park",
                name = "Ibarbo Park Yogyakarta",
                location = "Jl. Magelang KM 14, Jetis, Caturharjo, Kec. Sleman, DI Yogyakarta",
                city = "Yogyakarta",
                rating = 0.0,
                reviewCount = 0,
                imageResId = R.drawable.img_destination_photo,
                description = "Destinasi rekreasi keluarga dan pusat oleh-oleh terpadu bertema kota kartun di jalur Jogja-Magelang yang menghadirkan kubah Ibarbo Aviary berisi ratusan spesies burung, mini zoo interaktif, dan wahana Fun Town.",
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
                category = "Rekreasi Keluarga"
            ),
            Place(
                id = "place_prambanan",
                name = "Candi Prambanan",
                location = "Jl. Raya Solo - Yogyakarta No. 16, Bokoharjo, Prambanan, Sleman",
                city = "Yogyakarta",
                rating = 0.0,
                reviewCount = 0,
                imageResId = R.drawable.img_city_yogyakarta,
                description = "Kompleks candi Hindu terbesar di Indonesia sekaligus Warisan Dunia UNESCO dari abad ke-9 dengan menara utama Candi Siwa setinggi 47 meter, relief epik Ramayana, dan panorama senja yang megah.",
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
                category = "Budaya & Sejarah"
            ),
            Place(
                id = "place_lawang_sewu",
                name = "Lawang Sewu",
                location = "Jl. Pemuda No. 160, Sekayu, Kec. Semarang Tengah, Kota Semarang",
                city = "Semarang",
                rating = 0.0,
                reviewCount = 0,
                imageResId = R.drawable.img_place_kota_lama,
                description = "Gedung bersejarah peninggalan Nederlandsch-Indische Spoorweg Maatschappij tahun 1904 yang memukau dengan deretan pintu lengkung simetris, kaca patri artistik, dan museum sejarah perkeretaapian Indonesia.",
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
                category = "Budaya & Sejarah"
            ),
            Place(
                id = "place_sam_poo_kong",
                name = "Klenteng Sam Poo Kong",
                location = "Jl. Simongan No. 129, Bongsari, Kec. Semarang Barat, Kota Semarang",
                city = "Semarang",
                rating = 0.0,
                reviewCount = 0,
                imageResId = R.drawable.img_place_kota_lama,
                description = "Kompleks klenteng bersejarah bernuansa arsitektur Tionghoa dan Jawa peninggalan persinggahan Laksamana Cheng Ho di Semarang, dihiasi atap pagoda merah megah, relief batu, dan halaman luas yang fotogenik.",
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
                category = "Budaya & Sejarah"
            )
        )
    )

    override fun getCityDestinations(): Flow<List<CityDestination>> = flowOf(cities)

    override fun getPopularPlaces(): Flow<List<Place>> = allPlaces.map { list ->
        list.filter { it.isPopular }
    }

    override fun getCategories(): Flow<List<CategoryItem>> = flowOf(categories)

    override fun getPlaces(): Flow<List<Place>> = allPlaces.asStateFlow()

    override fun getPlaceById(id: String): Flow<Place?> = allPlaces.map { list ->
        list.find { it.id == id }
    }

    override fun getCachedCityDestinations(): List<CityDestination> = cities

    override fun getCachedCategories(): List<CategoryItem> = categories

    override fun getCachedPlaces(): List<Place> = allPlaces.value

    override fun searchPlaces(
        query: String,
        cityId: String?,
        categoryId: String?
    ): Flow<List<Place>> = allPlaces.map { list ->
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
}
