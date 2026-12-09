package com.arvian.jelajahkota.feature.reviews

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arvian.jelajahkota.R
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaPrimaryButton
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaTopAppBar
import com.arvian.jelajahkota.core.designsystem.theme.JosefinSans
import com.arvian.jelajahkota.core.designsystem.theme.Lato
import com.arvian.jelajahkota.navigation.AppSnackbarRequest
import kotlin.math.roundToInt

@Composable
fun MyReviewsRoute(
    viewModel: MyReviewsViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToPlaceDetail: (String) -> Unit,
    onNavigateToExplore: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
    onShowSnackbar: (AppSnackbarRequest) -> Unit = { onShowMessage(it.message) }
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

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

    MyReviewsScreen(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onPlaceClick = onNavigateToPlaceDetail,
        onExploreClick = onNavigateToExplore,
        onRefresh = viewModel::refresh,
        onUpdateReview = viewModel::updateReview,
        onDeleteReview = viewModel::deleteReview,
        onConsumeEditSuccess = viewModel::consumeEditSuccess,
        onDismissError = viewModel::clearError,
        onClearDialogError = viewModel::clearDialogError,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyReviewsScreen(
    uiState: MyReviewsUiState,
    onNavigateBack: () -> Unit,
    onPlaceClick: (String) -> Unit,
    onExploreClick: () -> Unit,
    onUpdateReview: (reviewId: String, rating: Int, content: String) -> Unit,
    onDeleteReview: (reviewId: String) -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier,
    onRefresh: () -> Unit = {},
    onConsumeEditSuccess: () -> Unit = {},
    onClearDialogError: () -> Unit = {}
) {
    val colorScheme = MaterialTheme.colorScheme
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    var editingReviewId by rememberSaveable { mutableStateOf<String?>(null) }
    var deletingReviewId by rememberSaveable { mutableStateOf<String?>(null) }

    val editingReview = remember(editingReviewId, uiState.items) {
        editingReviewId?.let { id -> uiState.items.firstOrNull { it.review.id == id }?.review }
    }
    val deletingReview = remember(deletingReviewId, uiState.items) {
        deletingReviewId?.let { id -> uiState.items.firstOrNull { it.review.id == id }?.review }
    }

    LaunchedEffect(uiState.editSuccess) {
        if (uiState.editSuccess) {
            editingReviewId = null
            onConsumeEditSuccess()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colorScheme.background)
    ) {
        JelajahKotaTopAppBar(
            title = stringResource(R.string.my_reviews_title),
            subtitle = if (uiState.items.isNotEmpty()) "${uiState.items.size} ulasan ditulis" else null,
            onNavigateBack = onNavigateBack
        )

        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            if (uiState.isLoading) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = colorScheme.primary)
                }
            } else if (uiState.items.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(start = 32.dp, end = 32.dp, top = 48.dp, bottom = navBarBottom + 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.RateReview,
                            contentDescription = null,
                            tint = colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Belum Ada Ulasan",
                        fontFamily = JosefinSans,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        color = colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Bagikan pengalaman wisata Anda di destinasi Kota Malang agar membantu penjelajah lainnya!",
                        fontFamily = Lato,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(22.dp))
                    JelajahKotaPrimaryButton(
                        text = stringResource(R.string.action_explore_destinations),
                        onClick = onExploreClick,
                        modifier = Modifier.fillMaxWidth(0.7f)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 20.dp,
                        end = 20.dp,
                        top = 12.dp,
                        bottom = navBarBottom + 20.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(uiState.items, key = { it.review.id }) { item ->
                        ReviewItemCard(
                            review = item.review,
                            isOwner = true,
                            showPlaceName = true,
                            placeImageUrl = item.placeImageUrl,
                            placeImageResId = item.placeImageResId,
                            onPlaceClick = { onPlaceClick(item.review.placeId) },
                            onEditClick = {
                                onDismissError()
                                editingReviewId = item.review.id
                            },
                            onDeleteClick = { deletingReviewId = item.review.id }
                        )
                    }
                }
            }
        }
    }

    if (editingReview != null) {
        ReviewEditorDialog(
            title = "Edit Ulasan",
            confirmLabel = stringResource(R.string.action_save),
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
}
