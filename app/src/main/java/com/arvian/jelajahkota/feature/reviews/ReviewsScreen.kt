package com.arvian.jelajahkota.feature.reviews

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arvian.jelajahkota.core.designsystem.component.AuthRequiredDialog
import com.arvian.jelajahkota.core.designsystem.component.InteractiveStarRatingBar
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaAsyncImage
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaOutlinedButton
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaPrimaryButton
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaTextField
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaTopAppBar
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaUserAvatar
import com.arvian.jelajahkota.core.designsystem.component.RatingStarsBar
import com.arvian.jelajahkota.core.designsystem.component.formatRating
import com.arvian.jelajahkota.core.designsystem.theme.JelajahKotaTheme
import com.arvian.jelajahkota.core.designsystem.theme.JosefinSans
import com.arvian.jelajahkota.core.designsystem.theme.Lato
import com.arvian.jelajahkota.core.designsystem.theme.starAccentColor
import com.arvian.jelajahkota.core.domain.model.Review
import com.arvian.jelajahkota.core.domain.model.ReviewReportReason
import com.arvian.jelajahkota.core.domain.model.ReviewSortOption
import com.arvian.jelajahkota.core.domain.validation.ReviewValidator
import com.arvian.jelajahkota.navigation.AppSnackbarRequest
import com.arvian.jelajahkota.navigation.PendingPostAuthAction
import kotlin.math.roundToInt

@Composable
fun ReviewsRoute(
    viewModel: ReviewsViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    onNavigateToSignIn: () -> Unit = {},
    pendingPostAuthAction: PendingPostAuthAction? = null,
    onSetPendingPostAuthAction: (PendingPostAuthAction?) -> Unit = {},
    onConsumePendingPostAuthAction: (PendingPostAuthAction) -> Boolean = { false },
    onShowMessage: (String) -> Unit = {},
    onShowSnackbar: (AppSnackbarRequest) -> Unit = { onShowMessage(it.message) }
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var resumeWriteTrigger by remember { mutableIntStateOf(0) }
    var resumeReportReviewId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(uiState.actionMessage) {
        val message = uiState.actionMessage ?: return@LaunchedEffect
        viewModel.consumeActionMessage()
        onShowMessage(message)
    }

    LaunchedEffect(uiState.errorMessage) {
        val error = uiState.errorMessage ?: return@LaunchedEffect
        if (uiState.dialogErrorMessage == null) {
            viewModel.clearError()
            onShowSnackbar(
                AppSnackbarRequest(
                    message = error,
                    actionLabel = "Coba Lagi",
                    onAction = viewModel::refresh
                )
            )
        }
    }

    // Resume interrupted Guest review/helpful/report intent automatically after signing in.
    LaunchedEffect(uiState.isLoggedIn, pendingPostAuthAction, uiState.placeId) {
        if (!uiState.isLoggedIn || uiState.placeId.isBlank()) return@LaunchedEffect
        when (val pending = pendingPostAuthAction) {
            is PendingPostAuthAction.OpenWriteReview -> {
                if (pending.placeId == uiState.placeId && onConsumePendingPostAuthAction(pending)) {
                    resumeWriteTrigger += 1
                }
            }
            is PendingPostAuthAction.ToggleHelpfulReview -> {
                if (pending.placeId == uiState.placeId && onConsumePendingPostAuthAction(pending)) {
                    viewModel.toggleHelpful(pending.reviewId)
                }
            }
            is PendingPostAuthAction.OpenReportReview -> {
                if (pending.placeId == uiState.placeId && onConsumePendingPostAuthAction(pending)) {
                    resumeReportReviewId = pending.reviewId
                }
            }
            else -> Unit
        }
    }

    ReviewsScreen(
        uiState = uiState,
        onSearchQueryChange = viewModel::onSearchQueryChange,
        onStarFilterToggle = viewModel::onStarFilterToggle,
        onClearStarFilter = viewModel::clearStarFilter,
        onResetFilters = viewModel::onResetFilters,
        onSortOptionSelected = viewModel::onSortOptionSelected,
        onRefresh = viewModel::refresh,
        onLoadMore = viewModel::loadMore,
        onSubmitReview = viewModel::submitReview,
        onUpdateReview = viewModel::updateReview,
        onDeleteReview = viewModel::deleteReview,
        onToggleHelpful = viewModel::toggleHelpful,
        onReportReview = viewModel::reportReview,
        onConsumeSubmitSuccess = viewModel::consumeSubmitSuccess,
        onConsumeReportSuccess = viewModel::consumeReportSuccess,
        onDismissError = viewModel::clearError,
        onClearDialogError = viewModel::clearDialogError,
        onNavigateBack = onNavigateBack,
        onNavigateToSignIn = onNavigateToSignIn,
        onSetPendingPostAuthAction = onSetPendingPostAuthAction,
        resumeWriteTrigger = resumeWriteTrigger,
        resumeReportReviewId = resumeReportReviewId,
        onConsumedResumeReport = { resumeReportReviewId = null },
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewsScreen(
    uiState: ReviewsUiState,
    onSearchQueryChange: (String) -> Unit,
    onSubmitReview: (rating: Int, content: String) -> Unit,
    onUpdateReview: (reviewId: String, rating: Int, content: String) -> Unit,
    onDeleteReview: (reviewId: String) -> Unit,
    onDismissError: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    onNavigateToSignIn: () -> Unit = {},
    onStarFilterToggle: (Int) -> Unit = {},
    onClearStarFilter: () -> Unit = {},
    onResetFilters: () -> Unit = {},
    onSortOptionSelected: (ReviewSortOption) -> Unit = {},
    onRefresh: () -> Unit = {},
    onLoadMore: () -> Unit = {},
    onToggleHelpful: (String) -> Unit = {},
    onReportReview: (reviewId: String, reason: ReviewReportReason, details: String) -> Unit = { _, _, _ -> },
    onConsumeSubmitSuccess: () -> Unit = {},
    onConsumeReportSuccess: () -> Unit = {},
    onClearDialogError: () -> Unit = {},
    onSetPendingPostAuthAction: (PendingPostAuthAction?) -> Unit = {},
    resumeWriteTrigger: Int = 0,
    resumeReportReviewId: String? = null,
    onConsumedResumeReport: () -> Unit = {}
) {
    val colorScheme = MaterialTheme.colorScheme
    val focusManager = LocalFocusManager.current
    var showWriteReviewDialog by rememberSaveable { mutableStateOf(false) }
    var editingReviewId by rememberSaveable { mutableStateOf<String?>(null) }
    var deletingReviewId by rememberSaveable { mutableStateOf<String?>(null) }
    var reportingReviewId by rememberSaveable { mutableStateOf<String?>(null) }
    var authPromptAction by remember { mutableStateOf<String?>(null) }
    var pendingAuthToSave by remember { mutableStateOf<PendingPostAuthAction?>(null) }

    val allKnownReviews = remember(uiState.reviews, uiState.userOwnReview) {
        buildList {
            uiState.userOwnReview?.let { add(it) }
            addAll(uiState.reviews)
        }.distinctBy { it.id }
    }
    val editingReview = remember(editingReviewId, allKnownReviews) {
        editingReviewId?.let { id -> allKnownReviews.firstOrNull { it.id == id } }
    }
    val deletingReview = remember(deletingReviewId, allKnownReviews) {
        deletingReviewId?.let { id -> allKnownReviews.firstOrNull { it.id == id } }
    }
    val reportingReview = remember(reportingReviewId, allKnownReviews) {
        reportingReviewId?.let { id -> allKnownReviews.firstOrNull { it.id == id } }
    }

    LaunchedEffect(resumeWriteTrigger) {
        if (resumeWriteTrigger > 0) {
            val own = uiState.userOwnReview
            onDismissError()
            if (own != null) {
                editingReviewId = own.id
            } else {
                showWriteReviewDialog = true
            }
        }
    }

    LaunchedEffect(resumeReportReviewId, allKnownReviews) {
        val targetId = resumeReportReviewId ?: return@LaunchedEffect
        val target = allKnownReviews.firstOrNull { it.id == targetId }
        if (target != null) {
            onDismissError()
            reportingReviewId = target.id
            onConsumedResumeReport()
        }
    }

    LaunchedEffect(uiState.submitSuccess) {
        if (uiState.submitSuccess) {
            showWriteReviewDialog = false
            editingReviewId = null
            onConsumeSubmitSuccess()
        }
    }

    LaunchedEffect(uiState.reportSuccess) {
        if (uiState.reportSuccess) {
            reportingReviewId = null
            onConsumeReportSuccess()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colorScheme.background)
            .imePadding()
    ) {
        JelajahKotaTopAppBar(
            title = "Rating dan Ulasan",
            subtitle = uiState.placeName.takeIf { it.isNotBlank() },
            onNavigateBack = onNavigateBack
        )

        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item(key = "reviews_header") {
                    Column {
                        JelajahKotaTextField(
                            value = uiState.searchQuery,
                            onValueChange = onSearchQueryChange,
                            placeholder = "Cari ulasan atau nama penulis...",
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = { focusManager.clearFocus() }
                            ),
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = null
                                )
                            },
                            trailingIcon = if (uiState.searchQuery.isNotEmpty()) {
                                {
                                    IconButton(
                                        onClick = { onSearchQueryChange("") },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Clear,
                                            contentDescription = "Hapus pencarian ulasan",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            } else {
                                null
                            }
                        )

                        Spacer(modifier = Modifier.height(18.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RatingStarsBar(
                                    rating = uiState.metrics.overallRating.toFloat(),
                                    starSize = 20.dp,
                                    spacing = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (uiState.metrics.totalReviews > 0) {
                                        formatRating(uiState.metrics.overallRating.toFloat())
                                    } else {
                                        "0.0"
                                    },
                                    fontFamily = Lato,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 22.sp,
                                    color = colorScheme.onBackground
                                )
                            }

                            Text(
                                text = "${uiState.metrics.totalReviews} Ulasan",
                                fontFamily = Lato,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = colorScheme.onBackground
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (star in 5 downTo 1) {
                                StarDistributionRow(
                                    star = star,
                                    fraction = uiState.metrics.fractionForStar(star),
                                    count = uiState.metrics.countForStar(star),
                                    isSelected = uiState.selectedStarFilter == star,
                                    onClick = { onStarFilterToggle(star) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        LazyRow(
                            contentPadding = PaddingValues(vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val activeStar = uiState.selectedStarFilter
                            if (activeStar != null) {
                                item(key = "active_star") {
                                    FilterChip(
                                        selected = true,
                                        onClick = onClearStarFilter,
                                        label = {
                                            Text(
                                                text = "$activeStar Bintang",
                                                fontFamily = Lato,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        },
                                        trailingIcon = {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Hapus filter bintang",
                                                modifier = Modifier.size(15.dp)
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = colorScheme.primaryContainer,
                                            selectedLabelColor = colorScheme.onPrimaryContainer
                                        )
                                    )
                                }
                            }

                            items(ReviewSortOption.entries, key = { it.name }) { option ->
                                FilterChip(
                                    selected = uiState.sortOption == option,
                                    onClick = { onSortOptionSelected(option) },
                                    label = {
                                        Text(
                                            text = option.label,
                                            fontFamily = Lato,
                                            fontSize = 12.sp
                                        )
                                    }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        HorizontalDivider(color = colorScheme.outlineVariant)
                    }
                }

                if (uiState.isLoading) {
                    item(key = "reviews_loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = colorScheme.primary)
                        }
                    }
                } else if (uiState.filteredReviews.isEmpty()) {
                    item(key = "reviews_empty") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 28.dp, horizontal = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            val emptyText = when {
                                uiState.selectedStarFilter != null ->
                                    "Belum ada ulasan dengan rating ${uiState.selectedStarFilter} bintang."
                                uiState.searchQuery.isNotBlank() ->
                                    "Tidak ada ulasan yang cocok dengan pencarian \"${uiState.searchQuery}\"."
                                else ->
                                    "Belum ada ulasan untuk destinasi ini. Jadilah yang pertama berbagi pengalaman!"
                            }
                            Text(
                                text = emptyText,
                                fontFamily = Lato,
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                                color = colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            if (uiState.hasActiveFilters) {
                                Spacer(modifier = Modifier.height(14.dp))
                                JelajahKotaOutlinedButton(
                                    text = "Reset Filter",
                                    onClick = onResetFilters,
                                    modifier = Modifier.width(180.dp)
                                )
                            }
                        }
                    }
                } else {
                    items(uiState.filteredReviews, key = { it.id }) { review ->
                        val isOwner = uiState.currentUser != null &&
                            review.userId.isNotBlank() &&
                            review.userId == uiState.currentUser.id

                        ReviewItemCard(
                            review = review,
                            isOwner = isOwner,
                            onEditClick = {
                                onDismissError()
                                editingReviewId = review.id
                            },
                            onDeleteClick = { deletingReviewId = review.id },
                            onToggleHelpful = {
                                if (uiState.isLoggedIn) {
                                    onToggleHelpful(review.id)
                                } else {
                                    pendingAuthToSave = PendingPostAuthAction.ToggleHelpfulReview(
                                        placeId = uiState.placeId,
                                        reviewId = review.id
                                    )
                                    authPromptAction = "menandai ulasan sebagai membantu"
                                }
                            },
                            onReportClick = {
                                if (uiState.isLoggedIn) {
                                    onDismissError()
                                    reportingReviewId = review.id
                                } else {
                                    pendingAuthToSave = PendingPostAuthAction.OpenReportReview(
                                        placeId = uiState.placeId,
                                        reviewId = review.id
                                    )
                                    authPromptAction = "melaporkan ulasan ini"
                                }
                            }
                        )
                    }

                    if (uiState.hasMore) {
                        item(key = "reviews_load_more") {
                            if (uiState.isLoadingMore) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(24.dp),
                                        strokeWidth = 2.5.dp,
                                        color = colorScheme.primary
                                    )
                                }
                            } else {
                                JelajahKotaOutlinedButton(
                                    text = "Muat Ulasan Lainnya",
                                    onClick = onLoadMore
                                )
                            }
                        }
                    }
                }

                item(key = "reviews_bottom_spacer") {
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }

        // Fixed Sticky Bottom Bar CTA
        val existingOwn = uiState.userOwnReview
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = colorScheme.surface,
            shadowElevation = 8.dp
        ) {
            Column(modifier = Modifier.navigationBarsPadding()) {
                HorizontalDivider(thickness = 0.5.dp, color = colorScheme.outlineVariant)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                ) {
                    JelajahKotaPrimaryButton(
                        text = if (existingOwn != null) "Edit Ulasanmu" else "Tulis Ulasan",
                        onClick = {
                            if (!uiState.isLoggedIn) {
                                pendingAuthToSave = PendingPostAuthAction.OpenWriteReview(uiState.placeId)
                                authPromptAction = "menulis ulasan untuk destinasi ini"
                            } else if (existingOwn != null) {
                                onDismissError()
                                editingReviewId = existingOwn.id
                            } else {
                                onDismissError()
                                showWriteReviewDialog = true
                            }
                        }
                    )
                }
            }
        }
    }

    val pendingAuth = authPromptAction
    if (pendingAuth != null) {
        AuthRequiredDialog(
            actionLabel = pendingAuth,
            onConfirmSignIn = {
                onSetPendingPostAuthAction(pendingAuthToSave)
                authPromptAction = null
                pendingAuthToSave = null
                onNavigateToSignIn()
            },
            onDismiss = {
                authPromptAction = null
                pendingAuthToSave = null
            }
        )
    }

    if (showWriteReviewDialog) {
        ReviewEditorDialog(
            title = "Tulis Ulasan",
            confirmLabel = "Kirim Ulasan",
            initialRating = 0,
            initialContent = "",
            isSubmitting = uiState.isSubmitting,
            errorMessage = uiState.dialogErrorMessage,
            onClearError = onClearDialogError,
            onDismiss = {
                if (!uiState.isSubmitting) {
                    onDismissError()
                    showWriteReviewDialog = false
                }
            },
            onSubmit = { rating, content ->
                onSubmitReview(rating, content)
            }
        )
    }

    if (editingReview != null) {
        ReviewEditorDialog(
            title = "Edit Ulasan",
            confirmLabel = "Simpan",
            initialRating = editingReview.rating.roundToInt().coerceIn(1, 5),
            initialContent = editingReview.content,
            isSubmitting = uiState.isSubmitting,
            errorMessage = uiState.dialogErrorMessage,
            onClearError = onClearDialogError,
            onDismiss = {
                if (!uiState.isSubmitting) {
                    onDismissError()
                    editingReviewId = null
                }
            },
            onSubmit = { rating, content ->
                onUpdateReview(editingReview.id, rating, content)
            }
        )
    }

    if (deletingReview != null) {
        DeleteReviewConfirmDialog(
            onConfirm = {
                onDeleteReview(deletingReview.id)
                deletingReviewId = null
            },
            onDismiss = { deletingReviewId = null }
        )
    }

    if (reportingReview != null) {
        ReportReviewDialog(
            isSubmitting = uiState.isSubmitting,
            errorMessage = uiState.dialogErrorMessage,
            onClearError = onClearDialogError,
            onDismiss = {
                if (!uiState.isSubmitting) {
                    onDismissError()
                    reportingReviewId = null
                }
            },
            onSubmit = { reason, details ->
                onReportReview(reportingReview.id, reason, details)
            }
        )
    }
}

@Composable
internal fun ReviewEditorDialog(
    title: String,
    confirmLabel: String,
    initialRating: Int,
    initialContent: String,
    isSubmitting: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSubmit: (rating: Int, content: String) -> Unit,
    onClearError: () -> Unit = {}
) {
    val colorScheme = MaterialTheme.colorScheme
    var selectedRating by rememberSaveable(initialRating) { mutableIntStateOf(initialRating) }
    var reviewText by rememberSaveable(initialContent) { mutableStateOf(initialContent) }
    var localError by remember { mutableStateOf<String?>(null) }
    var showDiscardConfirm by remember { mutableStateOf(false) }

    val isDirty = selectedRating != initialRating || reviewText.trim() != initialContent.trim()

    val requestClose: () -> Unit = {
        if (!isSubmitting) {
            if (isDirty) {
                showDiscardConfirm = true
            } else {
                onDismiss()
            }
        }
    }

    AlertDialog(
        onDismissRequest = requestClose,
        containerColor = colorScheme.surface,
        titleContentColor = colorScheme.onSurface,
        title = {
            Text(
                text = title,
                fontFamily = JosefinSans,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Pilih Rating",
                    fontFamily = Lato,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(8.dp))

                InteractiveStarRatingBar(
                    selectedRating = selectedRating,
                    onRatingSelected = { star ->
                        selectedRating = star
                        localError = null
                        onClearError()
                    },
                    enabled = !isSubmitting
                )

                Spacer(modifier = Modifier.height(16.dp))

                val trimmedLen = reviewText.trim().length
                JelajahKotaTextField(
                    value = reviewText,
                    onValueChange = { updated ->
                        if (updated.length <= Review.MAX_CONTENT_LENGTH) {
                            reviewText = updated
                            localError = null
                            onClearError()
                        }
                    },
                    label = "Pengalamanmu",
                    placeholder = "Ceritakan kesan, fasilitas, atau tips berkunjung...",
                    singleLine = false,
                    enabled = !isSubmitting
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Minimal ${Review.MIN_CONTENT_LENGTH} karakter",
                        fontFamily = Lato,
                        fontSize = 11.sp,
                        color = colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "$trimmedLen/${Review.MAX_CONTENT_LENGTH}",
                        fontFamily = Lato,
                        fontSize = 11.sp,
                        color = colorScheme.onSurfaceVariant
                    )
                }

                val displayError = localError ?: errorMessage
                if (!displayError.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = displayError,
                        fontFamily = Lato,
                        fontSize = 12.sp,
                        color = colorScheme.error,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isSubmitting,
                onClick = {
                    val error = ReviewValidator.validate(selectedRating, reviewText)
                    if (error != null) {
                        localError = error
                    } else {
                        onSubmit(selectedRating, reviewText.trim())
                    }
                }
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = if (isSubmitting) "Mengirim..." else confirmLabel,
                    fontFamily = Lato,
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.primary
                )
            }
        },
        dismissButton = {
            TextButton(enabled = !isSubmitting, onClick = requestClose) {
                Text(
                    text = "Batal",
                    fontFamily = Lato,
                    color = colorScheme.onSurfaceVariant
                )
            }
        }
    )

    if (showDiscardConfirm) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirm = false },
            containerColor = colorScheme.surface,
            title = {
                Text(
                    text = "Buang Draf Ulasan?",
                    fontFamily = JosefinSans,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Perubahan yang belum disimpan akan hilang jika kamu keluar.",
                    fontFamily = Lato,
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardConfirm = false
                        onDismiss()
                    }
                ) {
                    Text(
                        text = "Buang",
                        fontFamily = Lato,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardConfirm = false }) {
                    Text(
                        text = "Lanjut Menulis",
                        fontFamily = Lato,
                        color = colorScheme.onSurface
                    )
                }
            }
        )
    }
}

@Composable
private fun ReportReviewDialog(
    isSubmitting: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSubmit: (reason: ReviewReportReason, details: String) -> Unit,
    onClearError: () -> Unit = {}
) {
    val colorScheme = MaterialTheme.colorScheme
    var selectedReasonName by rememberSaveable { mutableStateOf(ReviewReportReason.SPAM.name) }
    val selectedReason = runCatching { ReviewReportReason.valueOf(selectedReasonName) }
        .getOrDefault(ReviewReportReason.SPAM)
    var details by rememberSaveable { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        containerColor = colorScheme.surface,
        titleContentColor = colorScheme.onSurface,
        title = {
            Text(
                text = "Laporkan Ulasan",
                fontFamily = JosefinSans,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Pilih alasan laporan agar tim kami dapat meninjau ulasan ini:",
                    fontFamily = Lato,
                    fontSize = 13.sp,
                    color = colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                Column(modifier = Modifier.selectableGroup()) {
                    ReviewReportReason.entries.forEach { reason ->
                        val isSelected = selectedReason == reason
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .selectable(
                                    selected = isSelected,
                                    enabled = !isSubmitting,
                                    role = Role.RadioButton,
                                    onClick = {
                                        selectedReasonName = reason.name
                                        localError = null
                                        onClearError()
                                    }
                                )
                                .padding(horizontal = 4.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = null,
                                enabled = !isSubmitting
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = reason.label,
                                fontFamily = Lato,
                                fontSize = 13.sp,
                                color = colorScheme.onSurface
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                val labelText = if (selectedReason == ReviewReportReason.OTHER) {
                    "Catatan tambahan (wajib)"
                } else {
                    "Catatan tambahan (opsional)"
                }
                JelajahKotaTextField(
                    value = details,
                    onValueChange = {
                        if (it.length <= 500) {
                            details = it
                            localError = null
                            onClearError()
                        }
                    },
                    label = labelText,
                    placeholder = "Jelaskan singkat masalah pada ulasan ini...",
                    singleLine = false,
                    enabled = !isSubmitting,
                    supportingText = "${details.trim().length}/500"
                )
                val displayError = localError ?: errorMessage
                if (!displayError.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = displayError,
                        fontFamily = Lato,
                        fontSize = 12.sp,
                        color = colorScheme.error,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isSubmitting,
                onClick = {
                    val trimmed = details.trim()
                    if (selectedReason == ReviewReportReason.OTHER && trimmed.length < 5) {
                        localError = "Mohon jelaskan alasan laporan minimal 5 karakter."
                    } else {
                        onSubmit(selectedReason, trimmed)
                    }
                }
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = colorScheme.error
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = if (isSubmitting) "Mengirim..." else "Kirim Laporan",
                    fontFamily = Lato,
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.error
                )
            }
        },
        dismissButton = {
            TextButton(enabled = !isSubmitting, onClick = onDismiss) {
                Text(
                    text = "Batal",
                    fontFamily = Lato,
                    color = colorScheme.onSurfaceVariant
                )
            }
        }
    )
}

@Composable
internal fun DeleteReviewConfirmDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colorScheme.surface,
        titleContentColor = colorScheme.onSurface,
        textContentColor = colorScheme.onSurfaceVariant,
        title = {
            Text(
                text = "Hapus Ulasan",
                fontFamily = JosefinSans,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text(
                text = "Yakin ingin menghapus ulasan ini? Ulasan yang dihapus tidak dapat dikembalikan.",
                fontFamily = Lato,
                fontSize = 14.sp
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    text = "Hapus",
                    fontFamily = Lato,
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.error
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "Batal",
                    fontFamily = Lato,
                    color = colorScheme.onSurface
                )
            }
        }
    )
}

@Composable
private fun StarDistributionRow(
    star: Int,
    fraction: Float,
    count: Int,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val starColor = starAccentColor()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 36.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (isSelected) colorScheme.primaryContainer.copy(alpha = 0.55f)
                else colorScheme.background
            )
            .then(
                if (isSelected) {
                    Modifier.border(1.dp, colorScheme.primary.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                } else {
                    Modifier
                }
            )
            .toggleable(
                value = isSelected,
                role = Role.Checkbox,
                onValueChange = { onClick() }
            )
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.width(42.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "$star",
                fontFamily = Lato,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = colorScheme.onBackground
            )
            Spacer(modifier = Modifier.width(3.dp))
            Icon(
                imageVector = Icons.Default.Star,
                contentDescription = null,
                tint = starColor,
                modifier = Modifier.size(14.dp)
            )
        }

        LinearProgressIndicator(
            progress = { fraction.coerceIn(0f, 1f) },
            modifier = Modifier
                .weight(1f)
                .height(8.dp)
                .clip(CircleShape),
            color = colorScheme.primary,
            trackColor = colorScheme.surfaceVariant,
            strokeCap = StrokeCap.Round,
            gapSize = 0.dp,
            drawStopIndicator = {}
        )

        Text(
            text = "$count",
            fontFamily = Lato,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            color = if (isSelected) colorScheme.primary else colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            modifier = Modifier.width(36.dp)
        )
    }
}

@Composable
internal fun ReviewItemCard(
    review: Review,
    isOwner: Boolean = false,
    showPlaceName: Boolean = false,
    placeImageUrl: String? = null,
    placeImageResId: Int = 0,
    onPlaceClick: (() -> Unit)? = null,
    onEditClick: () -> Unit = {},
    onDeleteClick: () -> Unit = {},
    onToggleHelpful: (() -> Unit)? = null,
    onReportClick: (() -> Unit)? = null
) {
    val colorScheme = MaterialTheme.colorScheme
    val starColor = starAccentColor()
    var isExpanded by remember(review.id) { mutableStateOf(false) }
    var hasOverflow by remember(review.id, review.content) { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colorScheme.surfaceVariant)
            .then(
                if (isOwner && !showPlaceName) {
                    Modifier.border(1.dp, colorScheme.primary.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                } else {
                    Modifier
                }
            )
            .then(
                if (onPlaceClick != null) Modifier.clickable(onClick = onPlaceClick) else Modifier
            )
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                if (showPlaceName && (!placeImageUrl.isNullOrBlank() || placeImageResId != 0)) {
                    JelajahKotaAsyncImage(
                        imageUrl = placeImageUrl,
                        fallbackResId = placeImageResId,
                        contentDescription = review.placeName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                } else {
                    JelajahKotaUserAvatar(
                        avatarUrl = review.authorAvatarUrl,
                        fullName = review.authorName,
                        size = 40.dp,
                        contentDescription = null
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (showPlaceName && review.placeName.isNotBlank()) review.placeName else review.authorName,
                            fontFamily = Lato,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isOwner && !showPlaceName) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = "Kamu",
                                    fontFamily = Lato,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = if (review.isEdited) "${review.date} (diedit)" else review.date,
                        fontFamily = Lato,
                        fontWeight = FontWeight.Normal,
                        fontSize = 12.sp,
                        color = colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Star,
                    contentDescription = null,
                    tint = starColor,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = formatRating(review.rating.toFloat()),
                    fontFamily = Lato,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = colorScheme.onSurface
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = review.content,
            fontFamily = Lato,
            fontWeight = FontWeight.Normal,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            color = colorScheme.onSurface,
            maxLines = if (isExpanded) Int.MAX_VALUE else 4,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { result ->
                if (!isExpanded && result.hasVisualOverflow) {
                    hasOverflow = true
                }
            }
        )

        if (hasOverflow) {
            Spacer(modifier = Modifier.height(2.dp))
            TextButton(
                onClick = { isExpanded = !isExpanded },
                contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp)
            ) {
                Text(
                    text = if (isExpanded) "Lebih sedikit" else "Selengkapnya",
                    fontFamily = Lato,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = colorScheme.primary
                )
            }
        }

        // Social or Owner footer — cleanly spaced 48dp touch targets prevent accidental delete taps
        val showSocialActions = !isOwner && (onToggleHelpful != null || onReportClick != null)
        if (showSocialActions) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onToggleHelpful != null) {
                    Surface(
                        onClick = onToggleHelpful,
                        shape = RoundedCornerShape(20.dp),
                        color = if (review.isHelpfulByMe) colorScheme.primaryContainer else colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (review.isHelpfulByMe) colorScheme.primary else colorScheme.outlineVariant
                        ),
                        modifier = Modifier.heightIn(min = 38.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = if (review.isHelpfulByMe) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                                contentDescription = null,
                                tint = if (review.isHelpfulByMe) colorScheme.primary else colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (review.helpfulCount > 0) "Membantu (${review.helpfulCount})" else "Membantu",
                                fontFamily = Lato,
                                fontWeight = if (review.isHelpfulByMe) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 12.sp,
                                color = if (review.isHelpfulByMe) colorScheme.onPrimaryContainer else colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }

                if (onReportClick != null) {
                    TextButton(
                        onClick = onReportClick,
                        enabled = !review.isReportedByMe,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Flag,
                            contentDescription = null,
                            tint = colorScheme.onSurfaceVariant.copy(alpha = if (review.isReportedByMe) 0.5f else 0.85f),
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (review.isReportedByMe) "Dilaporkan" else "Laporkan",
                            fontFamily = Lato,
                            fontSize = 12.sp,
                            color = colorScheme.onSurfaceVariant.copy(alpha = if (review.isReportedByMe) 0.5f else 0.85f)
                        )
                    }
                }
            }
        } else if (isOwner) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (review.helpfulCount > 0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ThumbUp,
                            contentDescription = null,
                            tint = colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "${review.helpfulCount} terbantu",
                            fontFamily = Lato,
                            fontSize = 11.sp,
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(
                        onClick = onEditClick,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = null,
                            tint = colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Edit",
                            fontFamily = Lato,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = colorScheme.primary
                        )
                    }
                    TextButton(
                        onClick = onDeleteClick,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = null,
                            tint = colorScheme.error,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Hapus",
                            fontFamily = Lato,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ReviewsScreenPreview() {
    JelajahKotaTheme {
        ReviewsScreen(
            uiState = ReviewsUiState(
                placeName = "Kampung Warna-Warni Jodipan",
                isLoading = false,
                reviews = listOf(
                    Review(
                        id = "1",
                        placeId = "place_jodipan",
                        authorName = "Arvian",
                        rating = 5.0,
                        date = "8 Des 2026",
                        content = "Tempatnya sangat estetik, bersih, dan ramah untuk keluarga.",
                        isEdited = true,
                        helpfulCount = 4
                    )
                )
            ),
            onSearchQueryChange = {},
            onSubmitReview = { _, _ -> },
            onUpdateReview = { _, _, _ -> },
            onDeleteReview = {},
            onDismissError = {},
            onNavigateBack = {}
        )
    }
}
