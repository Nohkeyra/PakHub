package com.example.booking

import com.example.data.remote.CreateOrderRequestDto
import com.example.domain.billing.FinanceAnswer
import com.example.domain.billing.FinanceOffice
import com.example.domain.booking.BookingDraft
import com.example.domain.booking.BookingEventType
import com.example.domain.booking.BookingField
import com.example.domain.booking.BookingIssue
import com.example.domain.booking.BookingMeal
import com.example.domain.booking.BookingPolicy
import com.example.domain.booking.DishPcs
import com.example.domain.booking.MenuDish
import com.example.domain.booking.PetronasCompanies
import com.example.domain.booking.SAVED_COMPANIES
import com.example.domain.booking.ServingStyle
import com.example.domain.booking.billingAddressToKeep
import com.example.domain.booking.withCompany
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BookingPolicyTest {

    // Wednesday 23 December 2026, noon in Malaysia.
    private val event = BookingPolicy.eventMillis("2026-12-23", "12:00")!!
    private val draft = BookingDraft(
        eventType = BookingEventType.PRIVATE,
        meals = listOf(BookingMeal.LUNCH),
        name = "Ali",
        phone = "012-345 6789",
        email = "ali@example.com",
        date = "2026-12-23",
        location = "Putrajaya",
    )

    /** The file holds the answers of Pu's own TypeScript for every day of 2026 and 2027. */
    @Test
    fun `restricted days and earliest dates match Pu`() {
        val lines = javaClass.getResourceAsStream("/booking_policy_from_pu.csv")!!.bufferedReader().readLines()
        assertEquals(754, lines.size)
        lines.map { it.split(",") }.forEach { row ->
            if (row[0] == "restricted") {
                assertEquals(row[1], row[2].toBoolean(), BookingPolicy.isRestrictedDay(row[1]))
            } else {
                assertEquals(row.toString(), row[3], BookingPolicy.earliestDate(row[2].toInt(), row[1].toLong()))
            }
        }
    }

    @Test
    fun `impossible dates and times are refused`() {
        assertNull(BookingPolicy.eventMillis("2026-02-31", "12:00"))
        assertNull(BookingPolicy.eventMillis("2026-12-23", "24:00"))
        assertNull(BookingPolicy.eventMillis("", "12:00"))
    }

    @Test
    fun `pieces per person travel in the name of the dish, the same as in Pu`() {
        val kuih = MenuDish("k", "Mixed kuih", "Kuih Muih Campur", category = "breakfast", pricePcs = 2)
        val nasi = MenuDish("n", "Nasi Lemak", "Nasi Lemak", category = "breakfast")
        val order = draft.copy(meals = listOf(BookingMeal.BREAKFAST)).with(nasi).with(kuih)
        assertEquals("Sarapan: Nasi Lemak, Kuih Muih Campur (2 pcs per pax)", BookingPolicy.menuText(order))
        assertEquals("Sarapan: Nasi Lemak, Kuih Muih Campur (4 pcs per pax)", BookingPolicy.menuText(order.withPcs("k", 4)))
        assertEquals(10, order.withPcs("k", 99).dishes.last().pcsPerPax)
        // The menu no longer counts it by the piece, or an old draft never did.
        assertNull(kuih.copy(pcsPerPax = 4).countedAs(nasi).pcsPerPax)
        assertEquals(2, kuih.copy(pcsPerPax = null).countedAs(kuih).pcsPerPax)
        assertEquals("Kuih Muih Campur" to 4, DishPcs.split("Kuih Muih Campur (4 pcs per pax)"))
        assertEquals("Nasi Lemak (telur)" to null, DishPcs.split("Nasi Lemak (telur)"))
    }

    @Test
    fun `a server that does not know pieces yet still gets and writes the number`() {
        val live = listOf(MenuDish("k", "Mixed kuih", "Kuih Muih Campur", category = "breakfast"), MenuDish("n", nameBm = "Nasi Lemak"))
        val bundled = listOf(live[0].copy(pricePcs = 2), live[1])
        val menu = DishPcs.mark(live, bundled)
        assertEquals(listOf(2, null), menu.map { it.pricePcs })
        // Once the server says it, only the server counts.
        val newer = listOf(live[0], live[1].copy(pricePcs = 3))
        assertEquals(newer, DishPcs.mark(newer, bundled))

        val order = draft.copy(meals = listOf(BookingMeal.BREAKFAST)).with(menu[0]).withPcs("k", 4)
        val sent = CreateOrderRequestDto.from(order, "uid", "bm", "key").dishes.single()
        assertEquals("Kuih Muih Campur (4 pcs per pax)", sent.nameBm)
        assertEquals("Mixed kuih (4 pcs per pax)", sent.nameEn)
        assertNull("a newer server would write the number twice", sent.pcsPerPax)
    }

    @Test
    fun `event time is Malaysian time on any phone`() {
        assertEquals(java.time.Instant.parse("2026-12-23T04:00:00Z").toEpochMilli(), event)
    }

    @Test
    fun `thirty pax needs twelve hours and twenty nine does not`() {
        val twelveHours = 12 * 3_600_000L
        val thirty = draft.copy(pax = 30)
        assertNull(BookingPolicy.validateDetails(thirty, event - twelveHours)[BookingField.TIME])
        assertEquals(
            BookingIssue.TIME_NOTICE,
            BookingPolicy.validateDetails(thirty, event - twelveHours + 1)[BookingField.TIME],
        )
        assertNull(BookingPolicy.validateDetails(draft.copy(pax = 29), event - 1)[BookingField.TIME])
        assertEquals(
            BookingIssue.TIME_PAST,
            BookingPolicy.validateDetails(draft.copy(pax = 29), event + 1)[BookingField.TIME],
        )
    }

    @Test
    fun `weekend needs sixty pax and buffet needs twenty`() {
        val saturday = draft.copy(date = "2026-12-26", pax = 59)
        assertEquals(
            BookingIssue.RESTRICTED_DAY_MINIMUM,
            BookingPolicy.validateDetails(saturday, event)[BookingField.DATE],
        )
        assertNull(BookingPolicy.validateDetails(saturday.copy(pax = 60), event)[BookingField.DATE])
        val buffet = draft.copy(servingStyle = ServingStyle.BUFFET, pax = 19)
        assertEquals(BookingIssue.BUFFET_MINIMUM, BookingPolicy.validateEvent(buffet)[BookingField.PAX])
        assertTrue(BookingPolicy.validateEvent(buffet.copy(pax = 20)).isEmpty())
    }

    @Test
    fun `pax per meal sends every meal and the largest quantity`() {
        val mixed = draft.copy(
            meals = listOf(BookingMeal.BREAKFAST, BookingMeal.LUNCH),
            paxByMeal = mapOf(BookingMeal.BREAKFAST to 40, BookingMeal.LUNCH to 75),
        )
        val request = CreateOrderRequestDto.from(mixed, "uid", "bm", "key")
        assertEquals(75, request.quantity)
        assertEquals(mapOf("breakfast" to 40, "lunch" to 75), request.paxByMeal)
        val same = mixed.copy(paxByMeal = mapOf(BookingMeal.BREAKFAST to 40, BookingMeal.LUNCH to 40))
        assertNull(CreateOrderRequestDto.from(same, "uid", "bm", "key").paxByMeal)
    }

    @Test
    fun `private event never carries company details`() {
        val request = CreateOrderRequestDto.from(
            draft.copy(company = "Old Sdn Bhd", department = "HR", billingAddress = "KL"), "uid", "bm", "key",
        )
        assertEquals("Majlis Persendirian", request.to)
        assertEquals("", request.department + request.billingAddress)
    }

    @Test
    fun `menu text keeps the section order used on quotations`() {
        val dishes = listOf(
            MenuDish("t", nameBm = "Teh O", category = "drinks"),
            MenuDish("a", nameBm = "Ayam Masak Merah", category = "lunch"),
            MenuDish("n", nameBm = "Nasi Lemak", category = "breakfast"),
        )
        assertEquals(
            "Sarapan: Nasi Lemak | Tengahari: Ayam Masak Merah | Minuman: Teh O | Menu Lain: Kuih",
            BookingPolicy.menuText(draft.copy(dishes = dishes, customMenu = "Kuih")),
        )
        assertEquals("Set Box Makanan & Minuman", BookingPolicy.menuText(draft))
    }

    @Test
    fun `a buffet without dishes is called a buffet, and the stand-in is never sent as a request`() {
        // Drafts saved by an older version still hold the stand-in text.
        val buffet = draft.copy(servingStyle = ServingStyle.BUFFET, customMenu = "Set Box Makanan dan Minuman", dishes = emptyList())
        assertEquals("Bufet", BookingPolicy.menuText(buffet))
        assertEquals("", CreateOrderRequestDto.from(buffet, "uid", "bm", "key").customMenu)
        assertEquals("Kuih", CreateOrderRequestDto.from(buffet.copy(customMenu = "Kuih"), "uid", "bm", "key").customMenu)
    }

    @Test
    fun `bookings end with the last day that has its holidays`() {
        val now = BookingPolicy.eventMillis("2027-12-01", "12:00")!!
        val many = draft.copy(pax = 80, time = "12:00")
        assertFalse(BookingField.DATE in BookingPolicy.validateDetails(many.copy(date = "2027-12-31"), now))
        assertEquals(BookingIssue.DATE_TOO_FAR, BookingPolicy.validateDetails(many.copy(date = "2028-01-03"), now)[BookingField.DATE])
    }

    /** The same answers as `petronasAutofill.ts` in Pu. */
    @Test
    fun `a PETRONAS code needs the exact legal name, anything close is asked about`() {
        assertEquals(135, PetronasCompanies.ALL.size)
        assertEquals("0003", PetronasCompanies.codeOf("PETRONAS Carigali Sdn Bhd"))
        assertEquals("0003", PetronasCompanies.codeOf("Petronas Carigali Sendirian Berhad, KLCC"))
        fun asked(name: String) = PetronasCompanies.candidates(name).map { it.code }
        listOf("Petronas Carigali", "KLCC Projects Services Sdn Bhd", "0001", "Putrajaya Holdings Sdn Bhd").forEach {
            assertEquals(it, "", PetronasCompanies.codeOf(it))
        }
        assertEquals(listOf("0003", "0006", "0002", "0009"), asked("Petronas Carigali"))
        assertEquals(listOf("0518", "0030", "0121", "0353"), asked("KLCC Projects Services Sdn Bhd"))
        assertEquals(listOf("0002", "0003", "0009", "0012"), asked("Petronas Dagangan"))
        assertEquals(listOf("0001"), asked("0001"))
        listOf("PETRONAS Carigali Sdn Bhd", "Putrajaya Holdings Sdn Bhd", "Putrajaya Homes Sdn Bhd", "Contoh Sdn Bhd", "").forEach {
            assertEquals(it, emptyList<String>(), asked(it))
        }
        val chosen = PetronasCompanies.confirm("KLCC Projects Services Sdn Bhd, Level 32", PetronasCompanies.candidates("KLCC Projects Services Sdn Bhd").first())
        assertEquals("KLCC PROJEKS SERVICES SDN. BHD., Level 32", chosen)
        assertEquals("0518", PetronasCompanies.codeOf(chosen))
    }

    @Test
    fun `a saved company brings its billing address, a typed address stays`() {
        val holdings = SAVED_COMPANIES[1]
        val picked = draft.copy(billingAddress = "").withCompany(holdings)
        assertEquals("Menara PjH, Precint 2, No. 2, Jalan Tun Abdul Razak, 62100 Putrajaya", picked.billingAddress)
        assertEquals("", picked.withCompany("Contoh Sdn Bhd").billingAddress)
        val typed = picked.copy(billingAddress = "Peti surat 1", isBillingAddressTyped = true)
        assertEquals("Peti surat 1", typed.withCompany(SAVED_COMPANIES[0]).billingAddress)
    }

    @Test
    fun `the profile keeps only a new address of its own company`() {
        assertEquals("KL", billingAddressToKeep("Contoh  Sdn Bhd", " KL ", "CONTOH SDN BHD", ""))
        assertEquals("KL", billingAddressToKeep("Contoh Sdn Bhd", "KL", "", "Lama"))
        assertNull(billingAddressToKeep("Contoh Sdn Bhd", "KL", "Lain Sdn Bhd", ""))
        assertNull(billingAddressToKeep("Contoh Sdn Bhd", "KL", "Contoh Sdn Bhd", "KL"))
        assertNull(billingAddressToKeep("Contoh Sdn Bhd", " ", "Contoh Sdn Bhd", ""))
    }

    @Test
    fun `the finance e-mail is optional, one plain address and only for an office order`() {
        fun issue(email: String, type: BookingEventType = BookingEventType.OFFICE) =
            BookingPolicy.validateDetails(draft.copy(eventType = type, company = "Contoh Sdn Bhd", financeEmail = email), event)[BookingField.FINANCE_EMAIL]
        listOf("", "  ", "kewangan@example.com", " Kewangan@Example.com ").forEach { assertNull(it, issue(it)) }
        listOf("kewangan", "a@example.com, b@example.com", "Bos <a@example.com>", "a@example.com\nBcc: b@example.com").forEach {
            assertEquals(it, BookingIssue.FINANCE_EMAIL_INVALID, issue(it))
            assertNull(it, issue(it, BookingEventType.PRIVATE))
        }
    }

    /** The same answers as `financeEmailApproval.test.ts` in Pu. */
    @Test
    fun `the answer of a finance office counts only for its own address and company`() {
        val now = 1_800_000_000_000L
        val day = 24 * 60 * 60 * 1000L
        fun office(status: Any?, at: Any? = now, email: String = "fin@example.com", company: String = "CONTOH  sdn bhd", nowMs: Long = now) =
            FinanceOffice.from("Contoh Sdn Bhd", "Fin@example.com", mapOf("email" to email, "company" to company, "status" to status, "requestedAtMs" to at), nowMs)
        assertEquals(FinanceAnswer.ACCEPTED, office("accepted").answer)
        assertEquals("fin@example.com", office("accepted").email)
        listOf(office("accepted", email = "lain@example.com"), office("accepted", company = "Lain Sdn Bhd"), office("unsent"), office(5), office("ACCEPTED"))
            .forEach { assertEquals(FinanceAnswer.UNANSWERED, it.answer); assertTrue(it.canAskAgain(now)) }
        assertEquals(FinanceAnswer.WAITING, office("waiting", nowMs = now + 14 * day - 1).answer)
        assertEquals(FinanceAnswer.UNANSWERED, office("waiting", nowMs = now + 14 * day).answer)
        assertFalse(office("waiting").canAskAgain(now + 599_999))
        assertTrue(office("waiting").canAskAgain(now + 600_000))
        listOf("accepted", "declined").forEach { assertFalse(it, office(it).canAskAgain(now + 100 * day)) }
        assertEquals(FinanceAnswer.NONE, FinanceOffice.from("Contoh", "bukan emel", mapOf("status" to "accepted"), now).answer)
        assertEquals(FinanceAnswer.UNANSWERED, FinanceOffice.from("Contoh", "fin@example.com", "accepted", now).answer)
        assertTrue(office("accepted").fits("contoh sdn bhd"))
        assertFalse(office("accepted").fits("Lain Sdn Bhd"))
    }
}
