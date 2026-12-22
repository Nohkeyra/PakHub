package com.example.domain.model

import java.util.Locale

/** One row per order, in the column order of `src/lib/orderExport.ts`, for Excel and Google Sheets. */
fun ordersToCsv(orders: List<OrderRecord>): String {
    val columns: List<Pair<String, (OrderRecord) -> String>> = listOf(
        "Order ID" to { it.id },
        "Client Company" to { it.to },
        "Department" to { it.department.ifBlank { it.division } },
        "Contact Name" to { it.name },
        "Contact Email" to { it.email },
        "Contact Phone" to { it.contact },
        "Event Date" to { it.eventDateKey },
        "Venue/Address" to { it.location },
        "Pax Count" to { it.quantity.toString() },
        "Meal Types" to { it.meals.joinToString(", ") },
        "Preparation Type" to { it.preparationType },
        "Unit Prices" to { order ->
            order.prices.entries.joinToString("; ") { (meal, price) -> "$meal: RM ${twoDecimals(price)}" }
        },
        "Total Amount" to { "RM ${twoDecimals(it.totalAmount ?: 0.0)}" },
        "Status" to { it.rawStatus.uppercase(Locale.ROOT) },
        "Payment" to { if (it.isPaid) "PAID" else "UNPAID" },
        "Invoice Number" to { it.issuedInvoiceNumber.ifBlank { it.quoteNo } },
        "Event Time (MYT)" to { it.time },
        "Menu Items" to { it.menu },
        "Notes" to { it.notes },
    )
    val lines = listOf(columns.joinToString(",") { cell(it.first) }) +
        orders.map { order -> columns.joinToString(",") { cell(it.second(order).ifBlank { "-" }) } }
    // The byte order mark makes Excel read the file as UTF-8.
    return "\uFEFF" + lines.joinToString("\r\n")
}

private fun twoDecimals(value: Double) = String.format(Locale.ROOT, "%.2f", value)

private fun cell(value: String): String {
    // A leading = + - or @ would run as a formula in a spreadsheet. A lone dash is only "no value".
    val isFormula = value != "-" && value.isNotEmpty() && value[0] in "=+-@\t\r"
    return "\"" + (if (isFormula) "'$value" else value).replace("\"", "\"\"") + "\""
}
