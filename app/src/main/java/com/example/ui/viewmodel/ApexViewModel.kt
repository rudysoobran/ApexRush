package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.CarProgressEntity
import com.example.data.local.PlayerProfileEntity
import com.example.data.local.RaceRecordEntity
import com.example.data.remote.GitHubReleaseResolver
import com.example.data.repository.RaceFinishSummary
import com.example.data.repository.RacingRepository
import com.example.model.ControlMode
import com.example.model.ControllerMappingConfig
import com.example.model.RaceDifficulty
import com.example.model.RacingCatalog
import com.example.model.UpgradePart
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ApkResolveUiState {
    data object Idle : ApkResolveUiState
    data object Loading : ApkResolveUiState
    data class Success(val label: String, val isDirectApk: Boolean) : ApkResolveUiState
    data class Error(val message: String) : ApkResolveUiState
}

data class ApexUiState(
    val isReady: Boolean = false,
    val profile: PlayerProfileEntity = PlayerProfileEntity(),
    val carProgress: Map<String, CarProgressEntity> = emptyMap(),
    val records: List<RaceRecordEntity> = emptyList(),
    val feedbackMessage: String? = null,
    val apkResolveState: ApkResolveUiState = ApkResolveUiState.Idle,
    val controllerConfig: ControllerMappingConfig = ControllerMappingConfig()
)

class ApexViewModel(
    private val repository: RacingRepository
) : ViewModel() {

    private val feedbackFlow = MutableStateFlow<String?>(null)
    private val readyFlow = MutableStateFlow(false)
    private val apkResolveFlow = MutableStateFlow<ApkResolveUiState>(ApkResolveUiState.Idle)

    val uiState: StateFlow<ApexUiState> = combine(
        readyFlow,
        repository.profileFlow,
        repository.carProgressFlow,
        repository.raceRecordsFlow,
        feedbackFlow,
        apkResolveFlow
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val profile = values[1] as PlayerProfileEntity
        ApexUiState(
            isReady = values[0] as Boolean,
            profile = profile,
            carProgress = values[2] as Map<String, CarProgressEntity>,
            records = values[3] as List<RaceRecordEntity>,
            feedbackMessage = values[4] as String?,
            apkResolveState = values[5] as ApkResolveUiState,
            controllerConfig = ControllerMappingConfig.fromJsonString(profile.controllerConfigJson)
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ApexUiState()
    )

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
            readyFlow.value = true
        }
    }

    fun selectCar(carId: String) {
        viewModelScope.launch { repository.selectCar(carId) }
    }

    fun selectTrack(trackId: String) {
        viewModelScope.launch { repository.selectTrack(trackId) }
    }

    fun setControlMode(mode: ControlMode) {
        viewModelScope.launch { repository.setControlMode(mode) }
    }

    fun setDifficulty(difficulty: RaceDifficulty) {
        viewModelScope.launch { repository.setDifficulty(difficulty) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setHapticsEnabled(enabled) }
    }

    fun unlockCar(carId: String) {
        viewModelScope.launch {
            val success = repository.unlockCar(carId)
            val car = RacingCatalog.carById(carId)
            feedbackFlow.value = if (success) {
                "${car.name} unlocked and equipped!"
            } else {
                "Need ${car.unlockCost} CR to unlock ${car.name}"
            }
        }
    }

    fun upgradeCarPart(carId: String, part: UpgradePart) {
        viewModelScope.launch {
            val success = repository.upgradeCarPart(carId, part)
            feedbackFlow.value = if (success) {
                "${part.title} upgraded!"
            } else {
                "Insufficient credits for ${part.title}"
            }
        }
    }

    fun setCarLivery(carId: String, liveryId: String) {
        viewModelScope.launch { repository.setCarLivery(carId, liveryId) }
    }

    suspend fun recordRaceFinish(
        trackId: String,
        carId: String,
        difficulty: RaceDifficulty,
        position: Int,
        totalTimeMs: Long,
        bestLapMs: Long,
        topSpeedKmh: Int,
        driftScore: Int,
        takedowns: Int
    ): RaceFinishSummary {
        return repository.recordRaceFinish(
            trackId = trackId,
            carId = carId,
            difficulty = difficulty,
            position = position,
            totalTimeMs = totalTimeMs,
            bestLapMs = bestLapMs,
            topSpeedKmh = topSpeedKmh,
            driftScore = driftScore,
            takedowns = takedowns
        )
    }

    fun resolveAndSaveApkUrl(rawInput: String) {
        viewModelScope.launch {
            apkResolveFlow.value = ApkResolveUiState.Loading
            val result = GitHubReleaseResolver.resolveApkUrl(rawInput)
            result.fold(
                onSuccess = { resolved ->
                    repository.saveApkDownloadTarget(
                        repoInput = rawInput.trim(),
                        downloadUrl = resolved.downloadUrl
                    )
                    apkResolveFlow.value = ApkResolveUiState.Success(
                        label = resolved.label,
                        isDirectApk = resolved.isDirectApk
                    )
                },
                onFailure = { error ->
                    apkResolveFlow.value = ApkResolveUiState.Error(
                        error.message ?: "Unable to resolve GitHub release APK."
                    )
                }
            )
        }
    }

    fun updateControllerConfig(config: ControllerMappingConfig) {
        viewModelScope.launch {
            repository.saveControllerConfig(config)
        }
    }

    fun updateTvMirrorSettings(cleanHud: Boolean, presentationEnabled: Boolean) {
        viewModelScope.launch {
            repository.saveTvMirrorSettings(cleanHud = cleanHud, presentationEnabled = presentationEnabled)
        }
    }

    fun clearFeedback() {
        feedbackFlow.value = null
    }

    class Factory(private val repository: RacingRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ApexViewModel(repository) as T
        }
    }
}
