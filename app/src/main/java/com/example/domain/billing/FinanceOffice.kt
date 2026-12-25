package com.example.domain.billing

import com.example.domain.booking.sameCompany

/** What the finance office said to our one question, "may invoices come here?". */
enum class FinanceAnswer { NONE, WAITING, ACCEPTED, DECLINED, UNANSWERED }

/**
 * The finance office in the customer's profile, the same one as in Pu. Only the server writes it
 * and only the office itself can accept, so this app reads the answer and never decides it.
 * The same rule as Pu's `src/lib/financeEmailApproval.ts`; change both together.
 */
data class FinanceOffice(
    /** The company of the profile. */
    val company: String = "",
    val email: String = "",
    val answer: FinanceAnswer = FinanceAnswer.NONE,
    val askedAtMs: Long = 0L,
) {
    /** Asked again only when it is not a yes or a no, and not within ten minutes. */
    fun canAskAgain(nowMs: Long): Boolean = when (answer) {
        FinanceAnswer.WAITING, FinanceAnswer.UNANSWERED -> nowMs - askedAtMs >= ASK_AGAIN_AFTER_MS || askedAtMs == 0L
        else -> false
    }

    /** False for an order of another company: its invoices have nothing to do with this office. */
    fun fits(orderCompany: String): Boolean =
        company.isBlank() || orderCompany.isBlank() || sameCompany(company, orderCompany)

    companion object {
        private const val REQUEST_LASTS_MS = 14 * 24 * 60 * 60 * 1000L
        private const val ASK_AGAIN_AFTER_MS = 10 * 60 * 1000L

        /** From the profile as Firestore holds it. */
        fun from(company: String, email: Any?, approval: Any?, nowMs: Long): FinanceOffice {
            val address = FinanceEmail.normalize(email as? String ?: "")
            if (address.isBlank()) return FinanceOffice(company)
            val stored = approval as? Map<*, *>
            val status = stored?.get("status")
            val askedAt = (stored?.get("requestedAtMs") as? Number)?.toLong() ?: 0L
            // The answer counts only for the address and the company it was given for.
            val isForThis = FinanceEmail.normalize(stored?.get("email") as? String ?: "") == address &&
                sameCompany(stored?.get("company") as? String ?: "", company)
            val answer = when {
                !isForThis -> FinanceAnswer.UNANSWERED
                status == "accepted" -> FinanceAnswer.ACCEPTED
                status == "declined" -> FinanceAnswer.DECLINED
                status == "waiting" && nowMs - askedAt < REQUEST_LASTS_MS -> FinanceAnswer.WAITING
                else -> FinanceAnswer.UNANSWERED
            }
            // A request that never left, or one for something else, can be sent at once.
            return FinanceOffice(company, address, answer, if (isForThis && status == "waiting") askedAt else 0L)
        }
    }
}
