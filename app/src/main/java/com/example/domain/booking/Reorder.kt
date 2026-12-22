package com.example.domain.booking

import com.example.domain.model.OrderRecord

/**
 * Starts a new booking from an old order. Only dishes whose exact name is still on the menu
 * are restored; the date is left empty because it must be chosen again.
 */
object Reorder {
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
        val isPrivate = order.to.isBlank() || order.to == BookingPolicy.PRIVATE_EVENT_NAME
        return BookingDraft(
            eventType = if (isPrivate) BookingEventType.PRIVATE else BookingEventType.OFFICE,
            meals = meals,
            servingStyle = if (order.preparationType == "buffet") ServingStyle.BUFFET else ServingStyle.MEAL_BOX,
            pax = order.quantity.coerceIn(1, BookingPolicy.MAX_PAX),
            paxByMeal = meals.associateWith { order.paxByMeal[it.apiKey] ?: order.quantity }
                .takeIf { order.paxByMeal.isNotEmpty() && meals.size > 1 },
            dishes = dishesFrom(order.menu, menu),
            customMenu = order.customMenu,
            company = if (isPrivate) "" else order.to,
            department = order.department,
            attn = order.attn,
            billingAddress = order.billingAddress,
            name = order.name,
            phone = order.contact,
            email = order.email,
            time = order.time.ifBlank { "12:00" },
            location = order.location,
            locationDetails = order.locationDetails,
            latitude = order.latitude,
            longitude = order.longitude,
            delivery = if (order.isPickup) DeliveryMethod.PICKUP else DeliveryMethod.DELIVERY,
        )
    }

    private fun dishesFrom(menuText: String, menu: List<MenuDish>): List<MenuDish> =
        menuText.split(" | ").flatMap { section ->
            val label = section.substringBefore(": ", "").trim().lowercase()
            if (label !in SECTION_CATEGORY) return@flatMap emptyList()
            val category = SECTION_CATEGORY[label]
            section.substringAfter(": ").split(", ").mapNotNull { name ->
                menu.firstOrNull { dish ->
                    dish.available && (category == null || dish.category == category) &&
                        (dish.nameBm.equals(name.trim(), true) || dish.nameEn.equals(name.trim(), true))
                }
            }
        }.distinctBy { it.id }
}
