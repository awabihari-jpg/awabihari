package app.ram.core

import java.text.Normalizer

/**
 * Speech recognisers return the same sentence in Devanagari or in Latin letters. Everything here
 * brings both to one spelling, so the rest of the code matches a word once.
 */
object Hindi {
    private val consonants = mapOf(
        'क' to "k", 'ख' to "kh", 'ग' to "g", 'घ' to "gh", 'ङ' to "n",
        'च' to "ch", 'छ' to "chh", 'ज' to "j", 'झ' to "jh", 'ञ' to "n",
        'ट' to "t", 'ठ' to "th", 'ड' to "d", 'ढ' to "dh", 'ण' to "n",
        'त' to "t", 'थ' to "th", 'द' to "d", 'ध' to "dh", 'न' to "n",
        'प' to "p", 'फ' to "ph", 'ब' to "b", 'भ' to "bh", 'म' to "m",
        'य' to "y", 'र' to "r", 'ल' to "l", 'व' to "v", 'ळ' to "l",
        'श' to "sh", 'ष' to "sh", 'स' to "s", 'ह' to "h",
    )
    private val nukta = mapOf("k" to "q", "kh" to "kh", "g" to "g", "j" to "z", "d" to "d", "dh" to "dh", "ph" to "f")
    private val vowels = mapOf(
        'अ' to "a", 'आ' to "aa", 'इ' to "i", 'ई' to "ee", 'उ' to "u", 'ऊ' to "oo", 'ऋ' to "ri",
        'ए' to "e", 'ऐ' to "ai", 'ओ' to "o", 'औ' to "au", 'ऑ' to "o", 'ऍ' to "e",
    )
    private val signs = mapOf(
        'ा' to "aa", 'ि' to "i", 'ी' to "ee", 'ु' to "u", 'ू' to "oo", 'ृ' to "ri",
        'े' to "e", 'ै' to "ai", 'ो' to "o", 'ौ' to "au", 'ॉ' to "o", 'ॅ' to "e",
    )

    fun isDevanagari(s: String) = s.any { it in '\u0900'..'\u097F' }

    /** "ज़" exists as one character or as two; this always gives the two-character form. */
    private fun plain(s: String) = Normalizer.normalize(s, Normalizer.Form.NFD)

    private class Sound(var cons: String, var vowel: String, var schwa: Boolean, var nasal: Boolean = false)

    private fun sounds(word: String): List<Sound> {
        val text = plain(word)
        val out = ArrayList<Sound>()
        for (c in text) {
            when {
                c in consonants -> out += Sound(consonants.getValue(c), "a", true)
                c in vowels -> out += Sound("", vowels.getValue(c), false)
                c in signs -> out.lastOrNull()?.let { it.vowel = signs.getValue(c); it.schwa = false }
                c == '़' -> out.lastOrNull()?.let { it.cons = nukta[it.cons] ?: it.cons }
                c == '्' -> out.lastOrNull()?.let { it.vowel = ""; it.schwa = false }
                c == 'ं' || c == 'ँ' -> out.lastOrNull()?.let { it.nasal = true; it.schwa = false }
                c == 'ः' -> {}
                c in '०'..'९' -> out += Sound((c - '०').toString(), "", false)
                else -> out += Sound(c.toString(), "", false)
            }
        }
        // Hindi writes an "a" it does not say: at the end of a word, and between V-C _ C-V.
        if (out.size > 1 && out.last().schwa) { out.last().vowel = ""; out.last().schwa = false }
        for (i in out.size - 2 downTo 1) {
            val s = out[i]
            if (s.schwa && out[i - 1].vowel.isNotEmpty() && out[i + 1].vowel.isNotEmpty() && out[i + 1].cons.isNotEmpty()) {
                s.vowel = ""; s.schwa = false
            }
        }
        return out
    }

    private fun roman(word: String): String {
        val s = sounds(word)
        return buildString {
            s.forEachIndexed { i, x ->
                append(x.cons).append(x.vowel)
                if (x.nasal) append(if (s.getOrNull(i + 1)?.cons?.firstOrNull() in setOf('p', 'b', 'm')) 'm' else 'n')
            }
        }
    }

    /** Matching key: same value for "kharcha", "kharchaa" and "खर्चा". Not meant for display. */
    fun key(word: String): String {
        var k = (if (isDevanagari(word)) roman(word) else word).lowercase()
        for ((a, b) in folds) k = k.replace(a, b)
        k = doubled.replace(k, "$1")
        if (k.length > 2 && k.endsWith("h") && k[k.length - 2] in "aeiou") k = k.dropLast(1)
        return k
    }

    private val folds = listOf(
        "aa" to "a", "ee" to "i", "oo" to "u", "ai" to "e", "ei" to "e", "au" to "o", "ou" to "o",
        "iye" to "ie", "aye" to "ae", "iya" to "ia", "chh" to "ch", "ph" to "f", "w" to "v", "z" to "j", "q" to "k", "ck" to "k",
    )
    private val doubled = Regex("([a-z])\\1+")

    /** Hinglish for the screen. English words written in Devanagari get their English spelling back. */
    fun latin(text: String): String {
        if (!isDevanagari(text)) return text
        return piece.replace(plain(text)) { m ->
            val w = m.value
            loans[w] ?: roman(w).let { r ->
                // As people type it: "kaam" and "teen" keep the double letter, "saman" and "Sunil" do not.
                val short = vowelRuns.findAll(r).count() > 1
                val head = if (r.startsWith("aa")) "aa" else ""
                val s = r.drop(head.length)
                head + (if (short) s.replace("vaa", "waa").replace("aa", "a").replace("ee", "i") else s).replace("oo", "u")
            }
        }.replace('।', '.')
    }

    private val piece = Regex("[\\u0900-\\u0963\\u0966-\\u097F]+")
    private val vowelRuns = Regex("[aeiou]+")

    private val loans: Map<String, String> = """
        मीटिंग meeting, कॉल call, बिल bill, पेट्रोल petrol, डीजल diesel, डीज़ल diesel, फोन phone, फ़ोन phone, बैंक bank, लोन loan,
        ऑफिस office, ऑफ़िस office, अलार्म alarm, टाइम time, डॉक्टर doctor, रिचार्ज recharge, मोबाइल mobile, साइट site, सीमेंट cement,
        पेमेंट payment, चेक cheque, सैलरी salary, लंच lunch, डिनर dinner, होटल hotel, टैक्सी taxi, ऑटो auto, बस bus, ट्रेन train,
        टिकट ticket, कार car, बाइक bike, गैस gas, लाइट light, पानी paani, मिनट minute, स्कूल school, फीस fees, फ़ीस fees, ईमेल email,
        मेल mail, मैसेज message, व्हाट्सएप WhatsApp, वॉक walk, जिम gym, रिपोर्ट report, फाइल file, फ़ाइल file, बैलेंस balance, लिस्ट list,
        क्लाइंट client, प्लॉट plot, सर sir, मैडम madam, लेबर labour, पार्टी party, बर्थडे birthday, इंटरनेट internet, ओके OK,
        में mein, मैं main, है hai, हैं hain, नहीं nahi, यह yeh, वह woh, और aur, रुपये rupaye, रुपए rupaye, रुपया rupaya, को ko, से se,
        ने ne, का ka, की ki, के ke, कुल kul, खर्च kharch, आया aaya, आए aaye, गया gaya, गए gaye, लिया liya, दिया diya, दिए diye,
        हुआ hua, हुए hue, बजे baje, सुबह subah, शाम shaam, रात raat, दोपहर dopahar, परसों parso, हाँ haan, हां haan, जी ji,
        हज़ार hazaar, हजार hazaar, साढ़े saadhe, डेढ़ dedh, ढाई dhai, पौने paune, सवा sava, बोलिए boliye, ठीक theek, लाख lakh,
        करोड़ crore, घंटे ghante, घंटा ghanta, महीने mahine, हफ्ते hafte, अगला agla, बाकी baaki, चाय chai, दवाई dawai, सब्ज़ी sabzi, सब्जी sabzi,
        दूध doodh, राम Ram, पूरा poora, पूरे poore, दूँगा doonga, जगाऊँगा jagaunga, बोलूँगा bolunga, जूते joote, ज़मीन zameen,
        विजिट visit, विज़िट visit, सर्विस service, प्रोजेक्ट project, मैनेजर manager, कैश cash, ऑर्डर order, शॉप shop, स्टेशन station, एयरपोर्ट airport, ऑनलाइन online, पार्सल parcel, कंपनी company, सिलेंडर cylinder, एडवांस advance, न्यूज़ news, रजिस्ट्री registry, रेंट rent, ऑफर offer, किराया kiraya, डील deal, साइन sign, मार्केट market, कमीशन commission, ईएमआई EMI,
        जनवरी January, फ़रवरी February, मार्च March, अप्रैल April, मई May, जून June, जुलाई July, अगस्त August,
        सितंबर September, अक्टूबर October, नवंबर November, दिसंबर December
    """.trim().split(',').associate { it.trim().split(' ').let { (a, b) -> plain(a) to b } }
}

/** One spoken word: [raw] as heard, [key] for matching. */
data class Tok(val raw: String, val key: String) {
    val digits: Double? get() = key.toDoubleOrNull()
}

/** Builds a set of keys from words in either script. */
fun words(list: String): Set<String> = list.trim().split(Regex("\\s+")).map(Hindi::key).toSet()

object Text {
    private val deva = Regex("[०-९]")
    private val thousands = Regex("(?<=\\d),(?=\\d)")
    private val split = Regex("(?<=\\d)(?=[a-zA-Z\\u0900-\\u097F])|(?<=[a-zA-Z\\u0900-\\u097F₹])(?=\\d)")
    private val clock = Regex("^\\d{1,2}[:.]\\d{2}$")
    private val trimmed = Regex("^[^\\p{L}\\p{M}\\p{N}₹]+|[^\\p{L}\\p{M}\\p{N}₹]+$")

    /** Sentence marks become a "|" token, which the parser treats as a break. */
    fun tokens(said: String): List<Tok> {
        val t = said.replace(deva) { (it.value[0] - '०').toString() }
            .replace(thousands, "")
            .replace("/-", " ")
            .replace("a.m.", "am").replace("p.m.", "pm").replace("A.M.", "am").replace("P.M.", "pm")
            .replace(Regex("(?i)\\brs\\.?\\s*(?=\\d)"), "rs ")
            .replace(Regex("[,;।!?\\n]+"), " | ")
            .replace(Regex("\\.(?=\\s|$)"), " | ")
        return t.split(Regex("\\s+")).flatMap { w ->
            when {
                w == "|" -> listOf(Tok("|", "|"))
                clock.matches(w) -> listOf(Tok(w, w))
                else -> w.replace(split, " ").split(' ').mapNotNull { p ->
                    val c = trimmed.replace(p, "")
                    if (c.isEmpty()) null else Tok(c, if (c[0].isDigit()) c else Hindi.key(c))
                }
            }
        }
    }
}
