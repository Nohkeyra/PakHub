package com.example.domain.booking

import com.example.domain.billing.FinanceEmail
import java.util.Locale

/** The address of a saved company ("Name, address"), or blank when it has none. */
fun savedCompanyAddress(company: String): String =
    if (company in SAVED_COMPANIES) company.substringAfter(',', "").trim() else ""

/**
 * The draft with another company. A saved company brings its own billing address, and takes the one
 * of the last company away; an address typed by hand always stays.
 */
fun BookingDraft.withCompany(name: String): BookingDraft {
    val last = savedCompanyAddress(company)
    val address = when {
        isBillingAddressTyped && billingAddress.isNotBlank() -> billingAddress
        name in SAVED_COMPANIES -> savedCompanyAddress(name)
        last.isNotBlank() && last == billingAddress.trim() -> ""
        else -> billingAddress
    }
    // A finance address filled in for one company never receives another company's invoice.
    val isOtherCompany = financeEmailCompany.isNotBlank() && !sameCompany(name, financeEmailCompany)
    return copy(company = name, billingAddress = address, financeEmail = if (isOtherCompany) "" else financeEmail)
}

private fun companyKey(company: String) = company.trim().replace(Regex("\\s+"), " ").uppercase(Locale.ROOT)

fun sameCompany(a: String, b: String): Boolean = companyKey(a).isNotBlank() && companyKey(a) == companyKey(b)

/**
 * The billing address of a sent order when the profile should keep it: only for the profile's own
 * company, and only when it is new. Otherwise null.
 */
fun billingAddressToKeep(orderCompany: String, orderAddress: String, profileCompany: String, profileAddress: String): String? {
    val address = orderAddress.trim()
    val isOwn = profileCompany.isBlank() || sameCompany(profileCompany, orderCompany)
    return address.takeIf { it.isNotBlank() && isOwn && it != profileAddress.trim() }
}

/** The finance address of a sent order when the profile should keep it, by the same rule. */
fun financeEmailToKeep(orderCompany: String, orderEmail: String, profileCompany: String, profileEmail: String): String? {
    val email = FinanceEmail.normalize(orderEmail)
    val isOwn = profileCompany.isBlank() || sameCompany(profileCompany, orderCompany)
    return email.takeIf { it.isNotBlank() && isOwn && it != FinanceEmail.normalize(profileEmail) }
}
