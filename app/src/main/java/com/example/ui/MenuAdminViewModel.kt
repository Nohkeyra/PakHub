package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.remote.DishAvailabilityDto
import com.example.data.remote.DishInputDto
import com.example.data.remote.OperationsApi
import com.example.data.remote.SuccessDto
import com.example.data.repository.AdminActionResult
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
    val error: AdminActionResult.Failure? = null,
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

    fun save(dish: MenuDish) = change(dish.id) { bearer ->
        val input = DishInputDto.from(dish)
        if (dish.id.isBlank()) addDish(input, bearer) else updateDish(dish.id, input, bearer)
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

    private companion object {
        const val ALL_DISHES = "*"
    }
}
