package app.ram.core

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.TemporalAdjusters

/** One thing to do, taken out of what was said. [note] is for the screen, [spoken] for the voice. */
sealed interface Act {
    data class Money(
        val paise: Long, val out: Boolean, val note: String, val spoken: String,
        val party: String?, val category: Category, val day: LocalDate,
    ) : Act
    data class Todo(val note: String, val spoken: String, val due: LocalDate?) : Act
    data class Done(val note: String, val spoken: String, val keys: Set<String>) : Act
    data class Alarm(val note: String, val spoken: String, val at: LocalDateTime, val repeat: Repeat?, val waking: Boolean, val lead: Int = 0) : Act
    data class Ask(val about: About, val from: LocalDate, val to: LocalDate, val span: Span, val category: Category? = null) : Act
    /** Empty [keys] with no [paise] means the last thing saved. */
    data class Remove(val kind: Kind, val keys: Set<String>, val paise: Long? = null, val time: When? = null) : Act
    data class Snooze(val minutes: Int) : Act
    data object Stop : Act
    data object Unclear : Act

    enum class About { SPENT, RECEIVED, BALANCE, TASKS, DONE, ALARMS, DAY, TIME }
    enum class Span { TODAY, YESTERDAY, TOMORROW, DAY, WEEK, MONTH, LAST_MONTH, YEAR, ALL }
    enum class Kind { ANY, ALARM, TASK, MONEY }
}

object Brain {
    private val NAME = words("राम ram")
    private val HEY = words("हे हेलो हैलो अरे सुनो ओ hey hello hi are suno o")
    private val AND = words("और aur and फिर phir fir then तथा | plus प्लस")

    private val GIVE = words("दिया दिए दिये दी दे diya diye diye di gave give given भेजा भेजे भेजी bheja bheje bheji sent send transfer ट्रांसफर paid pay pe लौटाया लौटाए lautaya lautaye wapas वापस vapas returned चुकाया चुकाए chukaya chukaye")
    private val SPENT = words("खर्च खर्चा खर्चे ख़र्च kharch kharcha kharche spent spend लगा लगे लगी laga lage lagi भरा भरे भरी bhara bhare bhari खरीदा खरीदे खरीदी ख़रीदा kharida kharide kharidi bought buy डलवाया डलवाए dalwaya dalwaye भरवाया bharwaya करवाया karwaya karaya कराया निकले nikle nikla debit debited डेबिट कटे कटा kate kata")
    private val TAKE = words("लिया लिए लिये ली liya liye li took taken")
    private val GOT = words("मिला मिले मिली mila mile mili आया आए आये आई aaya aaye aya aye aayi aai received receive got जमा jama credit credited क्रेडिट कमाया कमाए kamaya kamaye earned earn बेचा बेचे becha beche sold income इनकम वसूल vasool")
    private val WENT = words("गया गए गये गई gaya gaye gayi chale चले chala चला")
    private val SELF_NE = words("मैंने मैने हमने maine humne hamne")
    private val ME = words("मुझे मुझको हमें mujhe mujhko hame hamein")
    private val PRONOUN = words("मैं मैंने मैने हमने मुझे मुझको मेरे मेरा मेरी अपने अपना अपनी main maine humne hamne mujhe mujhko mere mera meri apne apna apni i my we हम hum उसको उसे usko use")
    private val POST = words("में से को ने का के की पर पे mein me main se ko ne ka ke ki par pe for of on the a an to from in at and aur और लिए liye with है हैं hai hain था थे थी tha the thi ho हो hi ही bhi भी to तो ji जी is was were")
    private val HAI = words("है हैं hai hain h होगा होंगे hoga honge पड़ेगा पड़ेंगे padega padenge चाहिए chahiye")
    private val MUST = words("must need should")
    private val BARE_DUTY = words("करना जाना देना लेना भरना भेजना लाना मिलना बनाना देखना पूछना खरीदना बुलाना निकालना करनी देनी लेनी करने देने लेने karna jana dena lena bharna bhejna lana milna banana dekhna puchna poochna kharidna bulana nikalna karni deni leni karne dene lene")
    private val NOT_DUTY = words("कितना कितने कितनी अपना अपने अपनी इतना इतने उतना जितना kitna kitne kitni apna apne apni itna itne utna khana खाना ne ने")
    private val DONE_TAIL = words("गया गई गए गये दिया दी दिए लिया ली लिए gaya gayi gaye diya di diye liya li liye chuka चुका chuki चुकी")
    private val DONE_HEAD = words("हो कर ho kar निपटा nipta निपट nipat")
    private val DONE_WORD = words("खत्म ख़त्म पूरा पूरी khatam khatm poora pura puri complete completed कंप्लीट done finished finish डन किया किए किये की kiya kiye")
    private val PAST_VERB = words("मिला मिले मिली गया गए गई किया किए आया mila mile mili gaya gaye gayi kiya kiye aaya भेजा भेजी दिया दी bheja bheji diya di बनाया banaya देखा dekha खरीदा kharida called met visited sent")
    private val NOTE_WORDS = words("याद दिलाना दिलाओ दिला दिलवाना yaad dilana dilao dila dilwana remind reminder रिमाइंडर अलार्म alarm alaram लगा लगाओ लगाना laga lagao lagana set सेट लिखो लिख likho likh note नोट add ऐड जोड़ jod todo task टास्क")
    private val NOTE_TAIL = words("दो देना दे करो कर करना लो लेना दीजिए दीजिये do dena de karo kar karna lo lena dijiye me to ki कि ke के liye लिए ka का that")
    private val REMIND = words("याद yaad remind reminder रिमाइंडर अलार्म alarm alaram")
    private val WAKE = words("उठाना उठा उठाओ उठना जगाना जगा जगाओ uthana utha uthao uthna jagana jaga jagao wake")
    private val WAKE_TAIL = words("दो देना दे dena do de me up मुझे mujhe hai है")

    private val HOW_MUCH = words("कितना कितने कितनी kitna kitne kitni how much")
    private val QUESTION = words("कितना कितने कितनी क्या कब कौन kitna kitne kitni kya kab kaun kaunsa कौनसा how what when which")
    private val TELL = words("बताओ बता बताइए सुनाओ सुना दिखाओ दिखा हिसाब टोटल बैलेंस batao bata bataiye sunao suna dikhao dikha hisab hisaab total balance list लिस्ट report रिपोर्ट")
    private val BALANCE = words("हिसाब बैलेंस बचा बचे बचत hisab hisaab balance bacha bache bachat")
    private val SCHEDULE = words("शेड्यूल अलार्म मीटिंग प्रोग्राम schedule shedule alarm alarms meeting meetings program appointment कब kab when")
    private val TASK = words("काम टास्क बाकी बाक़ी करना पेंडिंग kaam kam task tasks todo baaki baki karna pending work")
    private val DID = words("किया हुआ हुए किए खत्म kiya hua hue kiye khatam done")
    private val WEEK = words("हफ्ते हफ़्ते हफ्ता hafte hafta week"); private val MONTH = words("महीने महीना mahine mahina month"); private val YEAR = words("साल saal year")
    private val LAST = words("पिछले पिछला pichle pichhle pichla pichhla last")
    private val TIME = words("टाइम समय time samay")

    private val REMOVE = words("हटाओ हटा हटाना मिटाओ मिटा डिलीट कैंसिल कैंसल रद्द hatao hata hatana mitao mita delete cancel radd remove undo अनडू galat गलत ग़लत wrong")
    private val REMOVE_NOISE = words("दो देना दे करो कर वाला वाली वाले को एंट्री do dena de karo kar wala wali wale ko entry last आखिरी आख़िरी aakhri akhri पिछला पिछली pichla pichli abhi अभी है hai the my")
    private val STOP = words("बंद रुको रुक चुप बस स्टॉप band ruko ruk chup bas stop ok ओके ठीक theek thik off quiet")
    private val STOP_TAIL = words("करो कर दो जाओ जा हो है अलार्म karo kar do jao ja ho hai alarm it ab अब")
    private val SNOOZE = words("स्नूज snooze थोड़ी थोड़ा thodi thoda")
    private val FILLER = words("अच्छा तो प्लीज चलो chalo achha acha please okay ना na जरा ज़रा zara एक ek हाँ हां haan han")
    private val UNITS = words("किलो kilo kg लीटर litre liter लीटर packet पैकेट piece पीस plate प्लेट bori बोरी bag ट्रक truck ग्राम gram dozen दर्जन kilometer km किलोमीटर percent log लोग")

    fun understand(said: String, now: LocalDateTime, ringing: Boolean = false): List<Act> {
        var t = Text.tokens(said)
        while (t.isNotEmpty() && (t[0].key in HEY && (t.size == 1 || t[1].key in NAME) || t[0].key in NAME || t[0].key == "|")) t = t.drop(1)
        if (t.isEmpty()) return listOf(Act.Unclear)

        control(t, now, ringing)?.let { return listOf(it) }
        if (isQuestion(t)) return listOf(ask(t, now))

        val acts = ArrayList<Act>()
        val parts = clauses(t)
        var day = When()
        val direction = parts.map { moneyDirection(it, null) }
        parts.forEachIndexed { i, c ->
            var w = When.read(c)
            if (w.hasDay) day = w else w = w.withDayOf(day)
            val lent = direction[i] ?: (i + 1 until parts.size).firstNotNullOfOrNull { direction[it] } ?: (i - 1 downTo 0).firstNotNullOfOrNull { direction[it] }
            act(c, w, lent, now)?.let(acts::add)
        }
        return acts.ifEmpty { listOf(Act.Unclear) }
    }

    // ---- whole-sentence commands ----

    private fun control(t: List<Tok>, now: LocalDateTime, ringing: Boolean): Act? {
        val words = t.filter { it.key != "|" && it.key !in FILLER }
        if (words.isEmpty()) return null
        if (words.size <= 4 && words.any { it.key in STOP } && words.all { it.key in STOP || it.key in STOP_TAIL }) return Act.Stop
        if (ringing || words.any { it.key in SNOOZE }) {
            val w = When.read(words)
            val mins = w.after?.toMinutes()?.toInt()
            if (words.any { it.key in SNOOZE }) return Act.Snooze(mins ?: 10)
            if (ringing && mins != null && words.size <= 5) return Act.Snooze(mins)
        }
        if (words.any { it.key in REMOVE } && !duty(words)) {
            val w = When.read(words)
            val amount = amounts(words, w.used).firstOrNull()
            val rest = words.filterIndexed { i, x -> i !in w.used && x.key !in REMOVE && x.key !in REMOVE_NOISE && x.key !in POST && (amount == null || i !in amount.from until amount.to) && x.key !in Numbers.currency }
            val alarm = rest.any { it.key in SCHEDULE } || w.hasClock
            val task = rest.any { it.key in words("काम kaam task") }
            val keys = rest.map { it.key }.filter { it !in words("अलार्म alarm reminder काम kaam task") }.toSet()
            val kind = when { alarm -> Act.Kind.ALARM; task -> Act.Kind.TASK; amount != null -> Act.Kind.MONEY; else -> Act.Kind.ANY }
            return Act.Remove(kind, keys, amount?.let { paise(it.value) }, w.takeIf { it.hasClock || it.hasDay })
        }
        return null
    }

    private fun isQuestion(t: List<Tok>): Boolean {
        val asks = t.any { it.key in QUESTION }
        if (asks) return true
        return t.any { it.key in TELL } && !duty(t) && t.none { it.key in REMIND && it.key !in SCHEDULE } && amounts(t, When.read(t).used).isEmpty()
    }

    private fun ask(t: List<Tok>, now: LocalDateTime): Act.Ask {
        val k = t.map { it.key }.toSet()
        fun has(s: Set<String>) = k.any { it in s }
        val w = When.read(t)
        val today = now.toLocalDate()
        val cat = Category.of(t)
        val past = k.any { it in words("था थे थी tha the thi yesterday") } || has(DID)
        val moneyish = has(SPENT) || has(GOT) || has(BALANCE) || has(words("पैसा पैसे paisa paise money income")) || cat != null && has(HOW_MUCH)
        val about = when {
            has(TIME) || has(HOW_MUCH) && has(words("बजे baje")) -> Act.About.TIME
            has(SPENT) && !has(words("हिसाब hisab hisaab")) -> Act.About.SPENT
            has(HOW_MUCH) && (has(GOT) || cat?.income == true) -> Act.About.RECEIVED
            has(BALANCE) || has(words("पैसा पैसे paisa paise money")) -> Act.About.BALANCE
            cat != null && has(HOW_MUCH) -> Act.About.SPENT
            has(SCHEDULE) -> Act.About.ALARMS
            has(TASK) && !(has(DID) && !has(words("करना karna बाकी baaki pending"))) -> Act.About.TASKS
            has(DID) -> Act.About.DONE
            else -> Act.About.DAY
        }
        fun of(s: Act.Span, a: LocalDate, b: LocalDate) = Act.Ask(about, a, b, s, cat)
        val first = today.withDayOfMonth(1)
        return when {
            has(WEEK) -> of(Act.Span.WEEK, today.with(TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY)), today.with(TemporalAdjusters.nextOrSame(java.time.DayOfWeek.SUNDAY)))
            has(MONTH) && has(LAST) -> of(Act.Span.LAST_MONTH, first.minusMonths(1), first.minusDays(1))
            has(MONTH) -> of(Act.Span.MONTH, first, today.with(TemporalAdjusters.lastDayOfMonth()))
            has(YEAR) -> of(Act.Span.YEAR, today.withDayOfYear(1), today.with(TemporalAdjusters.lastDayOfYear()))
            w.today -> of(Act.Span.TODAY, today, today)
            w.hasDay -> {
                val d = if (moneyish || past) w.pastDay(today) else w.futureDay(today) ?: today
                val s = when (d) { today.minusDays(1) -> Act.Span.YESTERDAY; today.plusDays(1) -> Act.Span.TOMORROW; today -> Act.Span.TODAY; else -> Act.Span.DAY }
                of(s, d, d)
            }
            about == Act.About.BALANCE || about == Act.About.TASKS || about == Act.About.ALARMS -> of(Act.Span.ALL, LocalDate.of(2000, 1, 1), LocalDate.of(2100, 1, 1))
            cat != null -> of(Act.Span.MONTH, first, today.with(TemporalAdjusters.lastDayOfMonth()))
            else -> of(Act.Span.TODAY, today, today)
        }
    }

    // ---- splitting one long breath into separate things ----

    private fun clauses(t: List<Tok>): List<List<Tok>> {
        val rough = ArrayList<MutableList<Tok>>().apply { add(ArrayList()) }
        for (x in t) if (x.key in AND) rough.add(arrayListOf(x)) else rough.last().add(x)
        val out = ArrayList<MutableList<Tok>>()
        for (raw in rough) {
            val joined = raw.firstOrNull()?.takeIf { it.key in AND }
            val c = if (joined != null) raw.drop(1) else raw
            if (c.isEmpty()) continue
            // "Ramesh aur Suresh ko 500 diye": the first half says nothing alone, so it belongs to the next.
            if (out.isNotEmpty() && !standsAlone(out.last())) {
                if (joined != null && joined.key != "|") out.last().add(joined)
                out.last().addAll(c)
            } else out.add(c.toMutableList())
        }
        if (out.size > 1 && !standsAlone(out.last())) { val tail = out.removeAt(out.lastIndex); out.last().addAll(tail) }
        return out.flatMap(::byAmount)
    }

    private fun standsAlone(c: List<Tok>): Boolean {
        val w = When.read(c)
        return amounts(c, w.used).isNotEmpty() || (w.hasClock || w.repeat != null) && c.size > w.used.size || duty(c) || finished(c) || c.any { it.key in WAKE }
    }

    /** "petrol 500 chai 50 sabzi 200" has no joining words; each amount closes or opens an item. */
    private fun byAmount(c: List<Tok>): List<List<Tok>> {
        val w = When.read(c)
        val a = amounts(c, w.used)
        if (a.size < 2 || duty(c) || w.hasClock) return listOf(c)
        val verbs = c.count { it.key in GIVE || it.key in GOT || it.key in TAKE || it.key in SPENT }
        val lead = (0 until a[0].from).filter { it !in w.used && c[it].key !in Numbers.currency }
        val cuts = if (lead.isEmpty()) a.drop(1).map { n -> if (n.from > 0 && c[n.from - 1].key in Numbers.currency && n.from - 1 >= a[0].to + 1 && c[n.from - 1].raw.lowercase() in setOf("rs", "₹")) n.from - 1 else n.from }
        else a.dropLast(1).map { n ->
            var e = n.to
            while (e < c.size && (c[e].key in Numbers.currency || verbs > 1 && (c[e].key in GIVE || c[e].key in GOT || c[e].key in TAKE || c[e].key in SPENT))) e++
            e
        }
        val edges = listOf(0) + cuts + c.size
        return edges.zipWithNext { x, y -> c.subList(x, y) }.filter { it.isNotEmpty() }
    }

    // ---- one clause ----

    private fun act(c: List<Tok>, w: When, lent: Boolean?, now: LocalDateTime): Act? {
        val today = now.toLocalDate()
        val amount = amounts(c, w.used).let { all -> all.firstOrNull { nearCurrency(c, it) } ?: all.firstOrNull { c.getOrNull(it.to)?.key in BOUGHT } ?: all.maxByOrNull { it.value } }
        val duty = duty(c)
        val waking = c.any { it.key in WAKE }
        val remind = c.any { it.key in REMIND } || waking
        val own = moneyDirection(c, amount)

        if (amount != null && !duty && !remind && (own != null || !(w.hasClock && w.hour != null))) {
            val cat = Category.of(c.filterIndexed { i, _ -> i !in w.used && i !in amount.from until amount.to })
            val sure = own ?: lent
            if (sure != null || cat != null || nearCurrency(c, amount)) return money(c, w, amount, sure ?: (cat?.income != true), cat, today)
        }
        if (finished(c) && !duty && !remind) {
            val note = note(c, w.used) { it.key !in DONE_WORD || it.key == Hindi.key("ki") }
            val cut = trim(dropDone(note))
            if (cut.isNotEmpty()) return Act.Done(show(cut), say(cut), content(cut))
        }
        val words = taskNote(c, w.used)
        if (w.hasClock || w.repeat != null || remind || w.hasDay && (duty || words.isNotEmpty())) {
            val at = w.ringAt(now, waking)
            if (at != null) return Act.Alarm(show(words), say(words), at, w.repeat, waking, w.leadAt(now))
            if (words.isNotEmpty()) return Act.Todo(show(words), say(words), w.futureDay(today))
            return null
        }
        if (duty || c.any { it.key in NOTE_WORDS || it.key in TASK }) {
            if (words.isNotEmpty()) return Act.Todo(show(words), say(words), w.futureDay(today))
        }
        return null
    }

    private val BOUGHT = words("का की के ka ki ke में mein me")

    private fun money(c: List<Tok>, w: When, n: Numbers.Num, out: Boolean, cat: Category?, today: LocalDate): Act.Money {
        val skip = w.used + (n.from until n.to)
        val party = party(c, skip, out)
        val rest = c.indices.filter { it !in skip && it !in (party?.second ?: emptySet()) }.map { c[it] }
            .filter { it.key !in Numbers.currency && it.key !in GIVE && it.key !in SPENT && it.key !in TAKE && it.key !in GOT && it.key !in WENT && it.key !in PRONOUN && it.key !in FILLER && (it.key !in DONE_WORD || it.key == "ki") && it.key !in NOTE_WORDS && it.key !in MONEY_NOISE }
        val note = trim(rest)
        val category = cat ?: if (out) Category.OTHER else Category.INCOME
        val who = party?.first
        return Act.Money(
            paise(n.value), out,
            show(note).ifEmpty { who?.let(::show) ?: category.label },
            say(note).ifEmpty { who?.let(::say) ?: category.spoken.takeIf { category != Category.OTHER } ?: "" },
            who?.let(::show), category, w.pastDay(today),
        )
    }

    private val MONEY_NOISE = words("हुआ हुए हुई hua hue hui कर kar रहा टोटल total कुल kul नकद nakad cash ही पैसा पैसे paisa paise amount भर bhar भेज bhej खरीद kharid चुका chuka दे de ले le कट kat पी पिया pi piya खाया खाई khaya khayi लाया लाए laya laye")

    /** true = money went out, false = came in, null = the clause does not say. */
    private fun moneyDirection(c: List<Tok>, amount: Numbers.Num?): Boolean? {
        val keys = c.map { it.key }
        fun at(s: Set<String>) = keys.indexOfFirst { it in s }
        val ne = keys.indexOfFirst { it == "ne" }
        val byOther = ne > 0 && keys[ne - 1] !in PRONOUN || keys.zipWithNext().any { (a, b) -> a in GIVE_EN && b == "me" }
        val me = at(ME) >= 0
        val se = at(words("से se from")) >= 0
        return when {
            at(GIVE) >= 0 && (byOther || me) && at(SELF_NE) < 0 -> false
            at(SPENT) >= 0 -> true
            // "fees jama ki" is paying in, "account mein jama hue" is receiving
            keys.zipWithNext().any { (a, b) -> a == "jama" && b in DEPOSITED } -> true
            at(GOT) >= 0 -> false
            at(GIVE) >= 0 -> true
            at(TAKE) >= 0 -> if (se && at(words("का की के ka ki ke")) < 0 && Category.of(c)?.let { it == Category.LOAN } != false) false else true
            at(WENT) >= 0 && (amount != null || amounts(c, When.read(c).used).isNotEmpty()) -> true
            else -> null
        }
    }

    private val DEPOSITED = words("की किया किए कर करा कराया कराई करवाया ki kiya kiye kar kara karaya karayi karwaya")
    private val GIVE_EN = words("gave paid sent give")

    /** The person: words before "ko / se / ne", or after "to / from". */
    private fun party(c: List<Tok>, skip: Set<Int>, out: Boolean): Pair<List<Tok>, Set<Int>>? {
        val marks = if (out) words("को ko") else words("से ने se ne")
        val m = c.indices.firstOrNull { it !in skip && c[it].key in marks }
        if (m != null) {
            var s = m
            // "doodh wale ko": here the thing names the person
            val trader = m > 1 && c[m - 1].key in WALA
            while (s > 0 && s - 1 !in skip && c[s - 1].key !in PARTY_STOP && (trader || Category.of(listOf(c[s - 1])) == null) && !isVerb(c[s - 1].key)) s--
            val who = (s until m).map { c[it] }
            if (who.isNotEmpty() && who.none { it.key in PRONOUN }) return who to (s..m).toSet()
        }
        val e = c.indices.firstOrNull { it !in skip && !Hindi.isDevanagari(c[it].raw) && c[it].raw.lowercase() == (if (out) "to" else "from") }
        if (e != null) {
            val who = (e + 1 until c.size).takeWhile { it !in skip && c[it].key !in POST && !isVerb(c[it].key) }
            if (who.isNotEmpty()) return who.map { c[it] } to (listOf(e) + who).toSet()
        }
        if (out && e == null) {
            // "gave Ramesh 500"
            val g = c.indices.firstOrNull { c[it].key in GIVE_EN }
            val who = if (g == null) emptyList() else (g + 1 until c.size).takeWhile { it !in skip && c[it].key !in POST && c[it].key !in Numbers.currency && Category.of(listOf(c[it])) == null }
            if (who.isNotEmpty() && c[who[0]].key != "me") return who.map { c[it] } to who.toSet()
        }
        return null
    }

    private val PARTY_STOP = words("में का की के mein me ka ke ki आज aaj से se को ko ने ne लिए liye") + PRONOUN
    private val WALA = words("वाले वाली वाला wale wali wala")
    private fun isVerb(k: String) = k in GIVE || k in SPENT || k in TAKE || k in GOT || k in WENT || k in Numbers.currency

    private fun amounts(c: List<Tok>, used: Set<Int>): List<Numbers.Num> {
        val out = ArrayList<Numbers.Num>()
        var i = 0
        while (i < c.size) {
            val n = if (i in used) null else Numbers.at(c, i)
            if (n == null) { i++; continue }
            val unit = c.getOrNull(n.to)?.key
            val counted = unit != null && (unit in UNITS || unit in Numbers.timeUnits && unit !in Numbers.currency)
            if (!counted && n.value > 0 && (n.value >= 10 || nearCurrency(c, n))) out += n
            i = n.to
        }
        // "2 logon ka khana 300 rupaye": once a currency is named, bare numbers beside it are not money.
        return if (out.any { nearCurrency(c, it) } && out.size > 1 && out.any { !nearCurrency(c, it) && it.value < 10 }) out.filter { nearCurrency(c, it) } else out
    }

    private fun nearCurrency(c: List<Tok>, n: Numbers.Num) =
        c.getOrNull(n.to)?.key?.let { it in Numbers.currency } == true || n.from > 0 && c[n.from - 1].raw.lowercase() in setOf("rs", "₹", "inr", "रु")

    private fun duty(c: List<Tok>): Boolean {
        for (i in c.indices) {
            val k = c[i].key
            val next = c.getOrNull(i + 1)?.key
            val verbal = k.length > 2 && (k.endsWith("na") || k.endsWith("ne") || k.endsWith("ni")) && k !in NOT_DUTY
            if (verbal && next != null && next in HAI && Category.of(listOf(c[i])) == null) return true
            if (!Hindi.isDevanagari(c[i].raw) && (k in MUST || c[i].raw.equals("have", true) && next == "to")) return true
        }
        return c.isNotEmpty() && c.last().key in BARE_DUTY
    }

    private fun finished(c: List<Tok>): Boolean {
        for (i in c.indices) {
            if (c[i].key in DONE_HEAD && c.getOrNull(i + 1)?.key?.let { it in DONE_TAIL } == true) return true
            if (c[i].key in DONE_WORD && c[i].key != "ki") return true
        }
        val last = c.lastOrNull { it.key !in HAI }?.key
        return last != null && (last in PAST_VERB || c.size > 1 && last in DONE_TAIL)
    }

    private fun dropDone(t: List<Tok>): List<Tok> {
        val out = ArrayList<Tok>()
        var i = 0
        while (i < t.size) {
            if (t[i].key in DONE_HEAD && t.getOrNull(i + 1)?.key?.let { it in DONE_TAIL } == true) { i += 2; continue }
            out += t[i]; i++
        }
        return out
    }

    private inline fun note(c: List<Tok>, used: Set<Int>, keep: (Tok) -> Boolean) =
        c.filterIndexed { i, x -> i !in used && x.key !in FILLER && x.key !in SELF_NE && x.key != "|" && keep(x) }

    /** What is left to remember once "yaad dila dena", "alarm laga do", "utha dena" and the time are gone. */
    private fun taskNote(c: List<Tok>, used: Set<Int>): List<Tok> {
        val out = ArrayList<Tok>()
        var tail: Set<String>? = null
        c.forEachIndexed { i, x ->
            if (i in used || x.key in FILLER || x.key == "|") return@forEachIndexed
            if (x.key in NOTE_WORDS) { tail = NOTE_TAIL; return@forEachIndexed }
            if (x.key in WAKE) { tail = WAKE_TAIL; return@forEachIndexed }
            if (tail != null && x.key in tail!!) return@forEachIndexed
            tail = null
            if (x.key in PLAIN_HAI || x.key in ME) return@forEachIndexed
            out += x
        }
        val t = trim(out)
        return if (t.all { it.key in TASK }) emptyList() else if (t.firstOrNull()?.key in words("काम kaam task")) trim(t.drop(1)) else t
    }

    private val PLAIN_HAI = words("है हैं hai hain")

    private fun trim(t: List<Tok>): List<Tok> {
        var a = 0
        var b = t.size
        while (a < b && (t[a].key in POST || t[a].key in PRONOUN || t[a].key == "|")) a++
        while (b > a && (t[b - 1].key in POST || t[b - 1].key == "|")) b--
        // Taking "5000" out of "Sharma ji ka 5000 ka cheque" leaves "ka ka".
        return t.subList(a, b).filterIndexed { i, x -> i == 0 || x.key !in POST || x.key != t[a + i - 1].key }
    }

    /** Words that identify a task, for matching "bijli bill ho gaya" to "bijli ka bill bharna". */
    fun content(t: List<Tok>): Set<String> = t.map { it.key }.filter { it !in POST && it !in DONE_WORD && it !in words("वाला वाली वाले wala wali wale काम kaam") }.toSet()
    fun content(s: String): Set<String> = content(Text.tokens(s))

    /** How well [said] names a saved item, 0..1. */
    fun match(said: Set<String>, saved: String): Double {
        val have = content(saved)
        if (said.isEmpty() || have.isEmpty()) return 0.0
        return said.count { it in have }.toDouble() / minOf(said.size, have.size)
    }

    private fun show(t: List<Tok>) = t.joinToString(" ") { Hindi.latin(it.raw) }.replace(" :", ":")
    private fun say(t: List<Tok>) = t.joinToString(" ") { it.raw }
    private fun paise(v: Double) = Math.round(v * 100)
}
