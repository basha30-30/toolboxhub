package com.example.engine

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

enum class PercentageMode(val label: String) {
    PERCENT_OF("X% of Y"),
    IS_WHAT_PERCENT("X is ?% of Y"),
    PERCENT_CHANGE("% Change"),
}

data class AgeBreakdown(
    val years: Int,
    val months: Int,
    val days: Int,
    val totalDays: Long,
    val totalWeeks: Long,
    val totalHours: Long,
    val daysUntilNextBirthday: Long,
    val birthDayOfWeek: String,
)

enum class BmiCategory(val label: String, val rangeHint: String) {
    UNDERWEIGHT("Underweight", "< 18.5"),
    NORMAL("Healthy Weight", "18.5 – 24.9"),
    OVERWEIGHT("Overweight", "25.0 – 29.9"),
    OBESE("Obese", "≥ 30.0"),
}

data class BmiResult(
    val bmi: Double,
    val category: BmiCategory,
    val healthyWeightMinKg: Double,
    val healthyWeightMaxKg: Double,
)

data class GstResult(
    val baseAmount: Double,
    val gstAmount: Double,
    val cgstAmount: Double,
    val sgstAmount: Double,
    val totalAmount: Double,
)

object CalculatorEngine {
    fun calculatePercentage(mode: PercentageMode, a: Double, b: Double): Pair<Double, String>? {
        return when (mode) {
            PercentageMode.PERCENT_OF -> {
                val res = (a / 100.0) * b
                res to "${formatNum(a)}% of ${formatNum(b)} = ${formatNum(res)}"
            }

            PercentageMode.IS_WHAT_PERCENT -> {
                if (b == 0.0) return null
                val res = (a / b) * 100.0
                res to "${formatNum(a)} is ${formatNum(res)}% of ${formatNum(b)}"
            }

            PercentageMode.PERCENT_CHANGE -> {
                if (a == 0.0) return null
                val res = ((b - a) / abs(a)) * 100.0
                val direction = if (res >= 0) "increase" else "decrease"
                res to "${formatNum(abs(res))}% $direction from ${formatNum(a)} to ${formatNum(b)}"
            }
        }
    }

    fun calculateAge(
        birthYear: Int,
        birthMonthOneBased: Int,
        birthDay: Int,
        targetYear: Int,
        targetMonthOneBased: Int,
        targetDay: Int,
    ): Result<AgeBreakdown> = runCatching {
        val utc = TimeZone.getTimeZone("UTC")
        val birth = Calendar.getInstance(utc).apply {
            isLenient = false
            set(birthYear, birthMonthOneBased - 1, birthDay, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
            time // validate date
        }
        val target = Calendar.getInstance(utc).apply {
            isLenient = false
            set(targetYear, targetMonthOneBased - 1, targetDay, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
            time // validate date
        }
        require(!birth.after(target)) { "Birth date cannot be after the target date." }

        var years = target.get(Calendar.YEAR) - birth.get(Calendar.YEAR)
        var months = target.get(Calendar.MONTH) - birth.get(Calendar.MONTH)
        var days = target.get(Calendar.DAY_OF_MONTH) - birth.get(Calendar.DAY_OF_MONTH)

        if (days < 0) {
            months -= 1
            val prevMonth = (target.clone() as Calendar).apply { add(Calendar.MONTH, -1) }
            days += prevMonth.getActualMaximum(Calendar.DAY_OF_MONTH)
        }
        if (months < 0) {
            years -= 1
            months += 12
        }

        val diffMillis = target.timeInMillis - birth.timeInMillis
        val totalDays = diffMillis / (24L * 60L * 60L * 1000L)
        val totalWeeks = totalDays / 7L
        val totalHours = totalDays * 24L

        val nextBirthday = Calendar.getInstance(utc).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            set(Calendar.YEAR, target.get(Calendar.YEAR))
            set(Calendar.MONTH, birthMonthOneBased - 1)
            val maxDay = getActualMaximum(Calendar.DAY_OF_MONTH)
            set(Calendar.DAY_OF_MONTH, birthDay.coerceAtMost(maxDay))
        }
        if (!nextBirthday.after(target)) {
            nextBirthday.add(Calendar.YEAR, 1)
            val maxDay = nextBirthday.getActualMaximum(Calendar.DAY_OF_MONTH)
            nextBirthday.set(Calendar.DAY_OF_MONTH, birthDay.coerceAtMost(maxDay))
        }
        val daysUntilNext = (nextBirthday.timeInMillis - target.timeInMillis) / (24L * 60L * 60L * 1000L)
        val dowFormat = SimpleDateFormat("EEEE", Locale.getDefault()).apply {
            timeZone = utc
        }
        val birthDow = dowFormat.format(birth.time)

        AgeBreakdown(
            years = years,
            months = months,
            days = days,
            totalDays = totalDays,
            totalWeeks = totalWeeks,
            totalHours = totalHours,
            daysUntilNextBirthday = daysUntilNext,
            birthDayOfWeek = birthDow,
        )
    }

    fun calculateBmi(weightKg: Double, heightCm: Double): BmiResult? {
        if (weightKg <= 0.0 || heightCm <= 0.0) return null
        val heightM = heightCm / 100.0
        val bmi = weightKg / (heightM * heightM)
        val category = when {
            bmi < 18.5 -> BmiCategory.UNDERWEIGHT
            bmi < 25.0 -> BmiCategory.NORMAL
            bmi < 30.0 -> BmiCategory.OVERWEIGHT
            else -> BmiCategory.OBESE
        }
        return BmiResult(
            bmi = bmi,
            category = category,
            healthyWeightMinKg = 18.5 * heightM * heightM,
            healthyWeightMaxKg = 24.9 * heightM * heightM,
        )
    }

    fun calculateGst(amount: Double, ratePercent: Double, isInclusive: Boolean): GstResult? {
        if (amount < 0.0 || ratePercent < 0.0) return null
        return if (!isInclusive) {
            val gst = amount * (ratePercent / 100.0)
            val total = amount + gst
            GstResult(
                baseAmount = amount,
                gstAmount = gst,
                cgstAmount = gst / 2.0,
                sgstAmount = gst / 2.0,
                totalAmount = total,
            )
        } else {
            val base = amount / (1.0 + ratePercent / 100.0)
            val gst = amount - base
            GstResult(
                baseAmount = base,
                gstAmount = gst,
                cgstAmount = gst / 2.0,
                sgstAmount = gst / 2.0,
                totalAmount = amount,
            )
        }
    }

    fun formatNum(value: Double): String {
        val formatted = String.format(Locale.US, "%.2f", value)
        return formatted.trimEnd('0').trimEnd('.')
    }
}
