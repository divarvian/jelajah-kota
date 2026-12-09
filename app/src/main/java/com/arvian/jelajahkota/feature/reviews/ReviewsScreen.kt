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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.StarOutline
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arvian.jelajahkota.core.designsystem.component.AuthRequiredDialog
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaOutlinedButton
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaPrimaryButton
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaTextField
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaTopAppBar
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaUserAvatar
import com.arvian.jelajahkota.core.designsystem.theme.JelajahKotaTheme
import com.arvian.jelajahkota.core.designsystem.theme.JosefinSans
import com.arvian.jelajahkota.core.designsystem.theme.Lato
import com.arvian.jelajahkota.core.designsystem.theme.StarYellow
import com.arvian.jelajahkota.core.domain.model.Review
import com.arvian.jelajahkota.core.domain.model.ReviewReportReason
import com.arvian.jelajahkota.core.domain.model.ReviewSortOption
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun ReviewsRoute(
    viewModel: ReviewsViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    onNavigateToSignIn: () -> Unit = {},
    onShowMessage: (String) -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.actionMessage) {
        val message = uiState.actionMessage
        if (message != null) {
            viewModel.consumeActionMessage()
            onShowMessage(message)
        }
    }

    LaunchedEffect(uiState.errorMessage) {
        val error = uiState.errorMessage
        // Surface non-dialog errors (e.g., delete / helpful vote failures) via Snackbar
        if (error != null && uiState.dialogErrorMessage == null) {
            viewModel.clearError()
            onShowMessage(error)
        }
    }

    ReviewsScreen(
        uiState = uiState,
        onSearchQueryChange = viewModel::onSearchQueryChange,
        onStarFilterToggle = viewModel::onStarFilterToggle,
        onClearStarFilter = viewModel::clearStarFilter,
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
        onNavigateBack = onNavigateBack,
        onNavigateToSignIn = onNavigateToSignIn,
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
    onSortOptionSelected: (ReviewSortOption) -> Unit = {},
    onRefresh: () -> Unit = {},
    onLoadMore: () -> Unit = {},
    onToggleHelpful: (String) -> Unit = {},
    onReportReview: (reviewId: String, reason: ReviewReportReason, details: String) -> Unit = { _, _, _ -> },
    onConsumeSubmitSuccess: () -> Unit = {},
    onConsumeReportSuccess: () -> Unit = {}
) {
    val colorScheme = MaterialTheme.colorScheme
    var showWriteReviewDialog by remember { mutableStateOf(false) }
    var editingReview by remember { mutableStateOf<Review?>(null) }
    var deletingReview by remember { mutableStateOf<Review?>(null) }
    var reportingReview by remember { mutableStateOf<Review?>(null) }
    var authPromptAction by remember { mutableStateOf<String?>(null) }

    // Close write/edit dialog ONLY after backend confirms success so user text is never lost on failure
    LaunchedEffect(uiState.submitSuccess) {
        if (uiState.submitSuccess) {
            showWriteReviewDialog = false
            editingReview = null
            onConsumeSubmitSuccess()
        }
    }

    LaunchedEffect(uiState.reportSuccess) {
        if (uiState.reportSuccess) {
            reportingReview = null
            onConsumeReportSuccess()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colorScheme.background)
    ) {
        JelajahKotaTopAppBar(
            title = "Rating dan Ulasan",
            onNavigateBack = onNavigateBack
        )

        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.weight(1f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 8.dp)
            ) {
                Spacer(modifier = Modifier.height(12.dp))

                JelajahKotaTextField(
                    value = uiState.searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = "Cari ulasan...",
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null
                        )
                    }
                )

                Spacer(modifier = Modifier.height(20.dp))

                val filledStars = uiState.metrics.overallRating.roundToInt().coerceIn(0, 5)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Row {
                            repeat(5) { index ->
                                Icon(
                                    imageVector = Icons.Default.Star,
                                    contentDescription = null,
                                    tint = if (index < filledStars) StarYellow else colorScheme.outlineVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (uiState.metrics.totalReviews > 0) {
                                String.format(Locale.US, "%.2f", uiState.metrics.overallRating)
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
                        fontSize = 18.sp,
                        color = colorScheme.onBackground
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Interactive 5-star to 1-star distribution computed strictly from real reviews
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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

                Spacer(modifier = Modifier.height(14.dp))

                // Sort & active star-filter chips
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
                                        fontWeight = FontWeight.SemiBold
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

                Spacer(modifier = Modifier.height(18.dp))
                HorizontalDivider(color = colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(18.dp))

                if (uiState.isLoading) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(100.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = colorScheme.primary)
                    }
                } else if (uiState.filteredReviews.isEmpty()) {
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
                        color = colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp)
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        uiState.filteredReviews.forEach { review ->
                            val isOwner = uiState.currentUser != null &&
                                review.userId.isNotBlank() &&
                                review.userId == uiState.currentUser.id

                            ReviewItemCard(
                                review = review,
                                isOwner = isOwner,
                                onEditClick = {
                                    onDismissError()
                                    editingReview = review
                                },
                                onDeleteClick = { deletingReview = review },
                                onToggleHelpful = {
                                    if (uiState.isLoggedIn) {
                                        onToggleHelpful(review.id)
                                    } else {
                                        authPromptAction = "menandai ulasan sebagai membantu"
                                    }
                                },
                                onReportClick = {
                                    if (uiState.isLoggedIn) {
                                        onDismissError()
                                        reportingReview = review
                                    } else {
                                        authPromptAction = "melaporkan ulasan ini"
                                    }
                                }
                            )
                        }
                    }

                    if (uiState.hasMore) {
                        Spacer(modifier = Modifier.height(16.dp))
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

                Spacer(modifier = Modifier.height(28.dp))

                val existingOwn = uiState.userOwnReview
                JelajahKotaPrimaryButton(
                    text = if (existingOwn != null) "Edit Ulasan Anda" else "Tulis Ulasan",
                    onClick = {
                        if (!uiState.isLoggedIn) {
                            authPromptAction = "menulis ulasan untuk destinasi ini"
                        } else if (existingOwn != null) {
                            onDismissError()
                            editingReview = existingOwn
                        } else {
                            onDismissError()
                            showWriteReviewDialog = true
                        }
                    }
                )

                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }

    val pendingAuth = authPromptAction
    if (pendingAuth != null) {
        AuthRequiredDialog(
            actionLabel = pendingAuth,
            onConfirmSignIn = {
                authPromptAction = null
                onNavigateToSignIn()
            },
            onDismiss = { authPromptAction = null }
        )
    }

    if (showWriteReviewDialog) {
        ReviewEditorDialog(
            title = "Tulis Ulasan",
            confirmLabel = "Kirim Ulasan",
            initialRating = 5,
            initialContent = "",
            isSubmitting = uiState.isSubmitting,
            errorMessage = uiState.dialogErrorMessage,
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

    val reviewToEdit = editingReview
    if (reviewToEdit != null) {
        ReviewEditorDialog(
            title = "Edit Ulasan",
            confirmLabel = "Simpan",
            initialRating = reviewToEdit.rating.roundToInt().coerceIn(1, 5),
            initialContent = reviewToEdit.content,
            isSubmitting = uiState.isSubmitting,
            errorMessage = uiState.dialogErrorMessage,
            onDismiss = {
                if (!uiState.isSubmitting) {
                    onDismissError()
                    editingReview = null
                }
            },
            onSubmit = { rating, content ->
                onUpdateReview(reviewToEdit.id, rating, content)
            }
        )
    }

    val reviewToDelete = deletingReview
    if (reviewToDelete != null) {
        DeleteReviewConfirmDialog(
            onConfirm = {
                onDeleteReview(reviewToDelete.id)
                deletingReview = null
            },
            onDismiss = { deletingReview = null }
        )
    }

    val reviewToReport = reportingReview
    if (reviewToReport != null) {
        ReportReviewDialog(
            isSubmitting = uiState.isSubmitting,
            errorMessage = uiState.dialogErrorMessage,
            onDismiss = {
                if (!uiState.isSubmitting) {
                    onDismissError()
                    reportingReview = null
                }
            },
            onSubmit = { reason, details ->
                onReportReview(reviewToReport.id, reason, details)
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
    onSubmit: (rating: Int, content: String) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    var selectedRating by remember(initialRating) { mutableIntStateOf(initialRating) }
    var reviewText by remember(initialContent) { mutableStateOf(initialContent) }
    var localError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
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
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Pilih Rating",
                    fontFamily = Lato,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    color = colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (star in 1..5) {
                        Icon(
                            imageVector = if (star <= selectedRating) Icons.Default.Star else Icons.Outlined.StarOutline,
                            contentDescription = "Rating $star bintang",
                            tint = if (star <= selectedRating) StarYellow else colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(34.dp)
                                .clickable(enabled = !isSubmitting) { selectedRating = star }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                JelajahKotaTextField(
                    value = reviewText,
                    onValueChange = { updated ->
                        if (updated.length <= Review.MAX_CONTENT_LENGTH) {
                            reviewText = updated
                            localError = null
                        }
                    },
                    label = "Pengalaman Anda",
                    placeholder = "Ceritakan kesan, fasilitas, atau tips berkunjung...",
                    singleLine = false,
                    enabled = !isSubmitting,
                    supportingText = "Minimal ${Review.MIN_CONTENT_LENGTH} karakter • ${reviewText.length}/${Review.MAX_CONTENT_LENGTH}"
                )

                val displayError = localError ?: errorMessage
                if (!displayError.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = displayError,
                        fontFamily = Lato,
                        fontSize = 12.sp,
                        color = colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isSubmitting,
                onClick = {
                    val trimmed = reviewText.trim()
                    when {
                        trimmed.isBlank() ->
                            localError = "Isi ulasan tidak boleh kosong."
                        trimmed.length < Review.MIN_CONTENT_LENGTH ->
                            localError = "Isi ulasan minimal ${Review.MIN_CONTENT_LENGTH} karakter."
                        else -> onSubmit(selectedRating, trimmed)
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
private fun ReportReviewDialog(
    isSubmitting: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSubmit: (reason: ReviewReportReason, details: String) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    var selectedReason by remember { mutableStateOf(ReviewReportReason.SPAM) }
    var details by remember { mutableStateOf("") }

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
                ReviewReportReason.entries.forEach { reason ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = !isSubmitting) { selectedReason = reason }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selectedReason == reason,
                            onClick = { if (!isSubmitting) selectedReason = reason }
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = reason.label,
                            fontFamily = Lato,
                            fontSize = 13.sp,
                            color = colorScheme.onSurface
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                JelajahKotaTextField(
                    value = details,
                    onValueChange = { if (it.length <= 500) details = it },
                    label = "Catatan tambahan (opsional)",
                    placeholder = "Jelaskan singkat masalah pada ulasan ini...",
                    singleLine = false,
                    enabled = !isSubmitting,
                    supportingText = "${details.length}/500"
                )
                if (!errorMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = errorMessage,
                        fontFamily = Lato,
                        fontSize = 12.sp,
                        color = colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isSubmitting,
                onClick = { onSubmit(selectedReason, details) }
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
                text = "Yakin ingin menghapus ulasan Anda? Tindakan ini tidak dapat dibatalkan.",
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

    Row(
        modifier = Modifier
            .fillMaxWidth()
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
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 5.dp),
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
                tint = StarYellow,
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
            strokeCap = StrokeCap.Round
        )

        Text(
            text = "$count",
            fontFamily = Lato,
            fontWeight = FontWeight.SemiBold,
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
    onPlaceClick: (() -> Unit)? = null,
    onEditClick: () -> Unit = {},
    onDeleteClick: () -> Unit = {},
    onToggleHelpful: (() -> Unit)? = null,
    onReportClick: (() -> Unit)? = null
) {
    val colorScheme = MaterialTheme.colorScheme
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
                JelajahKotaUserAvatar(
                    avatarUrl = review.authorAvatarUrl,
                    fullName = review.authorName,
                    size = 40.dp,
                    contentDescription = review.authorName
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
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
                                    text = "Anda",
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
                        text = if (review.isEdited) "${review.date} • Diedit" else review.date,
                        fontFamily = Lato,
                        fontWeight = FontWeight.Normal,
                        fontSize = 12.sp,
                        color = colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Star,
                    contentDescription = null,
                    tint = StarYellow,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = String.format(Locale.US, "%.1f", review.rating),
                    fontFamily = Lato,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = colorScheme.onSurface
                )

                if (isOwner) {
                    Spacer(modifier = Modifier.width(4.dp))
                    IconButton(
                        onClick = onEditClick,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit ulasan",
                            tint = colorScheme.primary,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    IconButton(
                        onClick = onDeleteClick,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Hapus ulasan",
                            tint = colorScheme.error,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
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
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (isExpanded) "Sembunyikan" else "Selengkapnya",
                fontFamily = Lato,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = colorScheme.primary,
                modifier = Modifier.clickable { isExpanded = !isExpanded }
            )
        }

        // Social interaction footer (helpful votes & moderation report)
        val showSocialActions = !isOwner && (onToggleHelpful != null || onReportClick != null)
        if (showSocialActions) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onToggleHelpful != null) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (review.isHelpfulByMe) colorScheme.primaryContainer else colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (review.isHelpfulByMe) colorScheme.primary else colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .clickable(onClick = onToggleHelpful)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Icon(
                                imageVector = if (review.isHelpfulByMe) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                                contentDescription = "Tandai membantu",
                                tint = if (review.isHelpfulByMe) colorScheme.primary else colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (review.helpfulCount > 0) "Membantu (${review.helpfulCount})" else "Membantu",
                                fontFamily = Lato,
                                fontWeight = if (review.isHelpfulByMe) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 12.sp,
                                color = if (review.isHelpfulByMe) colorScheme.onPrimaryContainer else colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }

                if (onReportClick != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .then(
                                if (!review.isReportedByMe) Modifier.clickable(onClick = onReportClick) else Modifier
                            )
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Flag,
                            contentDescription = "Laporkan ulasan",
                            tint = colorScheme.onSurfaceVariant.copy(alpha = if (review.isReportedByMe) 0.5f else 0.85f),
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (review.isReportedByMe) "Dilaporkan" else "Laporkan",
                            fontFamily = Lato,
                            fontSize = 11.sp,
                            color = colorScheme.onSurfaceVariant.copy(alpha = if (review.isReportedByMe) 0.5f else 0.85f)
                        )
                    }
                }
            }
        } else if (isOwner && review.helpfulCount > 0) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.ThumbUp,
                    contentDescription = null,
                    tint = colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = "${review.helpfulCount} orang terbantu oleh ulasan Anda",
                    fontFamily = Lato,
                    fontSize = 11.sp,
                    color = colorScheme.onSurfaceVariant
                )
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
