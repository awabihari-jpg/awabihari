package app.ram.core

enum class Category(val label: String, val spoken: String, list: String, val income: Boolean = false) {
    FUEL("Petrol", "पेट्रोल", "पेट्रोल डीजल डीज़ल petrol diesel disel fuel cng"),
    FOOD("Khana", "खाने", "खाना खाने चाय लंच डिनर नाश्ता समोसा होटल कॉफी कोल्ड khana khane chai tea lunch dinner nashta breakfast samosa hotel restaurant coffee snacks zomato swiggy pizza"),
    HOME("Ghar", "घर", "दूध सब्जी सब्ज़ी राशन आटा चावल दाल तेल चीनी फल आलू प्याज doodh dudh milk sabzi sabji ration rashan grocery kirana किराना aata chawal daal tel cheeni phal fruits aloo pyaz bread gas गैस cylinder सिलेंडर"),
    BILLS("Bill", "बिल", "बिजली बिल रिचार्ज मोबाइल इंटरनेट वाईफाई पानी bijli bill electricity recharge mobile internet wifi water emi ईएमआई किस्त kist insurance बीमा"),
    RENT("Kiraya", "किराये", "किराया किराये kiraya kiraye rent"),
    TRAVEL("Safar", "सफ़र", "ऑटो टैक्सी बस ट्रेन टिकट कैब ओला उबर टोल auto taxi bus train ticket cab ola uber flight toll metro rickshaw रिक्शा parking पार्किंग"),
    HEALTH("Dawai", "दवाई", "दवाई दवा डॉक्टर अस्पताल dawai dawa medicine doctor hospital test checkup"),
    SHOPPING("Kharidari", "ख़रीदारी", "कपड़े कपड़ा जूते शॉपिंग kapde kapda joote shoes shopping shirt amazon flipkart"),
    SITE("Site", "साइट", "सीमेंट सरिया ईंट बालू गिट्टी मजदूरी मज़दूरी मजदूर मज़दूर लेबर मिस्त्री cement sariya eent balu gitti majduri mazdoori majdoor mazdoor labour labor mistri"),
    STUDY("Padhai", "पढ़ाई", "फीस फ़ीस स्कूल किताब कॉपी fees fee school tuition kitab book copy"),
    LOAN("Udhaar", "उधार", "उधार लोन कर्ज कर्ज़ udhaar udhar loan karz karj"),
    SALARY("Salary", "सैलरी", "सैलरी तनख्वाह तनख़्वाह वेतन पगार salary tankhwah tankha vetan pagar", income = true),
    INCOME("Kamai", "कमाई", "कमाई कमीशन ब्याज मुनाफा kamai commission byaj interest munafa profit bonus बोनस", income = true),
    OTHER("Anya", "बाकी", "other");

    val keys: Set<String> = words(list)

    companion object {
        fun of(t: List<Tok>): Category? = t.firstNotNullOfOrNull { x -> entries.firstOrNull { it != OTHER && x.key in it.keys } }
    }
}
