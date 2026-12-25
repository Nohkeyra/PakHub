package com.example.domain.model

import com.example.data.repository.MapPoint

/** What the person confirmed on the map. The pin and the name go into the form together. */
data class PickedPlace(val point: MapPoint, val name: String? = null, val address: String? = null) {
    /** The name first, as people say it, then the address, unless the address already says the name. */
    val text: String?
        get() = when {
            name.isNullOrBlank() -> address?.ifBlank { null }
            address.isNullOrBlank() -> name
            address.contains(name, ignoreCase = true) -> address
            else -> "$name, $address"
        }?.take(MAX_LOCATION)

    private companion object {
        const val MAX_LOCATION = 500
    }
}
