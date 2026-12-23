package com.example.domain.booking

/** Which dishes travel in a paper bowl instead of a box. Copied from `cateringTableLayout.ts` in Pu. */
object BoxPacking {
    private val BOWL_DISHES = setOf(
        "asam_laksa", "laksa_johor", "mee_kari", "mee_rebus", "mee_soto",
        "mee_soto_ayam", "soto_ayam", "soto_ayam_nasi_impit", "lontong_singapore", "bubur_ayam",
        "asam_pedas", "kari_kambing", "masak_lemak_cili_api", "ayam_kurma", "pucuk_paku_masak_lemak",
    )
    private val GAPS = Regex("[\\s-]+")
    private val MEAL_ENDING = Regex("_(sarapan|petang)$")

    fun usesBowl(dish: MenuDish): Boolean = listOf(dish.id, dish.nameBm, dish.nameEn).any { name ->
        name.trim().lowercase().replace(GAPS, "_").replace(MEAL_ENDING, "") in BOWL_DISHES
    }
}
