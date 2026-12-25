package io.github.herotux.shwen.data.bank

data class BankIdentity(val code: String, val name: String, val colorHex: Long)

object BankCardRules {
    private val banks = listOf(
        BankIdentity("603799", "بانک ملی ایران", 0xFF174A8B),
        BankIdentity("589210", "بانک سپه", 0xFF1E5B3A),
        BankIdentity("627648", "بانک توسعه صادرات", 0xFF1F5C78),
        BankIdentity("627961", "بانک صنعت و معدن", 0xFF345A83),
        BankIdentity("603770", "بانک کشاورزی", 0xFF397A3C),
        BankIdentity("628023", "بانک مسکن", 0xFFB36B25),
        BankIdentity("627760", "پست بانک ایران", 0xFF3B7A58),
        BankIdentity("502908", "بانک توسعه تعاون", 0xFF3C7C9B),
        BankIdentity("627412", "بانک اقتصاد نوین", 0xFF9B1C31),
        BankIdentity("622106", "بانک پارسیان", 0xFF1C5D91),
        BankIdentity("502229", "بانک پاسارگاد", 0xFF9C762D),
        BankIdentity("627488", "بانک کارآفرین", 0xFF284E70),
        BankIdentity("621986", "بانک سامان", 0xFF2D7A9B),
        BankIdentity("639346", "بانک سینا", 0xFF9D2938),
        BankIdentity("639607", "بانک سرمایه", 0xFF3B557C),
        BankIdentity("502806", "بانک شهر", 0xFF1D4D83),
        BankIdentity("502938", "بانک دی", 0xFF477E9B),
        BankIdentity("603769", "بانک صادرات ایران", 0xFF176B9A),
        BankIdentity("610433", "بانک ملت", 0xFFB32332),
        BankIdentity("991975", "بانک ملت", 0xFFB32332),
        BankIdentity("627353", "بانک تجارت", 0xFF1E5D3C),
        BankIdentity("589463", "بانک رفاه کارگران", 0xFF246E91),
        BankIdentity("627381", "بانک انصار", 0xFF3C7D48),
        BankIdentity("505416", "بانک گردشگری", 0xFF9B6B28),
        BankIdentity("636949", "بانک حکمت ایرانیان", 0xFF426F8B),
        BankIdentity("505785", "بانک ایران زمین", 0xFF2C8A80),
        BankIdentity("585949", "بانک خاورمیانه", 0xFF5C667A),
        BankIdentity("636214", "بانک آینده", 0xFF9A2435),
        BankIdentity("505809", "بانک خاورمیانه", 0xFF5C667A)
    )

    fun normalizeDigits(value: String): String = value.map { ch ->
        when (ch) {
            in '۰'..'۹' -> ('0'.code + ch.code - '۰'.code).toChar()
            in '٠'..'٩' -> ('0'.code + ch.code - '٠'.code).toChar()
            else -> ch
        }
    }.joinToString("").filter { it.isLetterOrDigit() }.uppercase()

    fun detect(cardNumber: String, iban: String? = null): BankIdentity {
        val digits = normalizeDigits(cardNumber).filter(Char::isDigit)
        banks.firstOrNull { digits.startsWith(it.code) }?.let { return it }

        val normalizedIban = normalizeIban(iban.orEmpty())
        val ibanBankCode = normalizedIban.takeIf { it.startsWith("IR") && it.length == 26 }
            ?.substring(4, 7)
        val ibanBank = when (ibanBankCode) {
            "017" -> banks.first { it.code == "603799" }
            "018" -> banks.first { it.code == "627353" }
            "012" -> banks.first { it.code == "610433" }
            "013" -> banks.first { it.code == "589463" }
            "015" -> banks.first { it.code == "589210" }
            "016" -> banks.first { it.code == "603770" }
            "019" -> banks.first { it.code == "603769" }
            "021" -> banks.first { it.code == "627760" }
            "022" -> banks.first { it.code == "502908" }
            "054" -> banks.first { it.code == "622106" }
            "055" -> banks.first { it.code == "627412" }
            "056" -> banks.first { it.code == "621986" }
            "057" -> banks.first { it.code == "502229" }
            "058" -> banks.first { it.code == "639607" }
            "059" -> banks.first { it.code == "639346" }
            "061" -> banks.first { it.code == "502806" }
            "062" -> banks.first { it.code == "636214" }
            "066" -> banks.first { it.code == "502938" }
            "069" -> banks.first { it.code == "505785" }
            else -> null
        }
        return ibanBank ?: BankIdentity("unknown", "بانک شناسایی‌نشده", 0xFF52616B)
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

    fun normalizeIban(value: String): String {
        val normalized = normalizeDigits(value)
        return if (normalized.startsWith("IR")) normalized else normalized
    }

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
