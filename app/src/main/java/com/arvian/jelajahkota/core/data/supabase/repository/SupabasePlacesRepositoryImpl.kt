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
import com.arvian.jelajahkota.core.domain.model.Place
import com.arvian.jelajahkota.core.domain.model.PlaceHasRelationsException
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
        coverImageBytes: ByteArray?,
        coverMimeType: String?
    ): Result<Place> {
        val activeUser = requireAdminUser().getOrElse { return Result.failure(it) }
        val placeId = input.id?.takeIf { it.isNotBlank() }
            ?: PlaceValidator.generateSlugId(input.name, UUID.randomUUID().toString().take(6))

        var uploadedPath: String? = null
        val resolvedImageUrl = if (coverImageBytes != null) {
            val (path, url) = uploadCoverToStorage(placeId, coverImageBytes, coverMimeType)
                .getOrElse { return Result.failure(it) }
            uploadedPath = path
            url
        } else {
            input.imageUrl
        }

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
            imageUrl = resolvedImageUrl,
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

            if (!resolvedImageUrl.isNullOrBlank()) {
                runCatching {
                    client.from("place_photos").insert(
                        PlacePhotoInsertDto(placeId = placeId, imageUrl = resolvedImageUrl, sortOrder = 0)
                    )
                }
            }

            val saved = mapPlaceWithLookups(dto).let { mapped ->
                if (mapped.galleryImageUrls.isEmpty() && !resolvedImageUrl.isNullOrBlank()) {
                    mapped.copy(galleryImageUrls = listOf(resolvedImageUrl), galleryImageResIds = emptyList())
                } else {
                    mapped
                }
            }
            upsertCachedPlace(saved)
            Result.success(saved)
        } catch (e: CancellationException) {
            rollbackUploadedCover(uploadedPath)
            throw e
        } catch (e: Throwable) {
            rollbackUploadedCover(uploadedPath)
            Result.failure(
                IllegalStateException(
                    SupabaseErrorMapper.toUserMessage(e, "Gagal menambahkan tempat baru.")
                )
            )
        }
    }

    override suspend fun updatePlace(
        input: PlaceUpsertInput,
        coverImageBytes: ByteArray?,
        coverMimeType: String?
    ): Result<Place> {
        requireAdminUser().getOrElse { return Result.failure(it) }
        val placeId = input.id?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalArgumentException("ID tempat tidak valid."))
        val previousImageUrl = allPlacesState.value.find { it.id == placeId }?.imageUrl

        var uploadedPath: String? = null
        val resolvedImageUrl = if (coverImageBytes != null) {
            val (path, url) = uploadCoverToStorage(placeId, coverImageBytes, coverMimeType)
                .getOrElse { return Result.failure(it) }
            uploadedPath = path
            url
        } else {
            input.imageUrl
        }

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
            imageUrl = resolvedImageUrl,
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

            if (uploadedPath != null && !resolvedImageUrl.isNullOrBlank()) {
                runCatching {
                    if (!previousImageUrl.isNullOrBlank()) {
                        client.from("place_photos").delete {
                            filter {
                                eq("place_id", placeId)
                                eq("image_url", previousImageUrl)
                            }
                        }
                    }
                    client.from("place_photos").insert(
                        PlacePhotoInsertDto(placeId = placeId, imageUrl = resolvedImageUrl, sortOrder = 0)
                    )
                }
                val oldCustomPath = extractStoragePathFromPublicUrl(previousImageUrl, CATALOG_BUCKET)
                if (oldCustomPath != null && oldCustomPath.startsWith("places/$placeId/") && oldCustomPath != uploadedPath) {
                    runCatching { client.storage.from(CATALOG_BUCKET).delete(oldCustomPath) }
                }
            }

            val saved = mapPlaceWithLookups(dto)
            upsertCachedPlace(saved)
            Result.success(saved)
        } catch (e: CancellationException) {
            rollbackUploadedCover(uploadedPath)
            throw e
        } catch (e: Throwable) {
            rollbackUploadedCover(uploadedPath)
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
        val existingCover = allPlacesState.value.find { it.id == placeId }?.imageUrl
        return try {
            client.from("places").delete {
                filter { eq("id", placeId) }
            }
            val customPath = extractStoragePathFromPublicUrl(existingCover, CATALOG_BUCKET)
            if (customPath != null && customPath.startsWith("places/$placeId/")) {
                runCatching { client.storage.from(CATALOG_BUCKET).delete(customPath) }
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

    private suspend fun rollbackUploadedCover(path: String?) {
        if (path.isNullOrBlank()) return
        withContext(NonCancellable) {
            runCatching { client.storage.from(CATALOG_BUCKET).delete(path) }
        }
    }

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
