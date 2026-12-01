package com.udistrital.reciclajeppc.ui.screens.generator

import androidx.lifecycle.*
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.udistrital.reciclajeppc.AppContainer
import com.udistrital.reciclajeppc.core.constants.AppTexts
import com.udistrital.reciclajeppc.core.session.SessionManager
import com.udistrital.reciclajeppc.domain.model.*
import com.udistrital.reciclajeppc.domain.repository.RequestRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.UUID

data class QuantityInput(val mode: QuantityMode = QuantityMode.EXACT, val min: String = "", val max: String = "") {
    fun parse(type: MaterialType): MaterialQuantity? {
        val lower = min.trim().replace(',', '.').toDoubleOrNull() ?: return null
        val upper = if (mode == QuantityMode.RANGE)
            max.trim().replace(',', '.').toDoubleOrNull() ?: return null else lower
        return runCatching { MaterialQuantity(type, mode, lower, upper) }.getOrNull()
    }
}

data class CreateRequestUiState(
    val quantities: Map<MaterialType, QuantityInput> = emptyMap(),
    val address: String = "", val neighborhood: String = "", val notes: String = "",
    val latitude: String = "", val longitude: String = "",
    val flexible: Boolean = true, val date: String = "", val from: String = "", val until: String = "",
    val isSubmitting: Boolean = false, val isPublished: Boolean = false,
    val loading: Boolean = false, val error: String? = null
)

class CreateRequestViewModel(
    private val repository: RequestRepository,
    private val session: SessionManager,
    private val editId: String?
) : ViewModel() {
    private val state = MutableStateFlow(CreateRequestUiState(loading = editId != null))
    val uiState = state.asStateFlow()
    private val id = editId ?: UUID.randomUUID().toString()
    private var loaded: RecycleRequest? = null

    init {
        if (editId != null) viewModelScope.launch {
            val r = repository.observeRequest(editId).first()
            if (r == null || r.generatorId != session.currentUser.value?.id || r.status != RequestStatus.AVAILABLE) {
                state.value = CreateRequestUiState(error = AppTexts.REQUEST_CHANGED)
            } else {
                loaded = r
                val entries = r.quantities.associate { it.type to QuantityInput(it.mode, it.minimum.toString(), it.maximum.toString()) }
                val legacy = r.materials.associateWith {
                    QuantityInput(QuantityMode.APPROXIMATE, if (r.materials.size == 1) r.weightKg.toString() else "")
                }
                state.value = CreateRequestUiState(
                    quantities = entries.ifEmpty { legacy }, address = r.address, neighborhood = r.neighborhood,
                    latitude = r.coordinates?.latitude?.toString().orEmpty(), longitude = r.coordinates?.longitude?.toString().orEmpty(),
                    notes = r.notes, flexible = r.flexible, date = r.pickupDate, from = r.fromTime, until = r.untilTime
                )
            }
        }
    }

    fun update(value: CreateRequestUiState) { state.value = value.copy(error = null) }

    fun submit() {
        val s = state.value
        if (s.loading || s.isSubmitting || s.isPublished) return
        val uid = session.currentUser.value?.id ?: return
        val amounts = s.quantities.mapNotNull { (type, value) -> value.parse(type) }
        val lat = s.latitude.trim().replace(',', '.').toDoubleOrNull()
        val lon = s.longitude.trim().replace(',', '.').toDoubleOrNull()
        val point = if (lat != null && lon != null) runCatching { Coordinates(lat, lon) }.getOrNull() else null
        val error = when {
            editId != null && loaded == null -> AppTexts.REQUEST_CHANGED
            amounts.isEmpty() && s.quantities.isEmpty() -> AppTexts.ERR_MATERIAL
            amounts.size != s.quantities.size -> AppTexts.ERR_WEIGHT_INVALID
            s.address.isBlank() -> AppTexts.ERR_ADDRESS
            s.neighborhood.isBlank() -> AppTexts.ERR_NEIGHBORHOOD
            point == null -> AppTexts.COORDINATES_REQUIRED
            !s.flexible && (s.date.isBlank() || s.from.isBlank() || s.until <= s.from) -> AppTexts.BAD_SCHEDULE
            else -> null
        }
        if (error != null) { state.value = s.copy(error = error); return }
        val request = RecycleRequest(id, uid, amounts.first().type, amounts.sumOf { it.estimatedKg },
            s.address.trim(), s.neighborhood.trim(), if (s.flexible) "" else "${s.date} · ${s.from}–${s.until}",
            s.notes.trim(), RequestStatus.AVAILABLE, extraMaterials = amounts.drop(1).map { it.type },
            quantities = amounts, coordinates = point, flexible = s.flexible,
            pickupDate = if (s.flexible) "" else s.date, fromTime = if (s.flexible) "" else s.from,
            untilTime = if (s.flexible) "" else s.until)
        state.value = s.copy(isSubmitting = true, error = null)
        viewModelScope.launch {
            try {
                if (editId == null) repository.createRequest(request) else repository.editRequest(request)
                state.value = s.copy(isPublished = true)
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { state.value = s.copy(error = AppTexts.WRITE_FAILED) }
        }
    }

    companion object {
        fun factory(container: AppContainer, editId: String?) = viewModelFactory {
            initializer { CreateRequestViewModel(container.requestRepository, container.sessionManager, editId) }
        }
    }
}
