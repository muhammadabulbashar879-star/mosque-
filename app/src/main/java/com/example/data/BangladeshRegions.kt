package com.example.data

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object DhakaTime {
    val zone: TimeZone = TimeZone.getTimeZone("Asia/Dhaka")

    fun todayDateStr(): String {
        val fmt = SimpleDateFormat("dd-MM-yyyy", Locale.ENGLISH).apply { timeZone = zone }
        return fmt.format(Date())
    }

    fun formatMillis(ms: Long): String {
        if (ms <= 0L) return "—"
        val fmt = SimpleDateFormat("dd-MM-yyyy", Locale.ENGLISH).apply { timeZone = zone }
        return fmt.format(Date(ms))
    }

    fun daysUntilExpiry(expiryMs: Long, nowMs: Long = System.currentTimeMillis()): Long {
        if (expiryMs <= 0L) return -999L
        val calNow = Calendar.getInstance(zone).apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val calExp = Calendar.getInstance(zone).apply {
            timeInMillis = expiryMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return (calExp.timeInMillis - calNow.timeInMillis) / (24L * 3600L * 1000L)
    }

    fun currentMonthKey(): String {
        val fmt = SimpleDateFormat("yyyy-MM", Locale.ENGLISH).apply { timeZone = zone }
        return fmt.format(Date())
    }

    fun parseMonthKey(dateStr: String): String {
        val clean = dateStr.trim().replace('/', '-')
        val parts = clean.split("-")
        if (parts.size == 3) {
            val year: Int?
            val month: Int?
            if (parts[0].length == 4) {
                year = parts[0].toIntOrNull()
                month = parts[1].toIntOrNull()
            } else {
                year = parts[2].toIntOrNull()
                month = parts[1].toIntOrNull()
            }
            if (year != null && year in 2000..2100 && month != null && month in 1..12) {
                return "%04d-%02d".format(Locale.ENGLISH, year, month)
            }
        }
        return currentMonthKey()
    }

    fun currentYear(): Int {
        return Calendar.getInstance(zone).get(Calendar.YEAR)
    }

    fun yearFromMonthKey(monthKey: String): Int? {
        if (monthKey == BillingLedgerKeys.PREVIOUS_DUE_MONTH_KEY) return null
        val y = monthKey.substringBefore("-").toIntOrNull() ?: return null
        return y.takeIf { it in 2000..2100 }
    }

    fun monthsOfYear(year: Int): List<String> {
        return (1..12).map { m -> "%04d-%02d".format(Locale.ENGLISH, year, m) }
    }

    fun yearOptions(
        existingMonthKeys: Collection<String> = emptyList(),
        currentMonth: String = currentMonthKey()
    ): List<Int> {
        val curYear = yearFromMonthKey(currentMonth) ?: currentYear()
        val years = linkedSetOf<Int>()
        years.add(curYear - 1)
        years.add(curYear)
        years.add(curYear + 1)
        existingMonthKeys.mapNotNullTo(years) { yearFromMonthKey(it) }
        return years.sorted()
    }

    fun isPastMonth(monthKey: String, currentMonth: String = currentMonthKey()): Boolean {
        return monthKey != BillingLedgerKeys.PREVIOUS_DUE_MONTH_KEY && monthKey < currentMonth
    }

    fun isFutureMonth(monthKey: String, currentMonth: String = currentMonthKey()): Boolean {
        return monthKey != BillingLedgerKeys.PREVIOUS_DUE_MONTH_KEY && monthKey > currentMonth
    }

    fun nextFutureMonthKeys(count: Int = 12, fromMonthKey: String = currentMonthKey()): List<String> {
        val parts = fromMonthKey.split("-")
        val startYear = parts.getOrNull(0)?.toIntOrNull() ?: currentYear()
        val startMonth = parts.getOrNull(1)?.toIntOrNull() ?: 1
        val cal = Calendar.getInstance(zone).apply {
            set(Calendar.YEAR, startYear)
            set(Calendar.MONTH, (startMonth - 1).coerceIn(0, 11))
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val fmt = SimpleDateFormat("yyyy-MM", Locale.ENGLISH).apply { timeZone = zone }
        val result = mutableListOf<String>()
        for (i in 1..count) {
            cal.add(Calendar.MONTH, 1)
            result.add(fmt.format(cal.time))
        }
        return result
    }

    fun pastMonthKeys(count: Int = 12, currentMonth: String = currentMonthKey()): List<String> {
        if (count <= 0) return emptyList()
        val parts = currentMonth.split("-")
        val startYear = parts.getOrNull(0)?.toIntOrNull() ?: currentYear()
        val startMonth = parts.getOrNull(1)?.toIntOrNull() ?: 1
        val cal = Calendar.getInstance(zone).apply {
            set(Calendar.YEAR, startYear)
            set(Calendar.MONTH, (startMonth - 1).coerceIn(0, 11))
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val fmt = SimpleDateFormat("yyyy-MM", Locale.ENGLISH).apply { timeZone = zone }
        val result = mutableListOf<String>()
        for (i in 1..count) {
            cal.add(Calendar.MONTH, -1)
            result.add(fmt.format(cal.time))
        }
        return result.reversed()
    }

    fun recentMonthKeys(count: Int = 6): List<String> {
        val cal = Calendar.getInstance(zone)
        val fmt = SimpleDateFormat("yyyy-MM", Locale.ENGLISH).apply { timeZone = zone }
        val result = mutableListOf<String>()
        for (i in 0 until count) {
            result.add(fmt.format(cal.time))
            cal.add(Calendar.MONTH, -1)
        }
        return result.reversed()
    }

    private val bnMonths = listOf(
        "জানুয়ারি", "ফেব্রুয়ারি", "মার্চ", "এপ্রিল", "মে", "জুন",
        "জুলাই", "আগস্ট", "সেপ্টেম্বর", "অক্টোবর", "নভেম্বর", "ডিসেম্বর"
    )

    private val enMonths = listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December"
    )

    fun monthNameOnlyBn(monthKey: String): String {
        if (monthKey == BillingLedgerKeys.PREVIOUS_DUE_MONTH_KEY) {
            return BillingLedgerKeys.PREVIOUS_DUE_MONTH_LABEL_BN
        }
        val parts = monthKey.split("-")
        if (parts.size != 2) return monthKey
        val month = parts[1].toIntOrNull() ?: return monthKey
        return bnMonths.getOrNull(month - 1) ?: parts[1]
    }

    fun monthNameOnlyEn(monthKey: String): String {
        if (monthKey == BillingLedgerKeys.PREVIOUS_DUE_MONTH_KEY) return "Previous Due Bill"
        val parts = monthKey.split("-")
        if (parts.size != 2) return monthKey
        val month = parts[1].toIntOrNull() ?: return monthKey
        return enMonths.getOrNull(month - 1) ?: parts[1]
    }

    fun monthLabelBn(monthKey: String): String {
        if (monthKey == BillingLedgerKeys.PREVIOUS_DUE_MONTH_KEY) {
            return BillingLedgerKeys.PREVIOUS_DUE_MONTH_LABEL_BN
        }
        val parts = monthKey.split("-")
        if (parts.size != 2) return monthKey
        val year = parts[0]
        val month = parts[1].toIntOrNull() ?: return monthKey
        val name = bnMonths.getOrNull(month - 1) ?: parts[1]
        return "$name $year"
    }

    fun monthLabelEn(monthKey: String): String {
        if (monthKey == BillingLedgerKeys.PREVIOUS_DUE_MONTH_KEY) return "Previous Due Bill"
        val parts = monthKey.split("-")
        if (parts.size != 2) return monthKey
        val year = parts[0]
        val month = parts[1].toIntOrNull() ?: return monthKey
        val name = enMonths.getOrNull(month - 1) ?: parts[1]
        return "$name $year"
    }

    fun shortMonthBn(monthKey: String): String {
        val parts = monthKey.split("-")
        if (parts.size != 2) return monthKey
        val month = parts[1].toIntOrNull() ?: return monthKey
        val bnShort = listOf(
            "জানু", "ফেব্রু", "মার্চ", "এপ্রি", "মে", "জুন",
            "জুলা", "আগ", "সেপ্টে", "অক্টো", "নভে", "ডিসে"
        )
        return bnShort.getOrNull(month - 1) ?: parts[1]
    }
}

object CurrencyFmt {
    private val formatter = NumberFormat.getNumberInstance(Locale("en", "BD"))

    fun formatBdt(amount: Long): String {
        return "৳${formatter.format(amount)}"
    }
}

object BangladeshRegions {
    val districts = listOf(
        // ঢাকা বিভাগ (১৩)
        "ঢাকা", "গাজীপুর", "নারায়ণগঞ্জ", "নরসিংদী", "মুন্সীগঞ্জ", "মানিকগঞ্জ",
        "টাঙ্গাইল", "কিশোরগঞ্জ", "ফরিদপুর", "গোপালগঞ্জ", "মাদারীপুর", "রাজবাড়ী", "শরীয়তপুর",
        // চট্টগ্রাম বিভাগ (১১)
        "চট্টগ্রাম", "কক্সবাজার", "কুমিল্লা", "ব্রাহ্মণবাড়িয়া", "চাঁদপুর", "ফেনী",
        "লক্ষ্মীপুর", "নোয়াখালী", "রাঙ্গামাটি", "খাগড়াছড়ি", "বান্দরবান",
        // রাজশাহী বিভাগ (৮)
        "রাজশাহী", "বগুড়া", "পাবনা", "সিরাজগঞ্জ", "নাটোর", "নওগাঁ", "চাঁপাইনবাবগঞ্জ", "জয়পুরহাট",
        // খুলনা বিভাগ (১০)
        "খুলনা", "যশোর", "সাতক্ষীরা", "বাগেরহাট", "কুষ্টিয়া", "চুয়াডাঙ্গা", "মেহেরপুর", "ঝিনাইদহ", "মাগুরা", "নড়াইল",
        // বরিশাল বিভাগ (৬)
        "বরিশাল", "পটুয়াখালী", "ভোলা", "পিরোজপুর", "বরগুনা", "ঝালকাঠি",
        // সিলেট বিভাগ (৪)
        "সিলেট", "মৌলভীবাজার", "হবিগঞ্জ", "সুনামগঞ্জ",
        // রংপুর বিভাগ (৮)
        "রংপুর", "দিনাজপুর", "কুড়িগ্রাম", "গাইবান্ধা", "নীলফামারী", "লালমনিরহাট", "ঠাকুরগাঁও", "পঞ্চগড়",
        // ময়মনসিংহ বিভাগ (৪)
        "ময়মনসিংহ", "জামালপুর", "শেরপুর", "নেত্রকোণা"
    )

    val transactionIncomeCategories = listOf(
        "জুমার কালেকশন", "দান / সদকা", "যাকাত / ফিতরা", "কবরস্থান ফি", "ওরস / মাহফিল অনুদান", "ভাড়া আয়", "অন্যান্য আয়"
    )

    val transactionIncomeCategoriesEn = listOf(
        "Jumu'ah Collection", "Donation / Sadaqah", "Zakat / Fitrah", "Cemetery Fee", "Mahfil Donation", "Rental Income", "Other Income"
    )

    val transactionExpenseCategories = listOf(
        "ইমাম ও মুয়াজ্জিন বেতন",
        "বিদ্যুৎ, গ্যাস ও পানি বিল",
        "এসি ও ফ্যান মেরামত",
        "মসজিদ রক্ষণাবেক্ষণ",
        "কবরস্থান সংস্কার",
        "দরিদ্র সহায়তা",
        "ইফতার ও মাহফিল খরচ",
        "অন্যান্য ব্যয়"
    )

    val transactionExpenseCategoriesEn = listOf(
        "Imam & Muazzin Salary",
        "Electricity, Gas & Water Bill",
        "AC & Fan Repair",
        "Mosque Maintenance",
        "Cemetery Renovation",
        "Poor Assistance",
        "Iftar & Mahfil Expense",
        "Other Expense"
    )

    fun incomeCategories(isEn: Boolean): List<String> =
        if (isEn) transactionIncomeCategoriesEn else transactionIncomeCategories

    fun expenseCategories(isEn: Boolean): List<String> =
        if (isEn) transactionExpenseCategoriesEn else transactionExpenseCategories
}
