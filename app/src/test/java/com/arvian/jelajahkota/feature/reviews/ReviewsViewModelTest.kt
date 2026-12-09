package com.arvian.jelajahkota.feature.reviews

import com.arvian.jelajahkota.core.domain.model.Review
import com.arvian.jelajahkota.core.domain.model.ReviewMetrics
import com.arvian.jelajahkota.core.domain.model.ReviewReportReason
import com.arvian.jelajahkota.core.domain.model.ReviewSortOption
import com.arvian.jelajahkota.core.domain.model.User
import com.arvian.jelajahkota.core.domain.repository.ProfileRepository
import com.arvian.jelajahkota.core.domain.repository.ReviewsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ReviewsViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var fakeReviewsRepository: FakeReviewsRepository
    private lateinit var viewModel: ReviewsViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeReviewsRepository = FakeReviewsRepository()
        viewModel = ReviewsViewModel(fakeReviewsRepository, FakeProfileRepository(), "place_jodipan")
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `loadReviews loads both reviews and metrics from repository`() = runTest {
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(2, viewModel.uiState.value.reviews.size)
        assertEquals(2, viewModel.uiState.value.metrics.totalReviews)
        assertEquals(4.5, viewModel.uiState.value.metrics.overallRating, 0.01)
    }

    @Test
    fun `searchQuery starFilter and sortOption filter and sort accurately`() = runTest {
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.onSearchQueryChange("bersih")
        assertEquals(1, viewModel.uiState.value.filteredReviews.size)
        assertEquals("Budi", viewModel.uiState.value.filteredReviews.first().authorName)

        viewModel.onSearchQueryChange("")
        viewModel.onStarFilterToggle(4)
        assertEquals(1, viewModel.uiState.value.filteredReviews.size)
        assertEquals("Siti", viewModel.uiState.value.filteredReviews.first().authorName)

        viewModel.clearStarFilter()
        viewModel.onSortOptionSelected(ReviewSortOption.MOST_HELPFUL)
        assertEquals("Siti", viewModel.uiState.value.filteredReviews.first().authorName)
    }

    @Test
    fun `submitReview enforces min length 1-review-per-place pins own review and supports edit delete`() = runTest {
        testDispatcher.scheduler.advanceUntilIdle()

        // 0-star rating rejected (default unset rating requires user selection)
        viewModel.submitReview(0, "Tempatnya sangat nyaman dan asri!")
        assertNotNull(viewModel.uiState.value.dialogErrorMessage)
        assertFalse(viewModel.uiState.value.submitSuccess)

        // Blank & < 5 chars rejected while keeping dialog open (submitSuccess = false)
        viewModel.submitReview(5, "   ")
        assertNotNull(viewModel.uiState.value.dialogErrorMessage)
        assertFalse(viewModel.uiState.value.submitSuccess)

        viewModel.submitReview(5, "Oke")
        assertNotNull(viewModel.uiState.value.dialogErrorMessage)
        assertFalse(viewModel.uiState.value.submitSuccess)

        // Valid submit succeeds and pins own review at top even when sorted by MOST_HELPFUL
        viewModel.onSortOptionSelected(ReviewSortOption.MOST_HELPFUL)
        viewModel.submitReview(5, "Sangat direkomendasikan untuk keluarga!")
        testDispatcher.scheduler.advanceUntilIdle()

        assertTrue(viewModel.uiState.value.submitSuccess)
        assertTrue(viewModel.uiState.value.hasUserReviewed)
        assertEquals(3, viewModel.uiState.value.reviews.size)
        val pinned = viewModel.uiState.value.filteredReviews.first()
        assertEquals("u1", pinned.userId)
        assertEquals("Arvian Diva", pinned.authorName)

        // Second review on same destination is blocked
        viewModel.consumeSubmitSuccess()
        viewModel.submitReview(4, "Coba kirim ulasan kedua!")
        assertFalse(viewModel.uiState.value.submitSuccess)
        assertNotNull(viewModel.uiState.value.dialogErrorMessage)

        // Edit marks as edited and triggers submitSuccess
        viewModel.updateReview(pinned.id, 4, "Diperbarui: sangat nyaman di pagi hari.")
        testDispatcher.scheduler.advanceUntilIdle()
        assertTrue(viewModel.uiState.value.submitSuccess)
        assertEquals(4.0, viewModel.uiState.value.userOwnReview!!.rating, 0.01)
        assertTrue(viewModel.uiState.value.userOwnReview!!.isEdited)

        // Delete removes own review
        viewModel.deleteReview(pinned.id)
        testDispatcher.scheduler.advanceUntilIdle()
        assertFalse(viewModel.uiState.value.hasUserReviewed)
        assertEquals(2, viewModel.uiState.value.reviews.size)
    }

    @Test
    fun `toggleHelpful and reportReview update state cleanly`() = runTest {
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.toggleHelpful("1")
        testDispatcher.scheduler.advanceUntilIdle()
        val voted = viewModel.uiState.value.reviews.first { it.id == "1" }
        assertTrue(voted.isHelpfulByMe)
        assertEquals(3, voted.helpfulCount)

        // OTHER report reason requires >= 5 chars details
        viewModel.reportReview("1", ReviewReportReason.OTHER, "hi")
        assertNotNull(viewModel.uiState.value.dialogErrorMessage)
        assertFalse(viewModel.uiState.value.reportSuccess)

        viewModel.reportReview("1", ReviewReportReason.SPAM, "Promosi berulang")
        testDispatcher.scheduler.advanceUntilIdle()
        assertTrue(viewModel.uiState.value.reportSuccess)
        assertTrue(viewModel.uiState.value.reviews.first { it.id == "1" }.isReportedByMe)
    }

    @Test
    fun `userOwnReview is still detected and pinned when missing from first place page`() = runTest {
        fakeReviewsRepository.placePageExcludesUserOwn = true
        fakeReviewsRepository.submitReview(
            Review(
                id = "own_on_page2",
                placeId = "place_jodipan",
                userId = "u1",
                authorName = "Arvian Diva",
                rating = 5.0,
                date = "10 hari lalu",
                content = "Ulasan lama di halaman kedua."
            )
        )
        val vm = ReviewsViewModel(fakeReviewsRepository, FakeProfileRepository(), "place_jodipan")
        testDispatcher.scheduler.advanceUntilIdle()

        assertTrue(vm.uiState.value.hasUserReviewed)
        assertEquals("own_on_page2", vm.uiState.value.userOwnReview?.id)
        assertEquals("own_on_page2", vm.uiState.value.filteredReviews.first().id)
    }

    private class FakeReviewsRepository : ReviewsRepository {
        var placePageExcludesUserOwn = false
        private val flow = MutableStateFlow(
            listOf(
                Review(
                    id = "1",
                    placeId = "place_jodipan",
                    userId = "other1",
                    authorName = "Budi",
                    rating = 5.0,
                    date = "2 hari lalu",
                    content = "Tempatnya sangat bersih dan nyaman.",
                    helpfulCount = 2,
                    createdAtEpochMs = 2000L
                ),
                Review(
                    id = "2",
                    placeId = "place_jodipan",
                    userId = "other2",
                    authorName = "Siti",
                    rating = 4.0,
                    date = "3 hari lalu",
                    content = "Pemandangan bagus sekali.",
                    helpfulCount = 10,
                    createdAtEpochMs = 1000L
                )
            )
        )

        override fun getReviewsForPlace(placeId: String): Flow<List<Review>> =
            flow.map { list ->
                list.filter {
                    it.placeId == placeId && (!placePageExcludesUserOwn || it.userId != "u1")
                }
            }

        override fun getAllReviews(): Flow<List<Review>> = flow

        override fun getReviewsByUser(userId: String): Flow<List<Review>> =
            flow.map { list -> list.filter { it.userId == userId } }

        override fun getReviewMetricsForPlace(placeId: String): Flow<ReviewMetrics> =
            getReviewsForPlace(placeId).map { list ->
                ReviewMetrics.fromReviews(list)
            }

        override suspend fun submitReview(review: Review): Result<Review> {
            flow.value = listOf(review) + flow.value
            return Result.success(review)
        }

        override suspend fun updateReview(reviewId: String, rating: Double, content: String): Result<Review> {
            var updated: Review? = null
            flow.value = flow.value.map { existing ->
                if (existing.id == reviewId) {
                    existing.copy(rating = rating, content = content, isEdited = true).also { updated = it }
                } else existing
            }
            return updated?.let { Result.success(it) } ?: Result.failure(NoSuchElementException())
        }

        override suspend fun deleteReview(reviewId: String): Result<Unit> {
            flow.value = flow.value.filterNot { it.id == reviewId }
            return Result.success(Unit)
        }

        override suspend fun toggleHelpful(reviewId: String): Result<Boolean> {
            var result = false
            flow.value = flow.value.map { existing ->
                if (existing.id == reviewId) {
                    result = !existing.isHelpfulByMe
                    existing.copy(
                        isHelpfulByMe = result,
                        helpfulCount = existing.helpfulCount + if (result) 1 else -1
                    )
                } else existing
            }
            return Result.success(result)
        }

        override suspend fun reportReview(
            reviewId: String,
            reason: ReviewReportReason,
            details: String
        ): Result<Unit> {
            flow.value = flow.value.map { existing ->
                if (existing.id == reviewId) existing.copy(isReportedByMe = true) else existing
            }
            return Result.success(Unit)
        }
    }

    private class FakeProfileRepository : ProfileRepository {
        private val user = User(id = "u1", fullName = "Arvian Diva", email = "arvian@jelajahkota.id")
        override fun getProfile(): Flow<User?> = flowOf(user)
        override suspend fun updateProfile(
            fullName: String,
            phone: String,
            city: String,
            bio: String,
            birthDate: String,
            gender: String
        ): Result<User> = Result.success(user)

        override suspend fun updateAvatar(avatarUri: String): Result<User> = Result.success(user)
        override suspend fun removeAvatar(): Result<User> = Result.success(user.copy(avatarUrl = null))
    }
}
