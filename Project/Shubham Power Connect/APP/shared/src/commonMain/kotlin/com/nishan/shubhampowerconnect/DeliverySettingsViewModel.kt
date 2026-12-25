package com.nishan.shubhampowerconnect

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

/** Delivery settings form state: the text fields, loading and save result. */
data class DeliverySettingsUiState(
    val rateText: String = "",
    val minFeeText: String = "",
    val latitudeText: String = "",
    val longitudeText: String = "",
    val boundaryText: String = "",
    val version: Int = 1,
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null,
)

@Serializable
private data class DeliverySettingsDraft(
    val rateText: String = "",
    val minFeeText: String = "",
    val latitudeText: String = "",
    val longitudeText: String = "",
    val boundaryText: String = "",
)

/**
 * Admin delivery configuration. It loads the saved row, validates the form and
 * saves through `update_delivery_settings`, which checks the admin role.
 */
class DeliverySettingsViewModel(
    private val adminUid: String,
    private val draftStorage: DraftStorage? = null,
) : ViewModel() {
    private val _uiState = MutableStateFlow(DeliverySettingsUiState())
    val uiState: StateFlow<DeliverySettingsUiState> = _uiState.asStateFlow()
    private val draftKey: String = "delivery_settings_$adminUid"

    init {
        load()
    }

    fun load() = loadPage(useDraft = true)

    /** Reloads the saved values from the server and drops any local draft. */
    fun reload() {
        clearDraft()
        loadPage(useDraft = false)
    }

    private fun loadPage(useDraft: Boolean) {
        _uiState.update {
            it.copy(isLoading = true, errorMessage = null, successMessage = null)
        }
        viewModelScope.launch {
            when (val result = DeliveryRepository.loadSettings(adminUid)) {
                is AppResult.Success -> {
                    val settings = result.value
                    val draft = if (useDraft && draftStorage != null) {
                        DraftStore.load<DeliverySettingsDraft>(draftStorage, draftKey)
                    } else {
                        null
                    }
                    _uiState.update {
                        it.copy(
                            rateText = draft?.rateText ?: formatPrice(settings.ratePerKm),
                            minFeeText = draft?.minFeeText ?: formatPrice(settings.minimumFee),
                            latitudeText = draft?.latitudeText
                                ?: formatSettingsCoordinate(settings.businessLatitude),
                            longitudeText = draft?.longitudeText
                                ?: formatSettingsCoordinate(settings.businessLongitude),
                            boundaryText = draft?.boundaryText ?: settings.valleyBoundary
                                .filter { point -> point.size >= 2 }
                                .joinToString("\n") { point ->
                                    "${formatSettingsCoordinate(point[0])}, " +
                                        formatSettingsCoordinate(point[1])
                                },
                            version = settings.version,
                            isLoading = false,
                            errorMessage = null,
                        )
                    }
                }
                is AppResult.Failure -> _uiState.update {
                    it.copy(isLoading = false, errorMessage = result.error.message)
                }
            }
        }
    }

    fun onRateChange(text: String) {
        _uiState.update { it.copy(rateText = filterDecimal(text, 10)) }
        saveDraft()
    }

    fun onMinFeeChange(text: String) {
        _uiState.update { it.copy(minFeeText = filterDecimal(text, 10)) }
        saveDraft()
    }

    fun onLatitudeChange(text: String) {
        _uiState.update { it.copy(latitudeText = filterCoordinate(text)) }
        saveDraft()
    }

    fun onLongitudeChange(text: String) {
        _uiState.update { it.copy(longitudeText = filterCoordinate(text)) }
        saveDraft()
    }

    fun onBoundaryChange(text: String) {
        _uiState.update { it.copy(boundaryText = text) }
        saveDraft()
    }

    private fun saveDraft() {
        val storage = draftStorage ?: return
        val state = _uiState.value
        DraftStore.save(
            storage,
            draftKey,
            DeliverySettingsDraft(
                rateText = state.rateText,
                minFeeText = state.minFeeText,
                latitudeText = state.latitudeText,
                longitudeText = state.longitudeText,
                boundaryText = state.boundaryText,
            ),
        )
    }

    private fun clearDraft() {
        val storage = draftStorage ?: return
        DraftStore.clear(storage, draftKey)
    }

    fun save() {
        val state = _uiState.value
        if (state.isSaving) return
        val rate = state.rateText.trim().toDoubleOrNull()
        val minFee = state.minFeeText.trim().toDoubleOrNull()
        val latitude = state.latitudeText.trim().toDoubleOrNull()
        val longitude = state.longitudeText.trim().toDoubleOrNull()
        val boundary = parseValleyBoundary(state.boundaryText)
        val validation = when {
            rate == null || rate < 0 -> "Enter a delivery rate of 0 or more."
            minFee == null || minFee < 0 -> "Enter a minimum delivery fee of 0 or more."
            latitude == null || longitude == null ||
                latitude < -90 || latitude > 90 ||
                longitude < -180 || longitude > 180 ||
                (latitude == 0.0 && longitude == 0.0) ->
                "Enter a valid headquarters latitude and longitude."
            boundary == null ->
                "Enter at least 3 valley points, one per line as latitude, longitude."
            else -> null
        }
        if (validation != null) {
            _uiState.update { it.copy(errorMessage = validation, successMessage = null) }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(isSaving = true, errorMessage = null, successMessage = null)
            }
            val result = DeliveryRepository.updateSettings(
                adminUid = adminUid,
                ratePerKm = rate!!,
                minimumFee = minFee!!,
                businessLatitude = latitude!!,
                businessLongitude = longitude!!,
                valleyBoundary = boundary!!,
                expectedVersion = state.version,
            )
            when (result) {
                is AppResult.Success -> {
                    clearDraft()
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            version = it.version + 1,
                            successMessage = "Delivery settings saved.",
                        )
                    }
                }
                is AppResult.Failure -> _uiState.update {
                    it.copy(isSaving = false, errorMessage = result.error.message)
                }
            }
        }
    }
}

/** Keeps digits and at most one decimal point, with a length limit. */
private fun filterDecimal(text: String, maxLength: Int): String {
    var cleaned = text.filter { it in '0'..'9' || it == '.' }
    val dot = cleaned.indexOf('.')
    if (dot >= 0) {
        cleaned = cleaned.substring(0, dot + 1) +
            cleaned.substring(dot + 1).replace(".", "")
    }
    return cleaned.take(maxLength)
}

/** Allows a leading minus sign for coordinates, plus digits and one dot. */
private fun filterCoordinate(text: String): String {
    val negative = text.trimStart().startsWith("-")
    val cleaned = filterDecimal(text.replace("-", ""), 12)
    return if (negative) "-$cleaned" else cleaned
}

/** `27.69` style text for a coordinate without trailing zeros. */
private fun formatSettingsCoordinate(value: Double): String =
    value.toString().trimEnd('0').trimEnd('.')

/**
 * Parses the boundary text box. Every non-blank line must hold one
 * "latitude, longitude" pair in range. Returns null when the list is invalid.
 */
private fun parseValleyBoundary(text: String): List<List<Double>>? {
    val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
    if (lines.size < 3) return null
    val points = mutableListOf<List<Double>>()
    for (line in lines) {
        val parts = line.split(",", " ").filter { it.isNotBlank() }
        if (parts.size != 2) return null
        val latitude = parts[0].toDoubleOrNull() ?: return null
        val longitude = parts[1].toDoubleOrNull() ?: return null
        if (latitude < -90 || latitude > 90 || longitude < -180 || longitude > 180) return null
        points.add(listOf(latitude, longitude))
    }
    return points
}
