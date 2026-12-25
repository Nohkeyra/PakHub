package com.example.domain.booking

/**
 * Pieces per person of a dish counted by the piece (kuih), the same as `src/lib/dishPcs.ts` in Pu.
 * The number travels in the name, "Kuih Muih Campur (4 pcs per pax)", so every document and older app shows it.
 */
object DishPcs {
    val RANGE = 1..10
    private val IN_NAME = Regex("^(.*\\S)\\s*\\((\\d{1,2}) pcs per pax\\)$", RegexOption.IGNORE_CASE)

    fun nameWith(name: String, pcs: Int?): String = if (name.isNotBlank() && pcs in RANGE) "$name ($pcs pcs per pax)" else name

    /** The reverse of [nameWith], for ordering the same menu again. */
    fun split(text: String): Pair<String, Int?> {
        val found = IN_NAME.find(text.trim()) ?: return text to null
        val pcs = found.groupValues[2].toInt()
        return if (pcs in RANGE) found.groupValues[1] to pcs else text to null
    }

    /**
     * A server from before this function says of no dish that it is counted by the piece.
     * The menu shipped with the app then says which dishes are.
     */
    fun mark(menu: List<MenuDish>, bundled: List<MenuDish>): List<MenuDish> {
        if (menu.any { it.pricePcs != null }) return menu
        val pieces = bundled.associate { it.id to it.pricePcs }
        return menu.map { it.copy(pricePcs = pieces[it.id]) }
    }
}
