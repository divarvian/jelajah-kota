package com.arvian.jelajahkota.core.data.supabase.repository

import com.arvian.jelajahkota.core.common.dispatcher.DefaultDispatcherProvider
import com.arvian.jelajahkota.core.common.dispatcher.DispatcherProvider
import com.arvian.jelajahkota.core.data.repository.PlacesRepositoryImpl
import com.arvian.jelajahkota.core.data.supabase.ImageUploadValidator
import com.arvian.jelajahkota.core.data.supabase.SupabaseErrorMapper
import com.arvian.jelajahkota.core.data.supabase.dto.CategoryDto
import com.arvian.jelajahkota.core.data.supabase.dto.CityDto
import com.arvian.jelajahkota.core.data.supabase.dto.PlaceDto
import com.arvian.jelajahkota.core.data.supabase.dto.PlaceInsertDto
import com.arvian.jelajahkota.core.data.supabase.dto.PlacePhotoInsertDto
import com.arvian.jelajahkota.core.data.supabase.dto.PlacePublishedUpdateDto
import com.arvian.jelajahkota.core.data.supabase.dto.PlaceUpdateDto
import com.arvian.jelajahkota.core.data.supabase.dto.SupabaseMappers.extractStoragePathFromPublicUrl
import com.arvian.jelajahkota.core.data.supabase.dto.SupabaseMappers.toDomain
import com.arvian.jelajahkota.core.domain.model.CategoryItem
import com.arvian.jelajahkota.core.domain.model.CityDestination
import com.arvian.jelajahkota.core.domain.model.MAX_OFFICIAL_PLACE_PHOTOS
import com.arvian.jelajahkota.core.domain.model.Place
import com.arvian.jelajahkota.core.domain.model.PlaceHasRelationsException
import com.arvian.jelajahkota.core.domain.model.PlacePhotoSubmission
import com.arvian.jelajahkota.core.domain.model.PlaceUpsertInput
import com.arvian.jelajahkota.core.domain.repository.PlacesRepository
import com.arvian.jelajahkota.core.domain.validation.PlaceValidator
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.storage.storage
import io.ktor.http.ContentType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * Supabase PostgREST-backed [PlacesRepository] using full 3NF embedded joins
 * (`city:cities(name)`, `category:categories(name)`, `place_photos(image_url, sort_order)`).
 * Public discovery flows filter strictly to `isPublished = true`, while admin management
 * exposes drafts via [getAllPlacesForAdmin] (enforced server-side by `public.user_roles` RLS).
 */
class SupabasePlacesRepositoryImpl(
    private val client: SupabaseClient,
    private val authRepository: SupabaseAuthRepositoryImpl? = null,
    private val fallbackLocal: PlacesRepositoryImpl = PlacesRepositoryImpl(),
    dispatchers: DispatcherProvider = DefaultDispatcherProvider()
) : PlacesRepository {

    private val scope = CoroutineScope(SupervisorJob() + dispatchers.io)
    private val citiesState = MutableStateFlow(fallbackLocal.getCachedCityDestinations())
    private val categoriesState = MutableStateFlow(fallbackLocal.getCachedCategories())
    private val allPlacesState = MutableStateFlow(fallbackLocal.getCachedPlaces())
    private val initialSyncCompleted = MutableStateFlow(false)

    init {
        scope.launch {
            refreshFromRemote()
        }
        if (authRepository != null) {
            scope.launch {
                authRepository.getCurrentUser()
                    .map { user -> user?.id to (user?.isAdmin == true) }
                    .distinctUntilChanged()
                    .collect { (_, isAdmin) ->
                        if (!isAdmin) {
                            // Drop any cached unpublished drafts immediately when admin signs out
                            allPlacesState.update { list -> list.filter { it.isPublished } }
                        } else {
                            refreshFromRemote()
                        }
                    }
            }
        }
    }

    suspend fun refreshFromRemote(): Result<Unit> {
        return try {
            coroutineScope {
                val citiesDeferred = async {
                    client.from("cities")
                        .select { order("sort_order", Order.ASCENDING) }
                        .decodeList<CityDto>()
                        .map { it.toDomain() }
                }
                val categoriesDeferred = async {
                    client.from("categories")
                        .select { order("sort_order", Order.ASCENDING) }
                        .decodeList<CategoryDto>()
                        .map { it.toDomain() }
                }
                val placesDeferred = async {
                    client.from("places")
                        .select(columns = PLACE_SELECT_COLUMNS) {
                            order("is_popular", Order.DESCENDING)
                            order("name", Order.ASCENDING)
                        }
                        .decodeList<PlaceDto>()
                }

                val remoteCities = citiesDeferred.await()
                val remoteCategories = categoriesDeferred.await()
                val remotePlaceDtos = placesDeferred.await()

                if (remoteCities.isNotEmpty()) {
                    citiesState.value = remoteCities
                }
                if (remoteCategories.isNotEmpty()) {
                    categoriesState.value = remoteCategories
                }

                val cityNames = citiesState.value.associate { it.id to it.name }
                val categoryNames = categoriesState.value.associate { it.id to it.name }

                val mappedPlaces = remotePlaceDtos.map { dto ->
                    dto.toDomain(cityNameById = cityNames, categoryNameById = categoryNames)
                }
                if (mappedPlaces.isNotEmpty()) {
                    allPlacesState.value = mappedPlaces
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(
                IllegalStateException(
                    SupabaseErrorMapper.toUserMessage(e, "Gagal memuat pembaruan katalog destinasi.")
                )
            )
        } finally {
            initialSyncCompleted.value = true
        }
    }

    override suspend fun refresh(): Result<Unit> = refreshFromRemote()

    override fun hasCompletedInitialSync(): Flow<Boolean> = initialSyncCompleted.asStateFlow()

    override fun getCityDestinations(): Flow<List<CityDestination>> =
        combine(citiesState, allPlacesState) { cities, places ->
            val published = places.filter { it.isPublished }
            if (published.isEmpty()) {
                cities
            } else {
                val activeCityNames = published.map { it.city.lowercase() }.toSet()
                val nonEmpty = cities.filter { it.name.lowercase() in activeCityNames }
                nonEmpty.ifEmpty { cities }
            }
        }

    override fun getPopularPlaces(): Flow<List<Place>> = allPlacesState.map { list ->
        list.filter { it.isPublished && it.isPopular }
    }

    override fun getCategories(): Flow<List<CategoryItem>> = categoriesState.asStateFlow()

    override fun getPlaces(): Flow<List<Place>> = allPlacesState.map { list ->
        list.filter { it.isPublished }
    }

    override fun getAllPlacesForAdmin(): Flow<List<Place>> = allPlacesState.asStateFlow()

    override fun getPlaceById(id: String): Flow<Place?> = allPlacesState.map { list ->
        list.find { it.id == id }
    }

    override fun getCachedCityDestinations(): List<CityDestination> {
        val published = allPlacesState.value.filter { it.isPublished }
        val cities = citiesState.value
        if (published.isEmpty()) return cities
        val activeCityNames = published.map { it.city.lowercase() }.toSet()
        return cities.filter { it.name.lowercase() in activeCityNames }.ifEmpty { cities }
    }

    override fun getCachedCategories(): List<CategoryItem> = categoriesState.value

    override fun getCachedPlaces(): List<Place> = allPlacesState.value.filter { it.isPublished }

    override fun getCachedPlaceById(id: String): Place? = allPlacesState.value.find { it.id == id }

    override fun searchPlaces(
        query: String,
        cityId: String?,
        categoryId: String?
    ): Flow<List<Place>> = allPlacesState.map { list ->
        val cities = citiesState.value
        val categories = categoriesState.value
        val resolvedCityName = cityId?.let { id ->
            cities.find { it.id.equals(id, ignoreCase = true) || it.name.equals(id, ignoreCase = true) }?.name ?: id
        }
        val resolvedCategoryName = categoryId?.let { id ->
            categories.find { it.id.equals(id, ignoreCase = true) || it.name.equals(id, ignoreCase = true) }?.name ?: id
        }

        list.filter { place ->
            if (!place.isPublished) return@filter false
            val matchesQuery = query.isBlank() ||
                place.name.contains(query, ignoreCase = true) ||
                place.location.contains(query, ignoreCase = true) ||
                place.district.contains(query, ignoreCase = true) ||
                place.city.contains(query, ignoreCase = true) ||
                place.category.contains(query, ignoreCase = true) ||
                place.description.contains(query, ignoreCase = true) ||
                place.facilities.any { it.contains(query, ignoreCase = true) }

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
        val activeUser = requireAdminUser().getOrElse { return Result.failure(it) }
        val placeId = input.id?.takeIf { it.isNotBlank() }
            ?: PlaceValidator.generateSlugId(input.name, UUID.randomUUID().toString().take(6))

        val uploadedPaths = mutableListOf<String>()
        val resolvedUrls = if (photos.isNotEmpty()) {
            uploadOrderedPhotos(placeId, photos.take(MAX_OFFICIAL_PLACE_PHOTOS), uploadedPaths)
                .getOrElse { error ->
                    rollbackUploadedPaths(uploadedPaths)
                    return Result.failure(error)
                }
        } else {
            listOfNotNull(input.imageUrl?.trim()?.takeIf { it.isNotBlank() })
        }
        val resolvedCoverUrl = resolvedUrls.firstOrNull()

        val durationLabel = Place.formatDurationRange(input.minDurationMinutes, input.maxDurationMinutes, "1-2 Jam")
        val payload = PlaceInsertDto(
            id = placeId,
            cityId = input.cityId,
            categoryId = input.categoryId,
            name = input.name,
            location = input.location,
            district = input.district,
            description = input.description,
            facilities = input.facilities,
            duration = durationLabel,
            minDurationMinutes = input.minDurationMinutes,
            maxDurationMinutes = input.maxDurationMinutes,
            ticketPrice = input.ticketPrice,
            ticketPriceAmount = input.ticketPriceAmount,
            openingHours = input.openingHours,
            operationalDays = input.operationalDays,
            imageUrl = resolvedCoverUrl,
            latitude = input.latitude,
            longitude = input.longitude,
            createdBy = activeUser.id,
            isPopular = input.isPopular,
            isPublished = input.isPublished
        )

        return try {
            val dto = client.from("places")
                .insert(payload) { select(columns = PLACE_SELECT_COLUMNS) }
                .decodeSingle<PlaceDto>()

            if (resolvedUrls.isNotEmpty()) {
                val photoRows = resolvedUrls.mapIndexed { index, url ->
                    PlacePhotoInsertDto(placeId = placeId, imageUrl = url, sortOrder = index)
                }
                client.from("place_photos").insert(photoRows)
            }

            val saved = mapPlaceWithLookups(dto).copy(
                imageUrl = resolvedCoverUrl,
                galleryImageUrls = resolvedUrls,
                galleryImageResIds = if (resolvedUrls.isNotEmpty()) emptyList() else fallbackGallery(placeId)
            )
            upsertCachedPlace(saved)
            Result.success(saved)
        } catch (e: CancellationException) {
            rollbackUploadedPaths(uploadedPaths)
            throw e
        } catch (e: Throwable) {
            rollbackUploadedPaths(uploadedPaths)
            Result.failure(
                IllegalStateException(
                    SupabaseErrorMapper.toUserMessage(e, "Gagal menambahkan tempat baru.")
                )
            )
        }
    }

    override suspend fun updatePlace(
        input: PlaceUpsertInput,
        photos: List<PlacePhotoSubmission>?
    ): Result<Place> {
        requireAdminUser().getOrElse { return Result.failure(it) }
        val placeId = input.id?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalArgumentException("ID tempat tidak valid."))
        val existingPlace = allPlacesState.value.find { it.id == placeId }
        val previousUrls = buildList {
            existingPlace?.imageUrl?.takeIf { it.isNotBlank() }?.let(::add)
            existingPlace?.galleryImageUrls.orEmpty().filter { it.isNotBlank() }.forEach(::add)
        }.distinct()

        val uploadedPaths = mutableListOf<String>()
        val finalUrls = if (photos != null) {
            uploadOrderedPhotos(placeId, photos.take(MAX_OFFICIAL_PLACE_PHOTOS), uploadedPaths)
                .getOrElse { error ->
                    rollbackUploadedPaths(uploadedPaths)
                    return Result.failure(error)
                }
        } else {
            previousUrls.ifEmpty { listOfNotNull(input.imageUrl?.trim()?.takeIf { it.isNotBlank() }) }
        }
        val resolvedCoverUrl = finalUrls.firstOrNull()

        val durationLabel = Place.formatDurationRange(input.minDurationMinutes, input.maxDurationMinutes, "1-2 Jam")
        val payload = PlaceUpdateDto(
            cityId = input.cityId,
            categoryId = input.categoryId,
            name = input.name,
            location = input.location,
            district = input.district,
            description = input.description,
            facilities = input.facilities,
            duration = durationLabel,
            minDurationMinutes = input.minDurationMinutes,
            maxDurationMinutes = input.maxDurationMinutes,
            ticketPrice = input.ticketPrice,
            ticketPriceAmount = input.ticketPriceAmount,
            openingHours = input.openingHours,
            operationalDays = input.operationalDays,
            imageUrl = resolvedCoverUrl,
            latitude = input.latitude,
            longitude = input.longitude,
            isPopular = input.isPopular,
            isPublished = input.isPublished
        )

        return try {
            val dto = client.from("places")
                .update(payload) {
                    select(columns = PLACE_SELECT_COLUMNS)
                    filter { eq("id", placeId) }
                }
                .decodeSingle<PlaceDto>()

            if (photos != null && finalUrls != previousUrls) {
                replacePlacePhotos(placeId = placeId, newUrls = finalUrls, fallbackUrls = previousUrls)
                val removedCustomPaths = (previousUrls - finalUrls.toSet())
                    .mapNotNull { extractStoragePathFromPublicUrl(it, CATALOG_BUCKET) }
                    .filter { it.startsWith("places/$placeId/") && it !in uploadedPaths }
                if (removedCustomPaths.isNotEmpty()) {
                    runCatching { client.storage.from(CATALOG_BUCKET).delete(removedCustomPaths) }
                }
            }

            val saved = mapPlaceWithLookups(dto).let { mapped ->
                if (photos != null) {
                    mapped.copy(
                        imageUrl = resolvedCoverUrl,
                        galleryImageUrls = finalUrls,
                        galleryImageResIds = if (finalUrls.isNotEmpty()) emptyList() else fallbackGallery(placeId)
                    )
                } else {
                    mapped
                }
            }
            upsertCachedPlace(saved)
            Result.success(saved)
        } catch (e: CancellationException) {
            rollbackUploadedPaths(uploadedPaths)
            throw e
        } catch (e: Throwable) {
            rollbackUploadedPaths(uploadedPaths)
            Result.failure(
                IllegalStateException(
                    SupabaseErrorMapper.toUserMessage(e, "Gagal memperbarui informasi tempat.")
                )
            )
        }
    }

    override suspend fun setPlacePublished(placeId: String, isPublished: Boolean): Result<Place> {
        requireAdminUser().getOrElse { return Result.failure(it) }
        return try {
            val dto = client.from("places")
                .update(PlacePublishedUpdateDto(isPublished = isPublished)) {
                    select(columns = PLACE_SELECT_COLUMNS)
                    filter { eq("id", placeId) }
                }
                .decodeSingle<PlaceDto>()
            val saved = mapPlaceWithLookups(dto)
            upsertCachedPlace(saved)
            Result.success(saved)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(
                IllegalStateException(
                    SupabaseErrorMapper.toUserMessage(e, "Gagal mengubah status publikasi tempat.")
                )
            )
        }
    }

    override suspend fun deletePlace(placeId: String): Result<Unit> {
        requireAdminUser().getOrElse { return Result.failure(it) }
        val existingPlace = allPlacesState.value.find { it.id == placeId }
        val customPaths = buildList {
            existingPlace?.imageUrl?.let(::add)
            existingPlace?.galleryImageUrls.orEmpty().forEach(::add)
        }
            .distinct()
            .mapNotNull { extractStoragePathFromPublicUrl(it, CATALOG_BUCKET) }
            .filter { it.startsWith("places/$placeId/") }
        return try {
            client.from("places").delete {
                filter { eq("id", placeId) }
            }
            if (customPaths.isNotEmpty()) {
                runCatching { client.storage.from(CATALOG_BUCKET).delete(customPaths) }
            }
            allPlacesState.update { list -> list.filterNot { it.id == placeId } }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            val raw = e.message.orEmpty()
            if (raw.contains("23503") || raw.contains("foreign key constraint", ignoreCase = true) || raw.contains("violates foreign key", ignoreCase = true)) {
                Result.failure(PlaceHasRelationsException())
            } else {
                Result.failure(
                    IllegalStateException(
                        SupabaseErrorMapper.toUserMessage(e, "Gagal menghapus tempat.")
                    )
                )
            }
        }
    }

    private fun requireAdminUser() = when (val user = authRepository?.currentUserOrNull()) {
        null -> Result.failure(IllegalStateException("Silakan masuk terlebih dahulu."))
        else -> if (user.isAdmin) {
            Result.success(user)
        } else {
            Result.failure(IllegalAccessException("Hanya pengelola (admin) yang dapat mengubah katalog tempat."))
        }
    }

    private suspend fun uploadCoverToStorage(
        placeId: String,
        bytes: ByteArray,
        declaredMimeType: String?
    ): Result<Pair<String, String>> {
        val validated = ImageUploadValidator.validate(
            bytes = bytes,
            declaredMimeType = declaredMimeType,
            maxBytes = ImageUploadValidator.MAX_GALLERY_BYTES
        ).getOrElse { return Result.failure(it) }
        val path = "places/$placeId/${UUID.randomUUID()}.${validated.extension}"
        return try {
            val bucket = client.storage.from(CATALOG_BUCKET)
            bucket.upload(path = path, data = validated.bytes) {
                upsert = false
                contentType = ContentType.parse(validated.mimeType)
            }
            Result.success(path to bucket.publicUrl(path))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(
                IllegalStateException(
                    SupabaseErrorMapper.toUserMessage(e, "Gagal mengunggah foto sampul ke penyimpanan.")
                )
            )
        }
    }

    private suspend fun uploadOrderedPhotos(
        placeId: String,
        submissions: List<PlacePhotoSubmission>,
        uploadedPathsOut: MutableList<String>
    ): Result<List<String>> {
        val urls = mutableListOf<String>()
        for (item in submissions) {
            when (item) {
                is PlacePhotoSubmission.Existing -> {
                    val clean = item.imageUrl.trim()
                    if (clean.isNotBlank()) urls += clean
                }
                is PlacePhotoSubmission.NewUpload -> {
                    val (path, url) = uploadCoverToStorage(placeId, item.bytes, item.mimeType)
                        .getOrElse { return Result.failure(it) }
                    uploadedPathsOut += path
                    urls += url
                }
            }
        }
        return Result.success(urls.distinct())
    }

    private suspend fun replacePlacePhotos(
        placeId: String,
        newUrls: List<String>,
        fallbackUrls: List<String>
    ) {
        client.from("place_photos").delete {
            filter { eq("place_id", placeId) }
        }
        if (newUrls.isEmpty()) return
        try {
            val rows = newUrls.mapIndexed { index, url ->
                PlacePhotoInsertDto(placeId = placeId, imageUrl = url, sortOrder = index)
            }
            client.from("place_photos").insert(rows)
        } catch (e: Throwable) {
            if (fallbackUrls.isNotEmpty()) {
                withContext(NonCancellable) {
                    runCatching {
                        val restore = fallbackUrls.mapIndexed { index, url ->
                            PlacePhotoInsertDto(placeId = placeId, imageUrl = url, sortOrder = index)
                        }
                        client.from("place_photos").insert(restore)
                    }
                }
            }
            throw e
        }
    }

    private suspend fun rollbackUploadedPaths(paths: List<String>) {
        if (paths.isEmpty()) return
        withContext(NonCancellable) {
            runCatching { client.storage.from(CATALOG_BUCKET).delete(paths) }
        }
    }

    private fun fallbackGallery(placeId: String): List<Int> =
        com.arvian.jelajahkota.core.data.supabase.dto.SupabaseMappers.fallbackGalleryForPlace(placeId)

    private fun mapPlaceWithLookups(dto: PlaceDto): Place {
        val cityNames = citiesState.value.associate { it.id to it.name }
        val categoryNames = categoriesState.value.associate { it.id to it.name }
        return dto.toDomain(cityNameById = cityNames, categoryNameById = categoryNames)
    }

    private fun upsertCachedPlace(saved: Place) {
        allPlacesState.update { current ->
            (listOf(saved) + current.filterNot { it.id == saved.id })
                .sortedWith(compareByDescending<Place> { it.isPopular }.thenBy { it.name.lowercase() })
        }
    }

    companion object {
        private const val CATALOG_BUCKET = "catalog-media"
        internal val PLACE_SELECT_COLUMNS = Columns.raw(
            "*, city:cities(name), category:categories(name), place_photos(image_url, sort_order)"
        )
    }
}
