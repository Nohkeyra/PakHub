package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.remote.DishAvailabilityDto
import com.example.data.remote.DishInputDto
import com.example.data.remote.DishPhotoDto
import com.example.data.remote.OperationsApi
import com.example.data.remote.SuccessDto
import com.example.data.repository.AdminActionResult
import com.example.data.repository.FailureKind
import com.example.data.repository.asChange
import com.example.di.AppContainer
import com.example.domain.booking.MenuDish
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.Response

data class MenuAdminUiState(
    val dishes: List<MenuDish> = emptyList(),
    val isLoading: Boolean = true,
    /** The live menu did not load. Editing the built-in copy could undo newer changes. */
    val isOffline: Boolean = false,
    val busyDishId: String? = null,
    /** The dish whose form is open. It stays open until the server has the dish; a new one has no id. */
    val editing: MenuDish? = null,
    val error: AdminActionResult.Failure? = null,
    val isPictureBusy: Boolean = false,
    /** The address of a picture that was just uploaded, until the open form has taken it. */
    val newPicture: String? = null,
    val pictureError: AdminActionResult.Failure? = null,
    /** How many dishes the last repair gave a picture. */
    val repaired: Int? = null,
)

class MenuAdminViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(MenuAdminUiState())
    val state: StateFlow<MenuAdminUiState> = _state.asStateFlow()

    init {
        reload()
    }

    fun reload() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true) }
            val loaded = container.bookingRepository.loadMenu()
            _state.update {
                it.copy(
                    dishes = loaded.dishes.sortedBy { dish -> dish.nameBm.lowercase() },
                    isLoading = false,
                    isOffline = loaded.isFallback,
                )
            }
        }
    }

    fun setAvailable(dish: MenuDish, available: Boolean) = change(dish.id) { bearer ->
        setDishAvailable(dish.id, DishAvailabilityDto(available), bearer)
    }

    /** Null closes the form. */
    fun edit(dish: MenuDish?) = _state.update { it.copy(editing = dish, error = null, repaired = null, newPicture = null, pictureError = null) }

    /** [read] gives the chosen picture in base64, or null when it cannot be read. */
    fun uploadPicture(read: suspend () -> String?) {
        if (_state.value.isPictureBusy) return
        val form = _state.value.editing ?: return
        _state.update { it.copy(isPictureBusy = true, newPicture = null, pictureError = null) }
        viewModelScope.launch {
            val photo = read()
            val result = if (photo == null) {
                AdminActionResult.Failure("unreadable", 422, code = "unreadable")
            } else {
                container.authedCaller.call { container.operationsApi.addDishPicture(DishPhotoDto(photo), it) }
            }
            _state.update {
                // Another dish may have been opened meanwhile; its form does not take this picture.
                if (it.editing != form) return@update it.copy(isPictureBusy = false)
                it.copy(
                    isPictureBusy = false,
                    newPicture = (result as? AdminActionResult.Success)?.value?.image,
                    pictureError = result as? AdminActionResult.Failure,
                )
            }
        }
    }

    fun pictureTaken() = _state.update { it.copy(newPicture = null) }

    fun save(dish: MenuDish) {
        if (_state.value.busyDishId != null) return
        val before = _state.value.dishes
        _state.update { it.copy(busyDishId = dish.id, error = null, repaired = null) }
        viewModelScope.launch {
            val input = DishInputDto.from(dish)
            val result = container.authedCaller.call { bearer ->
                container.operationsApi.run { if (dish.id.isBlank()) addDish(input, bearer) else updateDish(dish.id, input, bearer) }
            }
            var failure = (result as? AdminActionResult.Failure)?.asChange()
            if (failure?.kind == FailureKind.UNCERTAIN) {
                // Sending a new dish again could add it twice, so the live menu decides.
                val live = container.bookingRepository.loadMenu().takeUnless { it.isFallback }?.dishes
                if (live != null) failure = if (hasDish(live, dish, before)) null else failure.copy(kind = FailureKind.NO_ANSWER)
            }
            _state.update { it.copy(busyDishId = null, error = failure, editing = if (failure == null) null else it.editing) }
            if (failure == null) reload()
        }
    }

    fun delete(dish: MenuDish) = change(dish.id) { bearer -> deleteDish(dish.id, bearer) }

    fun repairPictures() {
        if (_state.value.busyDishId != null) return
        _state.update { it.copy(busyDishId = ALL_DISHES, error = null, repaired = null) }
        viewModelScope.launch {
            val result = container.authedCaller.call { container.operationsApi.repairDishPictures(it) }
            _state.update {
                it.copy(
                    busyDishId = null,
                    error = (result as? AdminActionResult.Failure)?.asChange(),
                    repaired = (result as? AdminActionResult.Success)?.value?.repairedCount,
                )
            }
            if (result is AdminActionResult.Success) reload()
        }
    }

    private fun change(id: String, request: suspend OperationsApi.(String) -> Response<SuccessDto>) {
        if (_state.value.busyDishId != null) return
        _state.update { it.copy(busyDishId = id, error = null, repaired = null) }
        viewModelScope.launch {
            val result = container.authedCaller.call { container.operationsApi.request(it) }
            _state.update {
                it.copy(busyDishId = null, error = (result as? AdminActionResult.Failure)?.asChange())
            }
            if (result is AdminActionResult.Success) reload()
        }
    }

    companion object {
        private const val ALL_DISHES = "*"

        /** Whether [live] holds [sent]. A new dish must be one that was not there [before]. */
        fun hasDish(live: List<MenuDish>, sent: MenuDish, before: List<MenuDish>): Boolean {
            val input = DishInputDto.from(sent)
            if (sent.id.isNotBlank()) return live.any { it.id == sent.id && DishInputDto.from(it) == input }
            val known = before.map { it.id }.toSet()
            return live.any { it.id !in known && it.nameBm.trim() == input.nameBm && it.nameEn.trim() == input.nameEn }
        }
    }
}
