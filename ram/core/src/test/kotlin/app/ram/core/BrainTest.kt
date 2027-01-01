package app.ram.core

import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class BrainTest {
    // A Friday, three in the afternoon.
    private val now = LocalDateTime.of(2027, 1, 1, 15, 0)
    private fun d(s: String) = LocalDate.parse(s)

    /** Short form, so a whole conversation fits on one screen. */
    private fun brief(said: String, at: LocalDateTime = now, ringing: Boolean = false) = Brain.understand(said, at, ringing).joinToString(" + ") { a ->
        when (a) {
            is Act.Money -> (if (a.out) "-" else "+") + a.paise / 100 + (if (a.paise % 100 != 0L) "." + a.paise % 100 else "") + " " + a.note +
                (a.party?.let { " @$it" } ?: "") + " [${a.category}]" + (if (a.day != at.toLocalDate()) " ${a.day}" else "")
            is Act.Todo -> "todo ${a.note}" + (a.due?.let { " $it" } ?: "")
            is Act.Done -> "done ${a.note}"
            is Act.Alarm -> "alarm ${a.at} ${a.note}".trim() + (a.repeat?.let { " ${it.code()}" } ?: "") + (if (a.waking) " WAKE" else "")
            is Act.Ask -> "ask ${a.about} ${a.span}" + (a.category?.let { " $it" } ?: "")
            is Act.Remove -> "remove ${a.kind} ${a.keys.joinToString(",")}".trim() + (a.paise?.let { " ${it / 100}" } ?: "")
            is Act.Snooze -> "snooze ${a.minutes}"
            Act.Stop -> "stop"
            Act.Unclear -> "?"
        }
    }

    private fun check(vararg pairs: Pair<String, String>) {
        val bad = pairs.mapNotNull { (said, want) -> brief(said).let { if (it == want) null else "\n  \"$said\"\n    want $want\n    got  $it" } }
        assertEquals("", bad.joinToString(""), "${bad.size} of ${pairs.size} wrong")
    }

    @Test fun moneyOut() = check(
        "500 rupaye petrol mein kharch kiye" to "-500 petrol [FUEL]",
        "पेट्रोल में 500 रुपये खर्च हुए" to "-500 petrol [FUEL]",
        "500 ka petrol dalwaya" to "-500 petrol [FUEL]",
        "Ramesh ko 2000 diye" to "-2000 Ramesh @Ramesh [OTHER]",
        "रमेश को 2000 रुपये दिए" to "-2000 ramesh @ramesh [OTHER]",
        "Ramesh ko do hazaar udhaar diye" to "-2000 udhaar @Ramesh [LOAN]",
        "maine Sharma ji ko 5,000 rupaye bheje" to "-5000 Sharma @Sharma ji [OTHER]".replace("Sharma @", "Sharma ji @"),
        "bijli ka bill 1200 bhar diya" to "-1200 bijli ka bill [BILLS]",
        "बिजली का बिल बारह सौ रुपये भरा" to "-1200 bijli ka bill [BILLS]",
        "paid 300 for lunch" to "-300 lunch [FOOD]",
        "gave Ramesh 500 rupees" to "-500 Ramesh @Ramesh [OTHER]",
        "kal 800 ki sabzi li" to "-800 sabzi [HOME] 2026-12-31",
        "2 kilo aloo 80 rupaye" to "-80 2 kilo aloo [HOME]",
        "chai 20 rupaye" to "-20 chai [FOOD]",
        "site par cement ke 24,500 lage" to "-24500 site par cement [SITE]",
        "parso doctor ko 700 diye" to "-700 doctor [HEALTH] 2026-12-30",
    )

    @Test fun moneyIn() = check(
        "Sharma ji se 5000 mile" to "+5000 Sharma ji @Sharma ji [INCOME]",
        "शर्मा जी से पांच हज़ार रुपये मिले" to "+5000 sharma ji @sharma ji [INCOME]",
        "salary 25000 aayi" to "+25000 salary [SALARY]",
        "received 10000 from Rahul" to "+10000 Rahul @Rahul [INCOME]",
        "Ramesh ne 500 rupaye diye" to "+500 Ramesh @Ramesh [INCOME]",
        "Ramesh ne 2000 wapas kiye" to "+2000 Ramesh @Ramesh [INCOME]",
        "plot ka commission dhai lakh aaya" to "+250000 plot ka commission [INCOME]",
        "Rahul se 3000 udhaar liye" to "+3000 udhaar @Rahul [LOAN]",
        "Rahul paid me 400" to "+400 Rahul [INCOME]",
    )

    @Test fun manyAtOnce() = check(
        "500 petrol mein aur 200 chai mein kharch kiye" to "-500 petrol [FUEL] + -200 chai [FOOD]",
        "petrol 500 chai 50 sabzi 200" to "-500 petrol [FUEL] + -50 chai [FOOD] + -200 sabzi [HOME]",
        "Sharma ji se 5000 mile aur 2000 Ramesh ko diye" to "+5000 Sharma ji @Sharma ji [INCOME] + -2000 Ramesh @Ramesh [OTHER]",
        "Ramesh aur Suresh ko 500 diye" to "-500 Ramesh aur Suresh @Ramesh aur Suresh [OTHER]",
        "doodh aur bread 80 rupaye" to "-80 doodh aur bread [HOME]",
        "kal 5 baje meeting hai aur 7 baje dinner" to "alarm 2027-01-02T17:00 meeting + alarm 2027-01-02T07:00 dinner",
        "subah 6 baje utha dena aur 500 petrol mein kharch" to "alarm 2027-01-02T06:00 WAKE + -500 petrol [FUEL]",
        "bijli bill bharna hai aur Sharma ji ko call karna hai" to "todo bijli bill bharna + todo Sharma ji ko call karna",
        "पेट्रोल में 500 खर्च हुए, शर्मा जी से 5000 मिले और शाम 5 बजे मीटिंग है" to
            "-500 petrol [FUEL] + +5000 sharma ji @sharma ji [INCOME] + alarm 2027-01-01T17:00 meeting",
    )

    @Test fun schedules() = check(
        "shaam 5 baje meeting hai Sharma ji ke saath" to "alarm 2027-01-01T17:00 meeting Sharma ji ke saath",
        "शाम 5 बजे मीटिंग है" to "alarm 2027-01-01T17:00 meeting",
        "kal subah 7 baje utha dena" to "alarm 2027-01-02T07:00 WAKE",
        "subah saadhe 5 baje uthana" to "alarm 2027-01-02T05:30 WAKE",
        "10 minute baad yaad dilana gas band karna hai" to "alarm 2027-01-01T15:10 gas band karna",
        "दस मिनट बाद याद दिलाना गैस बंद करना है" to "alarm 2027-01-01T15:10 gas band karna",
        "aadhe ghante baad chai" to "alarm 2027-01-01T15:30 chai",
        "ek ghante baad call karna" to "alarm 2027-01-01T16:00 call karna",
        "dedh ghante baad dawai leni hai" to "alarm 2027-01-01T16:30 dawai leni",
        "roz subah 6 baje walk" to "alarm 2027-01-02T06:00 walk W1234567",
        "har somvar 10 baje site visit" to "alarm 2027-01-04T10:00 site visit W1",
        "har mahine 5 tareekh ko EMI bharna hai" to "alarm 2027-01-05T09:00 EMI bharna M5",
        "har 2 ghante paani peena hai" to "alarm 2027-01-01T17:00 paani peena E120",
        "kal bijli ka bill bharna hai" to "alarm 2027-01-02T09:00 bijli ka bill bharna",
        "15 January ko registry hai" to "alarm 2027-01-15T09:00 registry",
        "Monday ko 3 baje Rahul se milna hai" to "alarm 2027-01-04T15:00 Rahul se milna",
        "raat 12 baje dawai" to "alarm 2027-01-02T00:00 dawai",
        "remind me to call Rahul at 5 pm" to "alarm 2027-01-01T17:00 call Rahul",
        "5:30 बजे दवाई" to "alarm 2027-01-01T17:30 dawai",
        "paune chhe baje nikalna hai" to "alarm 2027-01-01T17:45 nikalna",
        "5 baje meeting hai 15 minute pehle yaad dilana" to "alarm 2027-01-01T16:45 meeting",
        "kal Ramesh ko 500 dene hain" to "alarm 2027-01-02T09:00 Ramesh ko 500 dene",
        "subah 6 baje ka alarm laga do" to "alarm 2027-01-02T06:00",
        "2 din baad gaadi ki service" to "alarm 2027-01-03T09:00 gaadi ki service",
    )

    @Test fun work() = check(
        "Sharma ji ko call karna hai" to "todo Sharma ji ko call karna",
        "शर्मा जी को कॉल करना है" to "todo sharma ji ko call karna",
        "kaam likho site ka naksha banwana hai" to "todo site ka naksha banwana",
        "bijli bill ho gaya" to "done bijli bill",
        "call wala kaam ho gaya" to "done call wala kaam",
        "आज साइट विजिट किया" to "done site visit",
        "site visit complete" to "done site visit",
        "Ramesh ko 500 dene hain" to "todo Ramesh ko 500 dene",
    )

    @Test fun questions() = check(
        "aaj kitna kharch hua" to "ask SPENT TODAY",
        "आज कितना खर्च हुआ" to "ask SPENT TODAY",
        "is mahine petrol mein kitna kharch hua" to "ask SPENT MONTH FUEL",
        "is mahine kitna aaya" to "ask RECEIVED MONTH",
        "balance kitna hai" to "ask BALANCE ALL",
        "kal ka hisab batao" to "ask BALANCE YESTERDAY",
        "aaj kya kaam hai" to "ask TASKS TODAY",
        "kal kya karna hai" to "ask TASKS TOMORROW",
        "aaj kya kiya" to "ask DONE TODAY",
        "kal ka schedule kya hai" to "ask ALARMS TOMORROW",
        "agla alarm kab hai" to "ask ALARMS ALL",
        "kitne baje hain" to "ask TIME TODAY",
        "aaj ka din batao" to "ask DAY TODAY",
    )

    @Test fun controls() = check(
        "band karo" to "stop",
        "बंद करो" to "stop",
        "ok" to "stop",
        "galat hai" to "remove ANY",
        "undo" to "remove ANY",
        "5 baje wala alarm hatao" to "remove ALARM",
        "500 wali entry hatao" to "remove MONEY 500",
        "meeting cancel kar do" to "remove ALARM miting".replace("miting", Hindi.key("meeting")),
        "kuch bhi bakwas" to "?",
    )

    @Test fun ringing() {
        assertEquals("snooze 15", brief("15 minute baad", ringing = true))
        assertEquals("snooze 10", brief("snooze"))
        assertEquals("stop", brief("Ram band karo", ringing = true))
    }

    @Test fun everydaySentences() = check(
        "मैंने 200 रुपये की चाय पी" to "-200 chai [FOOD]",
        "दूध वाले को 1500 दे दिए" to "-1500 doodh wale @doodh wale [HOME]",
        "राशन का सामान लाया 2300 रुपये का" to "-2300 rashan ka saman [HOME]",
        "सुनील से 15000 एडवांस मिला" to "+15000 advance @sunil [INCOME]",
        "शर्मा जी का 5000 का चेक आया" to "+5000 sharma ji ka cheque [INCOME]",
        "beti ki fees 12000 jama ki" to "-12000 beti ki fees [STUDY]",
        "account mein 5000 jama hue" to "+5000 account [INCOME]",
        "gaadi ki EMI 8500 kat gayi" to "-8500 gaadi ki EMI [BILLS]",
        "मजदूर को 800 रुपये दिए और सीमेंट के 12000" to "-800 majdur [SITE] + -12000 cement [SITE]",
        "राजेश से मिल लिया" to "done rajesh se mil liya",
        "अगले महीने की 10 तारीख को बीमा भरना है" to "alarm 2027-02-10T09:00 bima bharna",
        "20 जनवरी को रजिस्ट्री है सुबह 11 बजे" to "alarm 2027-01-20T11:00 registry",
        "दूध वाले को 1500 देना है" to "todo doodh wale ko 1500 dena",
        "meeting with Sharma tomorrow at 3 pm" to "alarm 2027-01-02T15:00 meeting with Sharma",
        "wake me up at 6 am" to "alarm 2027-01-02T06:00 WAKE",
        "पिछले महीने कितनी कमाई हुई" to "ask RECEIVED LAST_MONTH INCOME",
        "chalo theek hai" to "stop",
    )

    @Test fun nameIsIgnored() = check(
        "Hey Ram 500 petrol" to "-500 petrol [FUEL]",
        "राम शाम 5 बजे मीटिंग" to "alarm 2027-01-01T17:00 meeting",
    )

    @Test fun clockOnlyPicksWakingHours() {
        val evening = now.withHour(18)
        assertEquals("alarm 2027-01-02T17:00 meeting", brief("5 baje meeting hai", evening))
        assertEquals("alarm 2027-01-01T19:00 dinner", brief("7 baje dinner", evening))
        assertEquals("alarm 2027-01-02T05:00 WAKE", brief("5 baje utha dena", evening))
    }

    @Test fun numbers() {
        fun n(s: String) = Numbers.at(Text.tokens(s), 0)?.value
        assertEquals(250.0, n("do sau pachas"))
        assertEquals(2500.0, n("ढाई हज़ार"))
        assertEquals(150000.0, n("dedh lakh"))
        assertEquals(3500.0, n("साढ़े तीन हज़ार"))
        assertEquals(125.0, n("sava sau"))
        assertEquals(175000.0, n("पौने दो लाख"))
        assertEquals(2499999.0, n("24,99,999"))
        assertEquals(2499999.0, n("चौबीस लाख निन्यानवे हज़ार नौ सौ निन्यानवे"))
        assertEquals(5000.0, n("5k"))
        assertEquals(5500.0, n("5 hazaar 500"))
        assertEquals(125.0, n("one hundred twenty five"))
        assertEquals(null, n("do"))
    }

    @Test fun repeatsRollForward() {
        val at = LocalDateTime.of(2027, 1, 31, 9, 0)
        assertEquals(LocalDateTime.of(2027, 2, 28, 9, 0), Repeat(monthDay = 31).next(at, at.toLocalTime()))
        assertEquals(LocalDateTime.of(2027, 2, 1, 9, 0), Repeat.DAILY.next(at, at.toLocalTime()))
        listOf(Repeat.DAILY, Repeat(monthDay = 5), Repeat(everyMinutes = 120)).forEach { assertEquals(it, Repeat.parse(it.code())) }
    }

    @Test fun doneFindsTheTask() {
        val done = assertIs<Act.Done>(Brain.understand("bijli bill ho gaya", now).single())
        assertEquals(1.0, Brain.match(done.keys, "bijli ka bill bharna"))
        assertEquals(0.0, Brain.match(done.keys, "Sharma ji ko call karna"))
    }
}
