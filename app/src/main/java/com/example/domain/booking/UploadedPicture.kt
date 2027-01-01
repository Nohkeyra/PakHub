package com.example.domain.booking

/**
 * A dish picture the owner uploaded. Everything needed to open it travels in its own address, the same as in Pu
 * (uploadedPicture.ts): `/api/menu-pictures/<id>/menu.webp?rim=1017&of=1365&has=flour,egg_raw` (`pours=1` for a drink).
 */
data class UploadedPicture(
    val id: String,
    /** The row where the plate, bowl or glass begins, and how many rows the picture has. */
    val rim: Int,
    val height: Int,
    val pours: Boolean = false,
    /** What a guest may be allergic to. */
    val has: List<String> = emptyList(),
) {
    val path: String
        get() = "$FOLDER$id/menu.webp?rim=$rim&of=$height" + (if (pours) "&pours=1" else "") +
            (if (has.isEmpty()) "" else "&has=" + has.joinToString(","))

    /** The same picture with everything in the air. */
    val explodedPath get() = "$FOLDER$id/exploded.webp"

    companion object {
        const val FOLDER = "/api/menu-pictures/"

        /** What the form offers to tick, in this order, as in Pu. */
        val ALLERGENS = listOf("prawns", "belacan", "squid", "cockles", "fish", "egg_raw", "peanuts", "cashews", "milk", "flour", "sesame", "light_soy")

        private val ADDRESS = Regex("^/api/menu-pictures/([a-f0-9]{24})/menu\\.webp\\?([^#\\s]{1,400})$")
        private val NAME = Regex("^[a-z_]{2,30}$")

        fun read(path: String?): UploadedPicture? {
            val (id, query) = path?.let(ADDRESS::find)?.destructured ?: return null
            val asked = query.split('&').associate { it.substringBefore('=') to it.substringAfter('=', "") }
            val rim = asked["rim"]?.toIntOrNull() ?: return null
            val height = asked["of"]?.toIntOrNull() ?: return null
            if (height !in 64..2000 || rim !in 0..height - 16) return null
            return UploadedPicture(id, rim, height, asked["pours"] == "1", asked["has"].orEmpty().split(',').filter(NAME::matches))
        }
    }
}
