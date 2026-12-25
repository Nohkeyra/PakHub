package com.example.domain.booking

import com.squareup.moshi.JsonClass

enum class BookingEventType { OFFICE, PRIVATE }

/** [apiKey] is the meal key the server stores; [menuCategory] is the matching dish category. */
enum class BookingMeal(val apiKey: String, val menuCategory: String) {
    BREAKFAST("breakfast", "breakfast"),
    LUNCH("lunch", "lunch"),
    HI_TEA("hi_tea", "hi tea"),
}

enum class ServingStyle(val apiValue: String) { MEAL_BOX("meal_box"), BUFFET("buffet") }

enum class DeliveryMethod(val apiValue: String) { DELIVERY("delivery"), PICKUP("pickup") }

@JsonClass(generateAdapter = true)
data class MenuDish(
    val id: String,
    val nameEn: String = "",
    val nameBm: String = "",
    val descEn: String = "",
    val descBm: String = "",
    val price: Double = 0.0,
    val category: String = "",
    val suitability: String? = null,
    val available: Boolean = true,
    val image: String? = null,
) {
    fun name(english: Boolean): String =
        if (english) nameEn.ifBlank { nameBm } else nameBm.ifBlank { nameEn }

    fun description(english: Boolean): String =
        if (english) descEn.ifBlank { descBm } else descBm.ifBlank { descEn }

    val isDrink: Boolean get() = category == DRINKS

    companion object {
        const val DRINKS = "drinks"
    }
}

@JsonClass(generateAdapter = true)
data class BookingDraft(
    val eventType: BookingEventType? = null,
    val meals: List<BookingMeal> = emptyList(),
    val servingStyle: ServingStyle = ServingStyle.MEAL_BOX,
    val pax: Int = 50,
    /** Null means every meal has the same pax. */
    val paxByMeal: Map<BookingMeal, Int>? = null,
    val dishes: List<MenuDish> = emptyList(),
    val customMenu: String = "",
    val company: String = "",
    val department: String = "",
    val attn: String = "",
    val billingAddress: String = "",
    /** Typed by hand, so choosing another company leaves it alone. */
    val isBillingAddressTyped: Boolean = false,
    val name: String = "",
    val phone: String = "",
    val email: String = "",
    /** The finance office of the customer's department: invoices go there. */
    val financeEmail: String = "",
    /** The company it was filled in for; blank when typed by hand for this booking. */
    val financeEmailCompany: String = "",
    /** yyyy-MM-dd, Malaysia calendar. */
    val date: String = "",
    /** HH:mm, Malaysia time. */
    val time: String = "12:00",
    val location: String = "",
    val locationDetails: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val delivery: DeliveryMethod = DeliveryMethod.DELIVERY,
    val notes: String = "",
) {
    val isDelivery: Boolean get() = delivery == DeliveryMethod.DELIVERY

    val usesPaxByMeal: Boolean get() = paxByMeal != null && meals.size > 1

    /** Adds a dish and the meal it belongs to, so the menu shows it as chosen. */
    fun with(dish: MenuDish): BookingDraft {
        val meal = BookingMeal.entries.firstOrNull { it.menuCategory == dish.category }
        return copy(
            meals = if (meal == null || meal in meals) meals else meals + meal,
            dishes = if (dishes.any { it.id == dish.id }) dishes else dishes + dish,
        )
    }

    fun paxFor(meal: BookingMeal): Int = paxByMeal?.get(meal) ?: pax

    /** The order quantity: the largest pax when the meals differ. */
    val quantity: Int
        get() = if (usesPaxByMeal) meals.maxOf { paxFor(it) } else pax
}
