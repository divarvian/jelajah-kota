package com.arvian.jelajahkota.navigation

import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaTab
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicLong

data class ExploreFilterRequest(
    val query: String = "",
    val city: String? = null,
    val category: String? = null,
    val sortOptionName: String? = null,
    val autoFocusSearch: Boolean = false,
    val requestId: Long = 0L
)

/**
 * Represents a Guest user's interrupted intent so signing in/up seamlessly resumes
 * the exact action they tapped without forcing them to tap twice.
 */
sealed interface PendingPostAuthAction {
    data class ToggleFavorite(val placeId: String) : PendingPostAuthAction
    data class OpenSchedule(val placeId: String) : PendingPostAuthAction
    data class OpenWriteReview(val placeId: String) : PendingPostAuthAction
    data class ToggleHelpfulReview(val placeId: String, val reviewId: String) : PendingPostAuthAction
    data class OpenReportReview(val placeId: String, val reviewId: String) : PendingPostAuthAction
    data class OpenUploadPhoto(val placeId: String) : PendingPostAuthAction
}

/**
 * Coordinates active tab selection, tab reselect scroll-to-top events, cross-tab Explore
 * filter handoffs, and pending post-auth actions for [MainShellScreen].
 */
class MainShellCoordinator(
    initialTab: JelajahKotaTab = JelajahKotaTab.BERANDA
) {
    private val requestCounter = AtomicLong(0L)

    private val _selectedTab = MutableStateFlow(initialTab)
    val selectedTab: StateFlow<JelajahKotaTab> = _selectedTab.asStateFlow()

    private val _reselectEvents = MutableSharedFlow<JelajahKotaTab>(extraBufferCapacity = 4)
    val reselectEvents: SharedFlow<JelajahKotaTab> = _reselectEvents.asSharedFlow()

    private val _pendingExploreFilter = MutableStateFlow<ExploreFilterRequest?>(null)
    val pendingExploreFilter: StateFlow<ExploreFilterRequest?> = _pendingExploreFilter.asStateFlow()

    private val _pendingPostAuthAction = MutableStateFlow<PendingPostAuthAction?>(null)
    val pendingPostAuthAction: StateFlow<PendingPostAuthAction?> = _pendingPostAuthAction.asStateFlow()

    fun selectTab(tab: JelajahKotaTab) {
        if (_selectedTab.value == tab) {
            _reselectEvents.tryEmit(tab)
        } else {
            _selectedTab.value = tab
        }
    }

    fun openExploreWithFilter(
        query: String = "",
        city: String? = null,
        category: String? = null,
        sortOptionName: String? = null,
        autoFocusSearch: Boolean = false
    ) {
        val nextId = requestCounter.incrementAndGet()
        _pendingExploreFilter.value = ExploreFilterRequest(
            query = query,
            city = city?.takeIf { it.isNotBlank() && it != "Semua" },
            category = category?.takeIf { it.isNotBlank() && it != "Semua" },
            sortOptionName = sortOptionName,
            autoFocusSearch = autoFocusSearch,
            requestId = nextId
        )
        _selectedTab.value = JelajahKotaTab.EKSPLORASI
    }

    fun consumeExploreFilter(requestId: Long) {
        _pendingExploreFilter.update { current ->
            if (current?.requestId == requestId) null else current
        }
    }

    fun setPendingPostAuthAction(action: PendingPostAuthAction?) {
        _pendingPostAuthAction.value = action
    }

    fun consumePendingPostAuthAction(expected: PendingPostAuthAction): Boolean {
        var consumed = false
        _pendingPostAuthAction.update { current ->
            if (current == expected) {
                consumed = true
                null
            } else {
                current
            }
        }
        return consumed
    }

    fun clearPendingPostAuthAction() {
        _pendingPostAuthAction.value = null
    }

    fun resetToHome() {
        _pendingExploreFilter.value = null
        _pendingPostAuthAction.value = null
        _selectedTab.value = JelajahKotaTab.BERANDA
    }
}
