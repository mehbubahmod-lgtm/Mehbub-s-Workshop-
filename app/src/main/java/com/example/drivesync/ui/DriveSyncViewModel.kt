package com.example.drivesync.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.drivesync.data.local.SyncStatusCounts
import com.example.drivesync.sync.DriveSyncManager
import com.example.drivesync.sync.DriveSyncScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DriveSyncUiState(
    val counts: SyncStatusCounts = SyncStatusCounts(),
    val wifiOnly: Boolean = true,
    val isSyncQueuedOrRunning: Boolean = false,
)

class DriveSyncViewModel(
    private val syncManager: DriveSyncManager,
    private val scheduler: DriveSyncScheduler,
) : ViewModel() {

    private val wifiOnlyFlow = MutableStateFlow(true)
    private val _uiState = MutableStateFlow(DriveSyncUiState())
    val uiState: StateFlow<DriveSyncUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                syncManager.observeCounts(),
                wifiOnlyFlow,
                scheduler.observeImmediateSyncRunning(),
            ) { counts, wifiOnly, running ->
                DriveSyncUiState(
                    counts = counts,
                    wifiOnly = wifiOnly,
                    isSyncQueuedOrRunning = running,
                )
            }.collect { next ->
                _uiState.value = next
            }
        }
    }

    fun setWifiOnly(enabled: Boolean) {
        wifiOnlyFlow.value = enabled
        _uiState.update { it.copy(wifiOnly = enabled) }
        scheduler.schedulePeriodicSync(wifiOnly = enabled)
    }

    fun syncNow() {
        viewModelScope.launch {
            // Re-queue any previously QUOTA_FULL items if the user cleared space or upgraded storage.
            if (_uiState.value.counts.quotaFull > 0) {
                syncManager.resetQuotaFullToPending()
            }
            scheduler.triggerImmediateSync(wifiOnly = wifiOnlyFlow.value)
        }
    }

    class Factory(
        private val syncManager: DriveSyncManager,
        private val scheduler: DriveSyncScheduler,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return DriveSyncViewModel(syncManager, scheduler) as T
        }
    }
}
