package com.example.domain.booking

import java.text.Normalizer

/** Copied from `src/constants/petronasCompanyCodes.ts` in Pu: the 135 entities of the PETRONAS list of company codes. */
data class PetronasCompany(val code: String, val name: String)

/**
 * The code of a PETRONAS company, only for its exact legal name. A name that merely looks like
 * one gets [candidates] to choose from, never a code. The same rules as `src/lib/petronasAutofill.ts`.
 */
object PetronasCompanies {

    /** [company] may carry an address after a comma, as saved companies do. */
    fun named(company: String): PetronasCompany? {
        val name = legalName(company)
        return ALL.filter { legalName(it.name) == name }.singleOrNull()
    }

    fun codeOf(company: String): String = named(company)?.code.orEmpty()

    /** Entities whose name or code holds [text], for the list under the field. */
    fun search(text: String): List<PetronasCompany> {
        val wanted = text.trim()
        if (wanted.length < MIN_SEARCH) return emptyList()
        return ALL.filter { it.code == wanted || it.name.contains(wanted, ignoreCase = true) }
    }

    /** What the customer may have meant. Empty for an exact name, and for a company that is not of PETRONAS. */
    fun candidates(company: String): List<PetronasCompany> {
        val title = titleOf(company)
        if (title.isBlank() || named(title) != null) return emptyList()
        ALL.filter { it.code == title }.takeIf { it.isNotEmpty() }?.let { return it }
        // "Putrajaya Homes" shares only a common word with "Rantau Homes".
        val isOfPutrajaya = title.contains("putrajaya", ignoreCase = true)
        val words = wordsOf(title)
        val telling = words - GENERIC_WORDS
        if (telling.isEmpty()) return emptyList()
        return ALL.mapNotNull { entity -> score(words, telling, entity)?.let { entity to it } }
            .sortedWith(compareByDescending<Pair<PetronasCompany, Double>> { it.second }.thenBy { it.first.code })
            .map { it.first }
            .filter { !isOfPutrajaya || it.name.contains("putrajaya", ignoreCase = true) }
            .take(MOST_CANDIDATES)
    }

    /** The legal name in place of the typed one; an address after it stays. */
    fun confirm(company: String, entity: PetronasCompany): String {
        val comma = company.indexOf(',')
        return if (comma < 0) entity.name else entity.name + company.substring(comma).trimEnd()
    }

    private fun score(words: List<String>, telling: List<String>, entity: PetronasCompany): Double? {
        val names = wordsOf(entity.name)
        val tellingNames = names - GENERIC_WORDS
        if (tellingNames.isEmpty()) return null
        val hits = telling.map { word -> tellingNames.maxOf { likeness(word, it) } }.filter { it > 0 }
        if (hits.isEmpty()) return null
        val needed = if (telling.size >= 2 && tellingNames.size >= 2) 2 else 1
        if (hits.size < needed && hits.sum() / maxOf(telling.size, tellingNames.size) < 0.35) return null
        val overall = words.sumOf { word -> names.maxOf { likeness(word, it) } } / words.size
        return (hits.sum() * 2 + overall).takeIf { it >= 1.5 }
    }

    private fun titleOf(company: String): String = company.split(',', '\n').first().trim()

    private fun legalName(company: String): String = plain(titleOf(company)).replace(".", "")
        .replace(PRIVATE_LIMITED, "SDN BHD").replace(SPACES, " ").trim()

    private fun wordsOf(name: String): List<String> = plain(titleOf(name)).replace(PRIVATE_LIMITED, "SDN BHD")
        .split(NOT_A_WORD).filter { it.isNotEmpty() }

    private fun plain(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFKC).uppercase(java.util.Locale.ROOT)

    /** 1 for the same word, 0 for words that differ in more than about a third of their letters. */
    private fun likeness(a: String, b: String): Double {
        if (a == b) return 1.0
        val longest = maxOf(a.length, b.length)
        if (longest <= 2) return 0.0
        return (1 - distance(a, b).toDouble() / longest).takeIf { it >= 0.7 } ?: 0.0
    }

    /** Letters to change, add or remove to turn [a] into [b]. */
    private fun distance(a: String, b: String): Int {
        var row = IntArray(b.length + 1) { it }
        for (i in a.indices) {
            val next = IntArray(b.length + 1)
            next[0] = i + 1
            for (j in b.indices) {
                next[j + 1] = minOf(next[j] + 1, row[j + 1] + 1, row[j] + if (a[i] == b[j]) 0 else 1)
            }
            row = next
        }
        return row[b.length]
    }

    private const val MIN_SEARCH = 2
    private const val MOST_CANDIDATES = 4
    private val PRIVATE_LIMITED = Regex("\\bSENDIRIAN BERHAD\\b")
    private val SPACES = Regex("\\s+")
    private val NOT_A_WORD = Regex("[^A-Z0-9]+")
    private val GENERIC_WORDS = setOf(
        "SDN", "BHD", "BERHAD", "SENDIRIAN", "HOLDING", "HOLDINGS", "CORPORATION", "CORP", "COMPANY", "CO", "LTD", "LIMITED",
        "GROUP", "MALAYSIA", "M", "AND", "OF", "IN", "THE", "SERVICES", "SERVICE", "MANAGEMENT", "PROPERTIES", "PROPERTY",
        "SOLUTIONS", "VENTURES", "RESOURCES", "TECHNICAL", "TRADING", "SYSTEM", "INTERNATIONAL", "FUND",
    )

    val ALL: List<PetronasCompany> = listOf(
        PetronasCompany("0001", "PETROLIAM NASIONAL BERHAD (PETRONAS)"),
        PetronasCompany("0002", "PETRONAS DAGANGAN BERHAD"),
        PetronasCompany("0003", "PETRONAS CARIGALI SDN. BHD."),
        PetronasCompany("0004", "MALAYSIA LNG SDN. BHD."),
        PetronasCompany("0005", "ASEAN BINTULU FERTILIZER SDN. BHD."),
        PetronasCompany("0006", "PETRONAS CARIGALI OVERSEAS SDN. BHD."),
        PetronasCompany("0008", "PETRONAS CHEMICALS FERTILISER KEDAH SDN. BHD."),
        PetronasCompany("0009", "PETRONAS GAS BERHAD"),
        PetronasCompany("0010", "PETRONAS PENAPISAN (TERENGGANU) SDN. BHD."),
        PetronasCompany("0011", "PETRONAS PENAPISAN (MELAKA) SDN. BHD."),
        PetronasCompany("0012", "PETRONAS TRADING CORPORATION SENDIRIAN BERHAD"),
        PetronasCompany("0014", "PETRONAS HARTABINA SDN. BHD."),
        PetronasCompany("0015", "INSTITUTE OF TECHNOLOGY PETRONAS SDN. BHD."),
        PetronasCompany("0016", "PETRONAS CHEMICALS METHANOL SDN. BHD."),
        PetronasCompany("0018", "MIDCITI RESOURCES SDN. BHD."),
        PetronasCompany("0019", "PETRONAS CHEMICALS MTBE SDN. BHD."),
        PetronasCompany("0020", "MALAYSIAN REFINING COMPANY SDN. BHD."),
        PetronasCompany("0021", "PETRONAS CHEMICALS ETHYLENE SDN. BHD."),
        PetronasCompany("0023", "OGP TECHNICAL SERVICES SDN. BHD."),
        PetronasCompany("0024", "PETRONAS MANAGEMENT TRAINING SDN. BHD."),
        PetronasCompany("0025", "PETRONAS RESEARCH SDN. BHD."),
        PetronasCompany("0027", "MALAYSIA LNG DUA SDN. BHD."),
        PetronasCompany("0028", "POLYPROPYLENE MALAYSIA SDN. BHD."),
        PetronasCompany("0029", "PETRONAS CHEMICALS POLYETHYLENE SDN. BHD."),
        PetronasCompany("0030", "KLCC (HOLDINGS) SDN. BHD."),
        PetronasCompany("0031", "KUALA LUMPUR AVIATION FUELLING SYSTEM SDN. BHD."),
        PetronasCompany("0035", "PETROLEUM RESEARCH FUND"),
        PetronasCompany("0039", "PETRONAS ASSETS SDN. BHD."),
        PetronasCompany("0045", "KERTIH PORT SDN. BHD."),
        PetronasCompany("0046", "GAS DISTRICT COOLING (M) SDN. BHD."),
        PetronasCompany("0056", "PETRONAS NGV SDN. BHD."),
        PetronasCompany("0061", "PETRONAS LUBRICANTS MARKETING (MALAYSIA) SDN. BHD."),
        PetronasCompany("0070", "GAS DISTRICT COOLING (KLIA) SDN. BHD."),
        PetronasCompany("0071", "GAS DISTRICT COOLING (UTP) SDN. BHD."),
        PetronasCompany("0073", "MALAYSIA LNG TIGA SDN. BHD."),
        PetronasCompany("0077", "VINYL CHLORIDE (MALAYSIA) SDN. BHD."),
        PetronasCompany("0078", "PRIMESOURCING INTERNATIONAL SDN. BHD."),
        PetronasCompany("0081", "PETRONAS CHEMICALS AROMATICS SDN. BHD."),
        PetronasCompany("0087", "PETRONAS TECHNICAL SERVICES SDN. BHD."),
        PetronasCompany("0088", "PETROFIBRE NETWORK (M) SDN. BHD."),
        PetronasCompany("0119", "PETRONAS INTERNATIONAL CORPORATION LTD."),
        PetronasCompany("0120", "PETROSAINS SDN. BHD."),
        PetronasCompany("0121", "KLCC URUSHARTA SDN. BHD."),
        PetronasCompany("0126", "PETRONAS CHEMICALS OLEFINS SDN. BHD."),
        PetronasCompany("0204", "PETRONAS CAPITAL LIMITED"),
        PetronasCompany("0206", "PETRONAS AVIATION SDN. BHD."),
        PetronasCompany("0218", "PETRONAS LNG LTD."),
        PetronasCompany("0250", "MITCO LABUAN CO. LIMITED"),
        PetronasCompany("0256", "RANTAU LAND SDN. BHD."),
        PetronasCompany("0257", "RANTAU RECREATION SDN. BHD."),
        PetronasCompany("0258", "RANTAU HOMES SDN. BHD."),
        PetronasCompany("0266", "GAS DISTRICT COOLING (HOLDINGS) SDN. BHD."),
        PetronasCompany("0268", "KLCC PROPERTY HOLDINGS BERHAD"),
        PetronasCompany("0293", "ENERGAS INSURANCE (L) LIMITED"),
        PetronasCompany("0298", "METRO KEMASIK SDN. BHD."),
        PetronasCompany("0299", "IMPIAN MODEN SDN. BHD."),
        PetronasCompany("0337", "PETCO TRADING LABUAN COMPANY LTD"),
        PetronasCompany("0353", "KLCC PROPERTIES SDN. BHD."),
        PetronasCompany("0375", "PETRONAS CHEMICALS MARKETING (LABUAN) LTD"),
        PetronasCompany("0378", "PETRONAS LNG SDN. BHD."),
        PetronasCompany("0385", "PETRONAS TECHNICAL TRAINING SDN. BHD."),
        PetronasCompany("0390", "GENTARI RENEWABLES SDN. BHD."),
        PetronasCompany("0391", "REGAS TERMINAL (SG.UDANG) SDN. BHD."),
        PetronasCompany("0392", "REGAS TERMINAL (PENGERANG) SDN. BHD."),
        PetronasCompany("0394", "PETRONAS GLOBAL TECHNICAL SOLUTIONS SDN. BHD."),
        PetronasCompany("0396", "E&P VENTURE SOLUTIONS CO SDN. BHD."),
        PetronasCompany("0397", "E&P MALAYSIA VENTURE SDN. BHD."),
        PetronasCompany("0407", "VOLTAGE RENEWABLES SDN. BHD."),
        PetronasCompany("0408", "PETRONAS FLOATING LNG 2 (L) LTD"),
        PetronasCompany("0430", "KLCC REIT MANAGEMENT SDN. BHD."),
        PetronasCompany("0434", "KLCC REAL ESTATE INVESTMENT TRUST (\"KLCC REIT\")"),
        PetronasCompany("0436", "PETRONAS REFINERY AND PETROCHEMICAL CORPORATION SDN. BHD."),
        PetronasCompany("0438", "PRPC UTILITIES AND FACILITIES SDN. BHD."),
        PetronasCompany("0439", "PRPC WATER SDN. BHD."),
        PetronasCompany("0440", "VESTIGO PETROLEUM SDN. BHD."),
        PetronasCompany("0446", "VIRTUS IP SDN. BHD."),
        PetronasCompany("0451", "PENGERANG POWER SDN. BHD."),
        PetronasCompany("0453", "PETRONAS AZERBAIJAN UPSTREAM SDN. BHD."),
        PetronasCompany("0457", "GENTARI HYDROGEN SDN. BHD."),
        PetronasCompany("0461", "PETRONAS CHEMICALS ISONONANOL SDN. BHD."),
        PetronasCompany("0464", "PETRONAS (E&P) OVERSEAS VENTURES SDN. BHD."),
        PetronasCompany("0467", "PETRONAS FLOATING LNG 1 (L) LTD"),
        PetronasCompany("0468", "PETRONAS LNG 9 SDN. BHD."),
        PetronasCompany("0473", "QUANTUM PANORAMA SDN. BHD."),
        PetronasCompany("0490", "PETRONAS MARKETING INTERNATIONAL SDN. BHD."),
        PetronasCompany("0492", "SANZBURY STEAD SDN. BHD."),
        PetronasCompany("0499", "PETRONAS CHEMICALS FERTILISER SABAH SDN. BHD."),
        PetronasCompany("0501", "PETRONAS CHEMICALS GROUP BERHAD"),
        PetronasCompany("0502", "PETRONAS CHEMICALS DERIVATIVES SDN. BHD."),
        PetronasCompany("0503", "PETRONAS CHEMICALS GLYCOLS SDN. BHD."),
        PetronasCompany("0504", "PETRONAS TECHNOLOGY VENTURES SDN. BHD."),
        PetronasCompany("0505", "PETRONAS CHEMICALS LDPE SDN. BHD."),
        PetronasCompany("0508", "ARENA MERDU SDN. BHD."),
        PetronasCompany("0509", "IMPIAN CEMERLANG SDN. BHD."),
        PetronasCompany("0510", "KOMPONEN ABADI SDN. BHD."),
        PetronasCompany("0511", "KELANA PERKASA SDN. BHD."),
        PetronasCompany("0512", "KUALA LUMPUR CONVENTION CENTRE SDN. BHD."),
        PetronasCompany("0513", "GAGASAN RIA SDN. BHD."),
        PetronasCompany("0514", "ILHAM MERPATI SDN. BHD."),
        PetronasCompany("0516", "ARAH MODEN SDN. BHD."),
        PetronasCompany("0517", "KENYALANG MURNI SDN. BHD."),
        PetronasCompany("0518", "KLCC PROJEKS SERVICES SDN. BHD."),
        PetronasCompany("0519", "KUALA LUMPUR CITY PARK BERHAD"),
        PetronasCompany("0521", "RANTAU PROPERTIES SDN. BHD."),
        PetronasCompany("0523", "KOMPLEKS DAYABUMI SDN. BHD."),
        PetronasCompany("0524", "KLCC PARKING MANAGEMENT SDN. BHD."),
        PetronasCompany("0528", "SERBA HARAPAN (M) SDN. BHD."),
        PetronasCompany("0529", "HASRAT INTISARI (M) SDN. BHD."),
        PetronasCompany("0531", "LAYAR INTAN SDN. BHD."),
        PetronasCompany("0534", "ARENA JOHAN SDN. BHD."),
        PetronasCompany("0555", "PFLNG 3 SDN. BHD."),
        PetronasCompany("0670", "PETRONAS ENERGY & GAS TRADING SDN. BHD."),
        PetronasCompany("0690", "PRPC SPJ SDN. BHD."),
        PetronasCompany("0701", "PRBF HOLDINGS CORPORATION SDN. BHD."),
        PetronasCompany("0702", "PRBF PROPERTIES SDN. BHD."),
        PetronasCompany("0703", "HERITAGE LANE SDN. BHD."),
        PetronasCompany("0704", "PETRONAS DIGITAL SDN. BHD."),
        PetronasCompany("0706", "DANA ASY-SYAKIRIN 2"),
        PetronasCompany("0707", "MESRA RETAIL & CAFE SDN. BHD."),
        PetronasCompany("0744", "PETRONAS CHEMICALS INTERNATIONAL HOLDINGS SDN. BHD."),
        PetronasCompany("0752", "MALAYSIAN PHILHARMONIC ORCHESTRA"),
        PetronasCompany("0753", "DEWAN FILHARMONIK PETRONAS"),
        PetronasCompany("0754", "CEFS RESPONSE"),
        PetronasCompany("0755", "MERDEKA AWARD TRUST FUND"),
        PetronasCompany("0756", "YAYASAN UNIVERSITI TEKNOLOGI PETRONAS"),
        PetronasCompany("0759", "ABANDONMENT CESS FUND"),
        PetronasCompany("0760", "YAYASAN PETRONAS"),
        PetronasCompany("0764", "PTV INTERNATIONAL VENTURES SDN. BHD."),
        PetronasCompany("0766", "PENGERANG LNG (TWO) SDN. BHD."),
        PetronasCompany("0922", "GENTARI GREEN MOBILITY SDN. BHD."),
        PetronasCompany("1031", "GENTARI SDN. BHD."),
        PetronasCompany("1035", "DECARBONISATION FUND"),
        PetronasCompany("1040", "PING23 SDN. BHD."),
        PetronasCompany("1041", "KYTARI SDN. BHD."),
        PetronasCompany("1043", "LESTARI H2GAAS SDN. BHD."),
    )
}
