package app.ram.core

/** Reads spoken numbers: "500", "do sau pachas", "ढाई हज़ार", "साढ़े तीन लाख", "two thousand". */
object Numbers {
    private val small: Map<String, Double> = HashMap<String, Double>().apply {
        val hindi = """
            एक दो तीन चार पांच छह सात आठ नौ दस
            ग्यारह बारह तेरह चौदह पंद्रह सोलह सत्रह अठारह उन्नीस बीस
            इक्कीस बाईस तेईस चौबीस पच्चीस छब्बीस सत्ताईस अट्ठाईस उनतीस तीस
            इकतीस बत्तीस तैंतीस चौंतीस पैंतीस छत्तीस सैंतीस अड़तीस उनतालीस चालीस
            इकतालीस बयालीस तैंतालीस चौवालीस पैंतालीस छियालीस सैंतालीस अड़तालीस उनचास पचास
            इक्यावन बावन तिरपन चौवन पचपन छप्पन सत्तावन अट्ठावन उनसठ साठ
            इकसठ बासठ तिरसठ चौंसठ पैंसठ छियासठ सड़सठ अड़सठ उनहत्तर सत्तर
            इकहत्तर बहत्तर तिहत्तर चौहत्तर पचहत्तर छिहत्तर सतहत्तर अठहत्तर उनासी अस्सी
            इक्यासी बयासी तिरासी चौरासी पचासी छियासी सत्तासी अट्ठासी नवासी नब्बे
            इक्यानवे बानवे तिरानवे चौरानवे पचानवे छियानवे सत्तानवे अट्ठानवे निन्यानवे
        """.trim().split(Regex("\\s+"))
        check(hindi.size == 99)
        hindi.forEachIndexed { i, w -> put(Hindi.key(w), i + 1.0) }
        val also = mapOf(
            5 to "paanch panch पाँच", 6 to "chhe chhah che छः छे छ", 7 to "saat", 8 to "aath", 9 to "nau", 10 to "das",
            11 to "gyarah gyara", 12 to "barah baarah", 15 to "pandrah pandra पन्द्रह", 16 to "solah", 17 to "satrah", 18 to "atharah",
            20 to "bees", 24 to "chaubees", 25 to "pachees pachchis", 30 to "tees", 35 to "paintees", 40 to "chalis chaalees",
            45 to "paintalis", 50 to "pachas pachaas", 55 to "pachpan", 60 to "saath", 65 to "painsath", 70 to "sattar", 75 to "pachhattar",
            80 to "assi", 85 to "pachasi", 90 to "nabbe", 95 to "pachanve पंचानवे", 99 to "ninyanve",
            1 to "one", 2 to "two", 3 to "three teen", 4 to "four", 11 to "eleven gyarah",
        )
        also.forEach { (n, ws) -> words(ws).forEach { putIfAbsent(it, n.toDouble()) } }
        "one two three four five six seven eight nine ten eleven twelve thirteen fourteen fifteen sixteen seventeen eighteen nineteen twenty"
            .split(' ').forEachIndexed { i, w -> putIfAbsent(Hindi.key(w), i + 1.0) }
        "thirty forty fifty sixty seventy eighty ninety".split(' ').forEachIndexed { i, w -> putIfAbsent(Hindi.key(w), 30.0 + 10 * i) }
        put(Hindi.key("डेढ़"), 1.5); put(Hindi.key("dedh"), 1.5); put(Hindi.key("dhai"), 2.5); put(Hindi.key("ढाई"), 2.5); put("adhai", 2.5)
    }
    private val hundred = words("सौ sau hundred")
    private val scales: Map<String, Double> = HashMap<String, Double>().apply {
        words("हज़ार हजार hazaar hazar hajar thousand k").forEach { put(it, 1e3) }
        words("लाख lakh lac laakh lakhs").forEach { put(it, 1e5) }
        words("करोड़ करोड crore karod cr crores").forEach { put(it, 1e7) }
    }
    private val andHalf = words("साढ़े साढे saadhe sadhe saade")
    private val andQuarter = words("सवा sava sawa")
    private val lessQuarter = words("पौने paune pone पौन")

    data class Num(val value: Double, val from: Int, val to: Int, val spelled: Boolean, val scaled: Boolean)

    /** Small number words that are also everyday words ("do" = give, "ek" = a) need something countable after them. */
    private val doubtful = words("एक दो नौ सौ one छः छे चार सात साठ four so")

    /** Share a key with four and chhe (six), but are never numbers. */
    private val lookalikes = setOf("for", "chai")

    fun at(t: List<Tok>, start: Int): Num? {
        var i = start
        var total = 0.0
        var cur = 0.0
        var any = false
        var spelled = false
        var scaled = false
        var bonus: Double? = null
        loop@ while (i < t.size) {
            val k = t[i].key
            val d = t[i].digits
            when {
                d != null -> {
                    if (cur != 0.0) break@loop
                    cur = d + (bonus ?: 0.0); bonus = null; any = true
                }
                k in andHalf && cur == 0.0 && bonus == null -> bonus = 0.5
                k in andQuarter && cur == 0.0 && bonus == null -> bonus = 0.25
                k in lessQuarter && cur == 0.0 && bonus == null -> bonus = -0.25
                k in small && t[i].raw.lowercase() !in lookalikes -> {
                    // "300 for lunch", "50 chhe": a word never adds on to written digits.
                    if (t.getOrNull(i - 1)?.digits != null && i > start) break@loop
                    val v = small.getValue(k)
                    // "do sau pachas" adds up; "pachas teen" is two numbers.
                    val fits = cur == 0.0 || (cur >= 100 && cur % 100 == 0.0) || (cur % 100 in 20.0..90.0 && cur % 10 == 0.0 && v < 10 && isEnglish(t[i]))
                    if (!fits) break@loop
                    cur += v + (bonus ?: 0.0); bonus = null; any = true; spelled = true
                }
                k in hundred -> {
                    if (cur >= 100) break@loop
                    cur = (if (cur == 0.0) 1.0 + (bonus ?: 0.0) else cur) * 100; bonus = null; any = true; spelled = true; scaled = true
                }
                k in scales -> {
                    if (cur == 0.0 && bonus == null && any) break@loop
                    if (k == "k" && t.getOrNull(i - 1)?.digits == null) break@loop
                    total += (if (cur == 0.0) 1.0 + (bonus ?: 0.0) else cur) * scales.getValue(k)
                    cur = 0.0; bonus = null; any = true; spelled = true; scaled = true
                }
                else -> break@loop
            }
            i++
        }
        if (!any) return null
        if (bonus != null) { // a dangling "sava" with nothing after it
            i--
        }
        val n = Num(total + cur, start, i, spelled, scaled)
        if (i == start + 1 && t[start].key in doubtful && !countable(t.getOrNull(i))) return null
        return n
    }

    private fun isEnglish(t: Tok) = !Hindi.isDevanagari(t.raw) && t.key in english
    private val english = words("one two three four five six seven eight nine")

    val currency = words("रुपये रुपए रुपया रुपैया रूपये रूपए रुपयों rupaye rupay rupaya rupiya rupee rupees rupe rs inr ₹ रु bucks")
    val timeUnits = words("बजे बजकर बज baje bajkar minute minutes मिनट min mins ghante ghanta घंटे घंटा घंटों hour hours din दिन day days hafte हफ्ते हफ़्ते हफ्ता week weeks mahine महीने am pm o'clock oclock तारीख तारीख़ tarikh tareekh second seconds सेकंड")

    private fun countable(next: Tok?) = next != null && (next.key in currency || next.key in timeUnits)
}
