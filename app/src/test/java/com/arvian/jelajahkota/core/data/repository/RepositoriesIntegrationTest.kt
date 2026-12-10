package com.arvian.jelajahkota.core.data.repository

import com.arvian.jelajahkota.core.domain.model.PlaceUpsertInput
import com.arvian.jelajahkota.core.domain.model.Review
import com.arvian.jelajahkota.core.domain.model.ReviewReportReason
import com.arvian.jelajahkota.core.domain.model.SignUpOutcome
import com.arvian.jelajahkota.core.domain.model.User
import com.arvian.jelajahkota.core.domain.model.VisitPlanStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class RepositoriesIntegrationTest {

    @Test
    fun `placesRepository searchPlaces handles jakarta and semarang accurately`() = runTest {
        val repo = PlacesRepositoryImpl()

        val jakartaResults = repo.searchPlaces(query = "", cityId = "jkt", categoryId = null).first()
        assertEquals(0, jakartaResults.size)

        val semarangResults = repo.searchPlaces(query = "", cityId = "semarang", categoryId = null).first()
        assertEquals(3, semarangResults.size)
        assertEquals(
            setOf("place_kota_lama", "place_lawang_sewu", "place_sam_poo_kong"),
            semarangResults.map { it.id }.toSet()
        )

        val malangHeritage = repo.searchPlaces(query = "", cityId = "malang", categoryId = "cat_heritage").first()
        assertEquals(2, malangHeritage.size)
        assertEquals(
            setOf("place_kayutangan", "place_museum_brawijaya"),
            malangHeritage.map { it.id }.toSet()
        )

        val malangAll = repo.searchPlaces(query = "", cityId = "malang", categoryId = null).first()
        assertEquals(10, malangAll.size)
        assertTrue(malangAll.all { it.district.isNotBlank() && it.facilities.isNotEmpty() })

        assertEquals(9, repo.getCategories().first().size)
        assertEquals(26, repo.getPlaces().first().size)

        // Admin CRUD lifecycle (create, unpublish hides from public flow, update, delete)
        val created = repo.createPlace(
            PlaceUpsertInput(
                cityId = "malang",
                categoryId = "cat_cafe",
                name = "Kopi Demo Malang",
                location = "Jl. Ijen No. 99, Kota Malang",
                district = "Kec. Klojen",
                description = "Kafe uji coba katalog.",
                facilities = listOf("Wi-Fi", "Stop Kontak")
            )
        ).getOrThrow()
        assertEquals(27, repo.getPlaces().first().size)

        repo.setPlacePublished(created.id, false).getOrThrow()
        assertEquals(26, repo.getPlaces().first().size)
        assertEquals(27, repo.getAllPlacesForAdmin().first().size)

        val renamed = repo.updatePlace(
            PlaceUpsertInput(
                id = created.id,
                cityId = "malang",
                categoryId = "cat_cafe",
                name = "Kopi Demo Updated",
                location = "Jl. Ijen No. 99, Kota Malang",
                district = "Kec. Klojen",
                description = "Deskripsi baru.",
                isPublished = true
            )
        ).getOrThrow()
        assertEquals("Kopi Demo Updated", renamed.name)
        assertEquals(27, repo.getPlaces().first().size)

        assertTrue(repo.deletePlace(created.id).isSuccess)
        assertEquals(26, repo.getAllPlacesForAdmin().first().size)
    }

    @Test
    fun `plansRepository seed plan matches place and supports updatePlan`() = runTest {
        val placesRepo = PlacesRepositoryImpl()
        val plansRepo = PlansRepositoryImpl()

        val firstPlan = plansRepo.getPlans().first().first()
        val linkedPlace = placesRepo.getPlaceById(firstPlan.placeId).first()

        assertNotNull(linkedPlace)
        assertEquals(linkedPlace?.name, firstPlan.placeName)
        assertEquals(linkedPlace?.imageResId, firstPlan.imageResId)

        val newStart = LocalDate.now().plusDays(10)
        val newEnd = newStart.plusDays(4)
        val updated = plansRepo.updatePlan(
            planId = firstPlan.id,
            startEpochDay = newStart.toEpochDay(),
            endEpochDay = newEnd.toEpochDay(),
            visitorCount = 5,
            notes = "Rombongan keluarga"
        ).getOrThrow()
        assertEquals(5, updated.durationDays)
        assertEquals(5, updated.visitorCount)
        assertEquals("Rombongan keluarga", updated.notes)

        val visited = plansRepo.updatePlanStatus(firstPlan.id, VisitPlanStatus.VISITED).getOrThrow()
        assertEquals(VisitPlanStatus.VISITED, visited.status)
        val cancelled = plansRepo.updatePlanStatus(firstPlan.id, VisitPlanStatus.CANCELLED).getOrThrow()
        assertEquals(VisitPlanStatus.CANCELLED, cancelled.status)
    }

    @Test
    fun `reviewsRepository enforces 1 user per place min length live author sync helpful and report`() = runTest {
        val guestSession = UserSessionStore()
        val guestRepo = ReviewsRepositoryImpl(guestSession)
        val bromoSeed = guestRepo.getReviewsForPlace("place_bromo").first().first()
        assertTrue(guestRepo.toggleHelpful(bromoSeed.id).isFailure)
        assertTrue(guestRepo.reportReview(bromoSeed.id, ReviewReportReason.SPAM, "Iklan").isFailure)

        val session = UserSessionStore(
            initialUser = User(id = "user_tester", fullName = "Tester", email = "tester@jelajahkota.id")
        )
        val repo = ReviewsRepositoryImpl(session)

        // Rejects too-short review (< 5 chars)
        val tooShort = repo.submitReview(
            Review(
                id = "rev_short",
                placeId = "place_bromo",
                userId = "user_tester",
                authorName = "Tester",
                rating = 4.0,
                date = "Baru saja",
                content = "Ok"
            )
        )
        assertTrue(tooShort.isFailure)

        val bromoBefore = repo.getReviewsForPlace("place_bromo").first()
        val result = repo.submitReview(
            Review(
                id = "rev_new",
                placeId = "place_bromo",
                userId = "user_tester",
                authorName = "Tester",
                rating = 4.0,
                date = "Baru saja",
                content = "Pemandangan sunrise sangat indah."
            )
        )
        assertTrue(result.isSuccess)

        // Rejects second review by same user on same place
        val duplicate = repo.submitReview(
            Review(
                id = "rev_dup",
                placeId = "place_bromo",
                userId = "user_tester",
                authorName = "Tester",
                rating = 5.0,
                date = "Baru saja",
                content = "Mau spam ulasan kedua!"
            )
        )
        assertTrue(duplicate.isFailure)

        // Live author profile sync updates existing review name & avatar immediately
        repo.syncAuthorProfile("user_tester", "Tester Renamed", "https://cdn.example.com/new.jpg")
        val synced = repo.getReviewsByUser("user_tester").first().first()
        assertEquals("Tester Renamed", synced.authorName)
        assertEquals("https://cdn.example.com/new.jpg", synced.authorAvatarUrl)

        val bromoAfter = repo.getReviewsForPlace("place_bromo").first()
        val metricsAfter = repo.getReviewMetricsForPlace("place_bromo").first()
        assertEquals(bromoBefore.size + 1, bromoAfter.size)
        assertEquals(bromoAfter.size, metricsAfter.totalReviews)
        assertEquals(4.5, metricsAfter.overallRating, 0.01)

        // Update marks review as edited
        val updated = repo.updateReview("rev_new", 5.0, "Sunrise terbaik di Jawa Timur!").getOrThrow()
        assertTrue(updated.isEdited)
        assertEquals("Sunrise terbaik di Jawa Timur!", repo.getReviewsByUser("user_tester").first().first().content)

        // Helpful toggle & report on another user's review
        val otherReview = bromoBefore.first()
        val helpfulOn = repo.toggleHelpful(otherReview.id).getOrThrow()
        assertTrue(helpfulOn)
        assertEquals(
            otherReview.helpfulCount + 1,
            repo.getReviewsForPlace("place_bromo").first().first { it.id == otherReview.id }.helpfulCount
        )
        assertTrue(repo.reportReview(otherReview.id, ReviewReportReason.SPAM, "Iklan").isSuccess)
        assertTrue(repo.reportReview(otherReview.id, ReviewReportReason.SPAM, "Duplikat").isFailure)

        val deleted = repo.deleteReview("rev_new")
        assertTrue(deleted.isSuccess)
        assertEquals(0, repo.getReviewsByUser("user_tester").first().size)
    }

    @Test
    fun `authRepository and profileRepository support signup outcome avatar remove and deleteAccount`() = runTest {
        val sessionStore = UserSessionStore()
        val authRepo = AuthRepositoryImpl(sessionStore)
        val profileRepo = ProfileRepositoryImpl(sessionStore)

        assertNull(authRepo.getCurrentUser().first())
        assertNull(profileRepo.getProfile().first())

        val signUpOutcome = authRepo.signUp("Rina Wulandari", "rina@jelajahkota.id", "Secret123!").getOrThrow()
        assertTrue(signUpOutcome is SignUpOutcome.SignedIn)
        assertEquals("Rina Wulandari", profileRepo.getProfile().first()?.fullName)

        val updateResult = profileRepo.updateProfile(
            fullName = "Rina Malang",
            phone = "+62 811-2233-4455",
            city = "Kota Batu",
            bio = "Suka wisata alam",
            birthDate = "12/04/1999",
            gender = "Perempuan"
        )
        assertTrue(updateResult.isSuccess)
        assertEquals("Rina Malang", authRepo.getCurrentUser().first()?.fullName)
        assertEquals("+6281122334455", profileRepo.getProfile().first()?.phone)
        assertEquals("1999-04-12", profileRepo.getProfile().first()?.birthDate)
        assertEquals("female", profileRepo.getProfile().first()?.gender)

        profileRepo.updateAvatar("https://cdn.example.com/rina.jpg").getOrThrow()
        assertNotNull(profileRepo.getProfile().first()?.avatarUrl)
        profileRepo.removeAvatar().getOrThrow()
        assertNull(profileRepo.getProfile().first()?.avatarUrl)

        assertTrue(authRepo.changePassword("WrongPass!", "NewSecret123!").isFailure)
        assertTrue(authRepo.changePassword("Secret123!", "NewSecret123!").isSuccess)

        assertTrue(authRepo.verifyOtp("rina@jelajahkota.id", "1234").isFailure)
        assertTrue(authRepo.verifyOtp("rina@jelajahkota.id", "123456").isSuccess)

        assertTrue(authRepo.deleteAccount().isSuccess)
        assertNull(authRepo.getCurrentUser().first())
    }

    @Test
    fun `favoritesRepository toggles favorite id reactively`() = runTest {
        val placesRepo = PlacesRepositoryImpl()
        val favRepo = FavoritesRepositoryImpl(placesRepo)

        assertFalse(favRepo.isFavorite("place_bromo").first())
        assertTrue(favRepo.toggleFavorite("place_bromo").getOrThrow())
        assertTrue(favRepo.isFavorite("place_bromo").first())

        assertFalse(favRepo.toggleFavorite("place_bromo").getOrThrow())
        assertFalse(favRepo.isFavorite("place_bromo").first())
    }
}
