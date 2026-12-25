package io.github.herotux.shwen.data.bank

data class BankIdentity(
    val code: String,
    val name: String,
    val colorHex: Long,
    val cardPrefixes: List<String>,
    val ibanCodes: List<String>
)

object BankCardRules {
    private val banks = listOf(
        BankIdentity("blubank", "بلوبانک", 0xFF004B87, listOf("62198618", "62198619"), listOf("056")),
        BankIdentity("melli", "بانک ملی ایران", 0xFF0284C7, listOf("603799", "170019"), listOf("017")),
        BankIdentity("sepah", "بانک سپه", 0xFFD97706, listOf("589210", "627381", "639599", "504172"), listOf("015")),
        BankIdentity("mellat", "بانک ملت", 0xFFDC2626, listOf("610433", "991975"), listOf("012")),
        BankIdentity("saderat", "بانک صادرات ایران", 0xFF1E3A8A, listOf("603769", "903769"), listOf("019")),
        BankIdentity("tejarat", "بانک تجارت", 0xFF2563EB, listOf("585983", "627353"), listOf("018")),
        BankIdentity("keshavarzi", "بانک کشاورزی", 0xFF15803D, listOf("603770", "639217"), listOf("016")),
        BankIdentity("maskan", "بانک مسکن", 0xFFEA580C, listOf("628023"), listOf("014")),
        BankIdentity("refah", "بانک رفاه کارگران", 0xFF4338CA, listOf("589463"), listOf("013")),
        BankIdentity("pasargad", "بانک پاسارگاد", 0xFFCA8A04, listOf("639347", "502229"), listOf("057")),
        BankIdentity("saman", "بانک سامان", 0xFF0284C7, listOf("621986"), listOf("056")),
        BankIdentity("parsian", "بانک پارسیان", 0xFFB91C1C, listOf("622106", "639194", "627884"), listOf("054")),
        BankIdentity("eghtesad_novin", "بانک اقتصاد نوین", 0xFF7E22CE, listOf("627412"), listOf("055")),
        BankIdentity("karafarin", "بانک کارآفرین", 0xFF16A34A, listOf("627488", "502910"), listOf("053")),
        BankIdentity("sina", "بانک سینا", 0xFF2563EB, listOf("639346"), listOf("059")),
        BankIdentity("sarmayeh", "بانک سرمایه", 0xFF4338CA, listOf("639607"), listOf("058")),
        BankIdentity("shahr", "بانک شهر", 0xFFDC2626, listOf("502806", "504706"), listOf("061")),
        BankIdentity("dey", "بانک دی", 0xFF0284C7, listOf("502938"), listOf("066")),
        BankIdentity("ayandeh", "بانک آینده", 0xFF854D0E, listOf("636214"), listOf("062")),
        BankIdentity("gardeshgari", "بانک گردشگری", 0xFF7F1D1D, listOf("505416", "505426"), listOf("064")),
        BankIdentity("iran_zamin", "بانک ایران زمین", 0xFF7C2D12, listOf("505785"), listOf("069")),
        BankIdentity("khavarmianeh", "بانک خاورمیانه", 0xFF1E293B, listOf("585947"), listOf("078")),
        BankIdentity("mehr_iran", "بانک قرض‌الحسنه مهر ایران", 0xFF047857, listOf("606373"), listOf("060")),
        BankIdentity("resalat", "بانک قرض‌الحسنه رسالت", 0xFF1D4ED8, listOf("504172"), listOf("070")),
        BankIdentity("post", "پست بانک ایران", 0xFF065F46, listOf("627760"), listOf("021")),
        BankIdentity("tosee_taavon", "بانک توسعه تعاون", 0xFF1E3A8A, listOf("502908"), listOf("051")),
        BankIdentity("tosee_saderat", "بانک توسعه صادرات ایران", 0xFF0284C7, listOf("627648", "207177"), listOf("020")),
        BankIdentity("sanat_madan", "بانک صنعت و معدن", 0xFF064E3B, listOf("627961"), listOf("022")),
        BankIdentity("melal", "موسسه اعتباری ملل", 0xFF991B1B, listOf("606256"), listOf("075")),
        BankIdentity("noor", "موسسه اعتباری نور", 0xFF1E293B, listOf("507677"), listOf("080"))
    )

    private val unknown = BankIdentity("unknown", "بانک شناسایی‌نشده", 0xFF52616B, emptyList(), emptyList())

    fun normalizeDigits(value: String): String = value.map { ch ->
        when (ch) {
            in '۰'..'۹' -> ('0'.code + ch.code - '۰'.code).toChar()
            in '٠'..'٩' -> ('0'.code + ch.code - '٠'.code).toChar()
            else -> ch
        }
    }.joinToString("").filter { it.isLetterOrDigit() }.uppercase()

    fun byCode(code: String): BankIdentity = banks.firstOrNull { it.code == code } ?: unknown

    fun detect(cardNumber: String, iban: String? = null): BankIdentity {
        val digits = normalizeDigits(cardNumber).filter(Char::isDigit)
        banks.firstOrNull { bank -> bank.cardPrefixes.any { digits.startsWith(it) } }?.let { return it }
        val normalizedIban = normalizeIban(iban.orEmpty())
        val ibanCode = normalizedIban.takeIf { it.startsWith("IR") && it.length == 26 }?.substring(4, 7)
        return banks.firstOrNull { bank -> ibanCode != null && ibanCode in bank.ibanCodes } ?: unknown
    }

    fun isValidCardNumber(value: String): Boolean {
        val digits = normalizeDigits(value).filter(Char::isDigit)
        if (digits.length != 16) return false
        var sum = 0
        digits.reversed().forEachIndexed { index, char ->
            var number = char.digitToInt()
            if (index % 2 == 1) {
                number *= 2
                if (number > 9) number -= 9
            }
            sum += number
        }
        return sum % 10 == 0
    }

    fun normalizeIban(value: String): String = normalizeDigits(value)

    fun isValidIranianIban(value: String): Boolean {
        val iban = normalizeIban(value)
        if (!iban.startsWith("IR") || iban.length != 26 || !iban.drop(2).all(Char::isDigit)) return false
        val rearranged = iban.drop(4) + iban.take(4)
        val numeric = buildString {
            rearranged.forEach { ch ->
                if (ch.isDigit()) append(ch) else append((ch.code - 55).toString())
            }
        }
        var remainder = 0
        numeric.forEach { digit -> remainder = (remainder * 10 + digit.digitToInt()) % 97 }
        return remainder == 1
    }
}
