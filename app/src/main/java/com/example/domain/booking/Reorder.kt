package com.example.domain.booking

import com.example.domain.model.OrderRecord

/**
 * Starts a new booking from an old order. The date and the notes were about the old day, so they
 * are left empty.
 */
object Reorder {
    private const val OTHER = "menu lain"
    private val SECTION_CATEGORY = mapOf(
        "sarapan" to "breakfast",
        "tengahari" to "lunch",
        "hi tea" to "hi tea",
        "minuman" to MenuDish.DRINKS,
        "lauk utama" to null,
    )

    fun draftFrom(order: OrderRecord, menu: List<MenuDish>): BookingDraft {
        val meals = BookingMeal.entries.filter { meal ->
            order.meals.any { it == meal.apiKey || (meal == BookingMeal.HI_TEA && it in setOf("tea_break", "hi_tea_break")) }
        }
        val (dishes, customMenu) = menuFrom(order, menu)
        val isPrivate = order.to.isBlank() || order.to == BookingPolicy.PRIVATE_EVENT_NAME
        return BookingDraft(
            eventType = if (isPrivate) BookingEventType.PRIVATE else BookingEventType.OFFICE,
            meals = meals,
            servingStyle = if (order.preparationType == "buffet") ServingStyle.BUFFET else ServingStyle.MEAL_BOX,
            pax = order.quantity.coerceIn(1, BookingPolicy.MAX_PAX),
            paxByMeal = meals.associateWith { order.paxByMeal[it.apiKey] ?: order.quantity }
                .takeIf { order.paxByMeal.isNotEmpty() && meals.size > 1 },
            dishes = dishes,
            customMenu = customMenu,
            company = if (isPrivate) "" else order.to,
            department = order.department,
            attn = order.attn,
            billingAddress = order.billingAddress,
            name = order.name,
            phone = order.contact,
            email = order.email,
            financeEmail = if (isPrivate) "" else order.financeEmail,
            financeEmailCompany = if (isPrivate) "" else order.to,
            time = order.time.ifBlank { "12:00" },
            location = order.location,
            locationDetails = order.locationDetails,
            latitude = order.latitude,
            longitude = order.longitude,
            delivery = if (order.isPickup) DeliveryMethod.PICKUP else DeliveryMethod.DELIVERY,
        )
    }

    /**
     * The dishes still on the menu, and as text what is not: the restaurant may still cook it, and
     * the customer sees what would be missing.
     */
    private fun menuFrom(order: OrderRecord, menu: List<MenuDish>): Pair<List<MenuDish>, String> {
        val dishes = mutableListOf<MenuDish>()
        val asked = mutableListOf<String>()
        val missing = mutableListOf<String>()
        order.menu.split("|").map { it.trim() }.filterNot { it.isBlank() || BookingPolicy.isEmptyMenuTitle(it) }.forEach { section ->
            val label = section.substringBefore(": ", "").trim().lowercase()
            when (label) {
                OTHER -> asked += section.substringAfter(": ").trim()
                in SECTION_CATEGORY -> {
                    val category = SECTION_CATEGORY[label]
                    section.substringAfter(": ").split(", ").map { it.trim() }.filter { it.isNotBlank() }.forEach { name ->
                        val dish = menu.firstOrNull {
                            it.available && (category == null || it.category == category) &&
                                (it.nameBm.equals(name, true) || it.nameEn.equals(name, true))
                        }
                        if (dish != null) dishes += dish else missing += name
                    }
                }
                else -> missing += section
            }
        }
        if (asked.isEmpty()) asked += order.customMenu.trim()
        val text = (asked + missing).filterNot { it.isBlank() || BookingPolicy.isEmptyMenuTitle(it) }.distinctBy { it.lowercase() }
        return dishes.distinctBy { it.id } to text.joinToString(", ")
    }
}
