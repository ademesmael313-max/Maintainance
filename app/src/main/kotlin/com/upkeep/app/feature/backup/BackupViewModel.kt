package com.upkeep.app.feature.backup

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.upkeep.app.core.backup.BackupRejectReason
import com.upkeep.app.core.backup.BackupService
import com.upkeep.app.core.backup.BackupSummary
import com.upkeep.app.core.backup.RestoreOutcome
import com.upkeep.app.core.backup.RestoreSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the screen should say after the last thing it did. */
sealed interface BackupMessage {
    data class Exported(val summary: BackupSummary) : BackupMessage
    data class Restored(val summary: RestoreSummary) : BackupMessage
    data class Rejected(val reason: BackupRejectReason) : BackupMessage

    /** The file picker or the filesystem failed; nothing was written or read. */
    data object Failed : BackupMessage
}

data class BackupUiState(
    val isWorking: Boolean = false,
    val message: BackupMessage? = null,
)

/**
 * One action at a time, on a single worker: a backup and a restore must never overlap, and a
 * button that is already working must not start a second ZIP.
 */
@HiltViewModel
class BackupViewModel @Inject constructor(
    private val backupService: BackupService,
) : ViewModel() {

    private val _uiState = MutableStateFlow(BackupUiState())
    val uiState: StateFlow<BackupUiState> = _uiState.asStateFlow()

    fun export(target: Uri) = run {
        if (_uiState.value.isWorking) return
        _uiState.update { it.copy(isWorking = true, message = null) }
        viewModelScope.launch {
            val message = try {
                BackupMessage.Exported(backupService.export(target))
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                BackupMessage.Failed
            }
            _uiState.update { it.copy(isWorking = false, message = message) }
        }
    }

    fun restore(source: Uri) = run {
        if (_uiState.value.isWorking) return
        _uiState.update { it.copy(isWorking = true, message = null) }
        viewModelScope.launch {
            val message = try {
                when (val outcome = backupService.restore(source)) {
                    is RestoreOutcome.Restored -> BackupMessage.Restored(outcome.summary)
                    is RestoreOutcome.Rejected -> BackupMessage.Rejected(outcome.reason)
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                BackupMessage.Failed
            }
            _uiState.update { it.copy(isWorking = false, message = message) }
        }
    }

    fun clearMessage() = _uiState.update { it.copy(message = null) }
}
