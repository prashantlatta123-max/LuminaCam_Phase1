package com.luminacam.pro.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.luminacam.pro.model.*
import com.luminacam.pro.service.PendingPhotoJob
import com.luminacam.pro.service.ProcessingForegroundService
import com.luminacam.pro.service.ProcessingStateBus
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class CameraUiState(
    val activeMode: CameraMode = CameraMode.PHOTO,
    val flash: FlashSetting = FlashSetting.OFF,
    val timer: TimerSetting = TimerSetting.OFF,
    val aspectRatio: AspectRatioOption = AspectRatioOption.RATIO_3_4,
    val hdrMode: HdrMode = HdrMode.AUTO,
    val activeLensLabel: String = "1x",
    val isFrontCamera: Boolean = false,
    val showSettings: Boolean = false,
    val showQuickFilterBar: Boolean = false,
    val activePortraitTab: PortraitPanelTab = PortraitPanelTab.NONE,
    val portraitConfig: PortraitConfig = PortraitConfig(),
    val settings: AppSettings = AppSettings(),
    val diagnostics: CameraHardwareDiagnostics = CameraHardwareDiagnostics(),
    val countdownSeconds: Int = 0,
    val toastMessage: String? = null
)

class CameraViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(CameraUiState())
    val uiState: StateFlow<CameraUiState> = _uiState.asStateFlow()

    val processingStatus: StateFlow<ProcessingStatus> = ProcessingStateBus.status
    val lastSavedUri: StateFlow<Uri?> = ProcessingStateBus.lastSavedUri

    init {
        viewModelScope.launch {
            ProcessingStateBus.lastSavedMessage.collect { msg ->
                if (msg != null) {
                    showToast(msg)
                    ProcessingStateBus.clearToastMessage()
                }
            }
        }
    }

    fun updateDiagnostics(diag: CameraHardwareDiagnostics) {
        _uiState.update { it.copy(diagnostics = diag) }
    }

    fun selectMode(mode: CameraMode) {
        _uiState.update {
            it.copy(
                activeMode = mode,
                activePortraitTab = PortraitPanelTab.NONE,
                showQuickFilterBar = false
            )
        }
    }

    fun cycleFlash() {
        val next = when (_uiState.value.flash) {
            FlashSetting.OFF -> FlashSetting.AUTO
            FlashSetting.AUTO -> FlashSetting.ON
            FlashSetting.ON -> FlashSetting.OFF
        }
        _uiState.update { it.copy(flash = next) }
    }

    fun cycleTimer() {
        val next = when (_uiState.value.timer) {
            TimerSetting.OFF -> TimerSetting.THREE
            TimerSetting.THREE -> TimerSetting.TEN
            TimerSetting.TEN -> TimerSetting.OFF
        }
        _uiState.update { it.copy(timer = next) }
    }

    fun cycleAspectRatio() {
        val next = when (_uiState.value.aspectRatio) {
            AspectRatioOption.RATIO_3_4 -> AspectRatioOption.RATIO_9_16
            AspectRatioOption.RATIO_9_16 -> AspectRatioOption.RATIO_1_1
            AspectRatioOption.RATIO_1_1 -> AspectRatioOption.RATIO_3_4
        }
        _uiState.update { it.copy(aspectRatio = next) }
    }

    fun cycleHdr() {
        val next = when (_uiState.value.hdrMode) {
            HdrMode.AUTO -> HdrMode.ON
            HdrMode.ON -> HdrMode.OFF
            HdrMode.OFF -> HdrMode.AUTO
        }
        _uiState.update { it.copy(hdrMode = next) }
    }

    fun setLensLabel(label: String) {
        _uiState.update { it.copy(activeLensLabel = label) }
    }

    fun toggleFrontCamera() {
        _uiState.update {
            it.copy(
                isFrontCamera = !it.isFrontCamera,
                activeLensLabel = "1x"
            )
        }
    }

    fun openSettings(open: Boolean) {
        _uiState.update { it.copy(showSettings = open) }
    }

    fun toggleQuickFilterBar() {
        _uiState.update { it.copy(showQuickFilterBar = !it.showQuickFilterBar) }
    }

    fun togglePortraitTab(tab: PortraitPanelTab) {
        _uiState.update {
            val next = if (it.activePortraitTab == tab) PortraitPanelTab.NONE else tab
            it.copy(activePortraitTab = next)
        }
    }

    fun selectFocalLength(preset: FocalLengthPreset) {
        _uiState.update {
            it.copy(
                portraitConfig = it.portraitConfig.copy(
                    focalLength = preset,
                    bokehLens = preset.defaultLens
                )
            )
        }
    }

    fun selectBokehLens(lens: ZeissBokehLens) {
        _uiState.update {
            it.copy(portraitConfig = it.portraitConfig.copy(bokehLens = lens))
        }
    }

    fun setAperture(fStop: Float) {
        _uiState.update {
            it.copy(portraitConfig = it.portraitConfig.copy(apertureFStop = fStop.coerceIn(0.95f, 16.0f)))
        }
    }

    fun toggleCineFlare() {
        _uiState.update {
            it.copy(portraitConfig = it.portraitConfig.copy(cineFlareEnabled = !it.portraitConfig.cineFlareEnabled))
        }
    }

    fun selectColorStyle(style: VivoColorStyle) {
        _uiState.update {
            it.copy(portraitConfig = it.portraitConfig.copy(colorStyle = style))
        }
    }

    fun toggleRawLighting() {
        _uiState.update {
            val next = !it.portraitConfig.rawLighting
            it.copy(portraitConfig = it.portraitConfig.copy(rawLighting = next))
        }
    }

    fun setShadowTone(value: Float) {
        _uiState.update {
            it.copy(portraitConfig = it.portraitConfig.copy(shadowTone = value.coerceIn(0f, 1f)))
        }
    }

    fun selectAuraFill(mode: AuraFillMode) {
        _uiState.update {
            it.copy(portraitConfig = it.portraitConfig.copy(auraFill = mode))
        }
    }

    fun setRetouchStrength(strength: Int) {
        _uiState.update {
            it.copy(portraitConfig = it.portraitConfig.copy(retouchStrength = strength.coerceIn(0, 100)))
        }
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        _uiState.update { it.copy(settings = transform(it.settings)) }
    }

    fun canTakeShot(): Boolean {
        val state = _uiState.value
        val proc = processingStatus.value
        if (proc.isProcessing && state.settings.waitForPortraitLock) {
            showToast("Processing ${proc.progress}% — Wait for completion")
            return false
        }
        return true
    }

    fun requestShutter(onFireCamera: () -> Unit) {
        if (!canTakeShot()) return
        val timerSec = _uiState.value.timer.seconds
        if (timerSec <= 0) {
            onFireCamera()
        } else {
            viewModelScope.launch {
                for (sec in timerSec downTo 1) {
                    _uiState.update { it.copy(countdownSeconds = sec) }
                    delay(1000)
                }
                _uiState.update { it.copy(countdownSeconds = 0) }
                onFireCamera()
            }
        }
    }

    fun enqueueCapturedFile(tempFile: File, isFront: Boolean) {
        val state = _uiState.value
        ProcessingForegroundService.enqueue(
            getApplication(),
            PendingPhotoJob(
                tempJpegPath = tempFile.absolutePath,
                mode = state.activeMode,
                hdrMode = state.hdrMode,
                portraitConfig = state.portraitConfig,
                settings = state.settings,
                isFrontCamera = isFront
            )
        )
    }

    fun showToast(msg: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(toastMessage = msg) }
            delay(2400)
            _uiState.update { if (it.toastMessage == msg) it.copy(toastMessage = null) else it }
        }
    }
}
