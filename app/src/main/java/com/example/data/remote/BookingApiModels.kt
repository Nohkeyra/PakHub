package com.example.data.remote

import com.example.domain.booking.BookingDraft
import com.example.domain.booking.BookingEventType
import com.example.domain.booking.BookingPolicy
import com.example.domain.booking.MenuDish
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class MenuResponseDto(
    val items: List<MenuDish> = emptyList(),
    val isDefault: Boolean = false,
)

@JsonClass(generateAdapter = true)
data class CoordinatesDto(val lat: Double, val lng: Double)

/** Body of `POST /api/finance-email`. A blank [email] takes the saved one off. */
@JsonClass(generateAdapter = true)
data class FinanceEmailRequestDto(val email: String, val company: String, val lang: String, val resend: Boolean)

@JsonClass(generateAdapter = true)
data class FinanceEmailResponseDto(val financeEmail: String = "", val state: String = "")

/** Body of `POST /api/orders`. The server sets the owner, status, prices and numbers itself. */
@JsonClass(generateAdapter = true)
data class CreateOrderRequestDto(
    val to: String,
    val attn: String,
    val department: String,
    val name: String,
    val contact: String,
    val email: String,
    val eventDate: String,
    val time: String,
    val location: String,
    val locationDetails: String,
    val locationCoordinates: CoordinatesDto?,
    val billingAddress: String,
    val quantity: Int,
    val paxByMeal: Map<String, Int>?,
    val meals: List<String>,
    val menu: String,
    val preparationType: String,
    val notes: String,
    val lang: String,
    val dishes: List<MenuDish>,
    val customMenu: String,
    val userId: String,
    val delivery: String,
    val idempotencyKey: String,
) {
    companion object {
        fun from(draft: BookingDraft, uid: String, lang: String, idempotencyKey: String): CreateOrderRequestDto {
            val isOffice = draft.eventType == BookingEventType.OFFICE
            val perMeal = draft.meals.associate { it.apiKey to draft.paxFor(it) }
            val latitude = draft.latitude
            val longitude = draft.longitude
            return CreateOrderRequestDto(
                to = if (isOffice) draft.company.trim() else BookingPolicy.PRIVATE_EVENT_NAME,
                attn = if (isOffice) draft.attn.trim().ifBlank { draft.name.trim() } else draft.name.trim(),
                department = if (isOffice) draft.department.trim() else "",
                name = draft.name.trim(),
                contact = draft.phone.trim(),
                email = draft.email.trim(),
                eventDate = draft.date,
                time = draft.time,
                // An address typed before the customer chose to collect the food is not theirs to send.
                location = if (draft.isDelivery) draft.location.trim() else "",
                locationDetails = if (draft.isDelivery) draft.locationDetails.trim() else "",
                locationCoordinates = if (draft.isDelivery && latitude != null && longitude != null) {
                    CoordinatesDto(latitude, longitude)
                } else {
                    null
                },
                billingAddress = if (isOffice) draft.billingAddress.trim() else "",
                quantity = draft.quantity,
                paxByMeal = perMeal.takeIf { draft.usesPaxByMeal && it.values.toSet().size > 1 },
                meals = draft.meals.map { it.apiKey },
                menu = BookingPolicy.menuText(draft),
                preparationType = draft.servingStyle.apiValue,
                notes = draft.notes.trim(),
                lang = lang,
                dishes = draft.dishes.map { it.asOrdered() },
                customMenu = draft.customMenu.trim().takeUnless(BookingPolicy::isEmptyMenuTitle).orEmpty(),
                userId = uid,
                delivery = draft.delivery.apiValue,
                idempotencyKey = idempotencyKey,
            )
        }
    }
}

@JsonClass(generateAdapter = true)
data class CreateOrderResponseDto(
    val id: String? = null,
    val invoiceNo: String? = null,
    val duplicate: Boolean = false,
)

@JsonClass(generateAdapter = true)
data class SendQuotationRequestDto(val email: String, val name: String, val lang: String)

@JsonClass(generateAdapter = true)
data class SendQuotationResponseDto(val sentTo: String? = null)

@JsonClass(generateAdapter = true)
data class CustomerOrderActionRequestDto(val orderId: String)

@JsonClass(generateAdapter = true)
data class CustomerOrderActionResponseDto(val success: Boolean = false)

@JsonClass(generateAdapter = true)
data class LocationSuggestionDto(
    val id: String = "",
    val displayName: String = "",
    val title: String = "",
    val subtitle: String = "",
    val lat: Double,
    val lng: Double,
)

@JsonClass(generateAdapter = true)
data class LocationSearchResponseDto(val suggestions: List<LocationSuggestionDto> = emptyList())

@JsonClass(generateAdapter = true)
data class ReverseLocationDto(val displayName: String? = null)
