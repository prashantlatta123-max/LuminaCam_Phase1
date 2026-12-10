package com.luminacam.pro.service

import android.net.Uri
import com.luminacam.pro.model.ProcessingStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object ProcessingStateBus {
    private val _status = MutableStateFlow(ProcessingStatus())
    val status: StateFlow<ProcessingStatus> = _status.asStateFlow()

    private val _lastSavedUri = MutableStateFlow<Uri?>(null)
    val lastSavedUri: StateFlow<Uri?> = _lastSavedUri.asStateFlow()

    private val _lastSavedMessage = MutableStateFlow<String?>(null)
    val lastSavedMessage: StateFlow<String?> = _lastSavedMessage.asStateFlow()

    fun update(progress: Int, stageTitle: String, modeLabel: String, isProcessing: Boolean = true) {
        _status.value = ProcessingStatus(
            isProcessing = isProcessing,
            progress = progress.coerceIn(0, 100),
            stageTitle = stageTitle,
            modeLabel = modeLabel
        )
    }

    fun markCompleted(uri: Uri?, message: String) {
        if (uri != null) {
            _lastSavedUri.value = uri
        }
        _lastSavedMessage.value = message
        _status.value = ProcessingStatus(
            isProcessing = false,
            progress = 100,
            stageTitle = "Saved!",
            modeLabel = ""
        )
    }

    fun markIdle() {
        _status.value = ProcessingStatus(isProcessing = false, progress = 0)
    }

    fun clearToastMessage() {
        _lastSavedMessage.value = null
    }
}
