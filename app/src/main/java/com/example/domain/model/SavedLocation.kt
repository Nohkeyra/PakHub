package com.example.domain.model

/** A delivery address the user keeps in the profile. The web app reads and writes the same list. */
data class SavedLocation(
    val id: String = "",
    val label: String,
    val address: String,
    val details: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    /** The one offered first. Stored as `isDefault`, as in Pu. */
    val isMain: Boolean = false,
) {
    companion object {
        fun listFrom(raw: Any?): List<SavedLocation> = (raw as? List<*>).orEmpty().mapNotNull { entry ->
            val map = entry as? Map<*, *> ?: return@mapNotNull null
            fun text(key: String) = (map[key] as? String)?.trim().orEmpty()
            val address = text("address")
            if (text("id").isBlank() || address.isBlank()) return@mapNotNull null
            val pin = map["coordinates"] as? Map<*, *>
            SavedLocation(
                id = text("id"),
                label = text("label").ifBlank { address },
                address = address,
                details = text("details"),
                latitude = (pin?.get("lat") as? Number)?.toDouble(),
                longitude = (pin?.get("lng") as? Number)?.toDouble(),
                isMain = map["isDefault"] == true,
            )
        }.sortedByDescending { it.isMain }

        /**
         * Changes or adds one entry of the stored list. The other entries, and fields of this one
         * that only the web app knows, stay as they are.
         */
        fun put(raw: Any?, location: SavedLocation, newId: String): List<Any?> {
            // Only one address is the main one.
            val stored = (raw as? List<*>).orEmpty().map { entry ->
                if (location.isMain && entry is Map<*, *> && entry["isDefault"] == true) entry + ("isDefault" to false) else entry
            }
            val index = stored.indexOfFirst { location.id.isNotBlank() && (it as? Map<*, *>)?.get("id") == location.id }
            val old = (stored.getOrNull(index) as? Map<*, *>).orEmpty()
            val entry = old.toMutableMap<Any?, Any?>()
            entry["id"] = if (index >= 0) location.id else newId
            entry["label"] = location.label.trim()
            entry["address"] = location.address.trim()
            entry.remove("details")
            location.details.trim().takeIf { it.isNotBlank() }?.let { entry["details"] = it }
            if (location.isMain) entry["isDefault"] = true else if (old["isDefault"] == true) entry["isDefault"] = false
            // A pin belongs to the address it was set for.
            if (old["address"] != entry["address"]) entry.remove("coordinates")
            return if (index >= 0) stored.toMutableList().also { it[index] = entry } else stored + entry
        }

        fun remove(raw: Any?, id: String): List<Any?> =
            (raw as? List<*>).orEmpty().filterNot { (it as? Map<*, *>)?.get("id") == id }
    }
}
