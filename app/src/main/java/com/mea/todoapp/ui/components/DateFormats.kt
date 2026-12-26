package com.mea.todoapp.ui.components

import android.content.Context
import android.text.format.DateFormat
import androidx.core.app.LocaleManagerCompat
import androidx.core.content.ContextCompat
import com.mea.todoapp.R
import com.mea.todoapp.domain.Frequency
import com.mea.todoapp.domain.MINUTES_PER_DAY
import com.mea.todoapp.domain.QuickAddParser
import com.mea.todoapp.domain.Recurrence
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Dates and repeat rules as text in the app's language. */
object DateFormats {
    val Context.appLocale: Locale get() = resources.configuration.locales[0]

    /** A parser for the app's language and those the phone is set to. English is always understood. */
    fun parser(app: Context, current: QuickAddParser? = null): QuickAddParser {
        val system = LocaleManagerCompat.getSystemLocales(app)
        val locales = listOf(ContextCompat.getContextForLanguage(app).appLocale) + (0 until system.size()).mapNotNull(system::get)
        val languages = (locales.map { it.toLanguageTag().substringBefore('-') } + "en").distinct()
        val monthFirst = system[0]?.let { DateFormat.getBestDateTimePattern(it, "Md").startsWith("M") } == true
        return current?.takeIf { it.languages == languages && it.monthFirst == monthFirst } ?: QuickAddParser(languages, monthFirst)
    }

    /** "Today", "Friday", "12 Mar", or "12 Mar 2027", whichever is shortest and still clear. */
    fun date(context: Context, date: LocalDate, today: LocalDate): String = when (ChronoUnit.DAYS.between(today, date)) {
        0L -> context.getString(R.string.today)
        1L -> context.getString(R.string.tomorrow)
        -1L -> context.getString(R.string.yesterday)
        in 2L..6L -> weekday(context, date.dayOfWeek)
        else -> pattern(context, if (date.year == today.year) "dMMM" else "dMMMy").format(date)
    }

    fun time(context: Context, time: LocalTime): String =
        pattern(context, if (DateFormat.is24HourFormat(context)) "Hm" else "hm").format(time)

    /** "14:00–15:30" */
    fun timeRange(context: Context, start: LocalTime, minutes: Int): String =
        context.getString(R.string.time_range, time(context, start), time(context, start.plusMinutes(minutes.toLong())))

    fun dateTime(context: Context, date: LocalDate, time: LocalTime?, today: LocalDate): String =
        listOfNotNull(date(context, date, today), time?.let { time(context, it) }).joinToString(" ")

    fun dayAndMonth(context: Context, date: LocalDate): String = pattern(context, "dMMMM").format(date)

    fun full(context: Context, date: LocalDate): String = pattern(context, "EEEEdMMMM").format(date).capitalized(context)

    fun month(context: Context, month: YearMonth): String =
        pattern(context, "LLLLy").format(month).capitalized(context)

    fun weekday(context: Context, day: DayOfWeek, style: TextStyle = TextStyle.FULL_STANDALONE): String =
        day.getDisplayName(style, context.appLocale).let { if (style == TextStyle.FULL_STANDALONE) it.capitalized(context) else it }

    /** Many languages write days and months in lower case, but these texts stand on their own. */
    private fun String.capitalized(context: Context) = replaceFirstChar { it.titlecase(context.appLocale) }

    fun duration(context: Context, minutes: Int): String = when {
        minutes < 60 -> context.getString(R.string.duration_minutes, minutes)
        minutes % 60 == 0 -> context.getString(R.string.duration_hours, minutes / 60)
        else -> context.getString(R.string.duration_hours_minutes, minutes / 60, minutes % 60)
    }

    fun reminder(context: Context, minutesBefore: Int): String {
        val res = context.resources
        return when {
            minutesBefore == 0 -> context.getString(R.string.reminder_on_time)
            minutesBefore % MINUTES_PER_DAY == 0 ->
                (minutesBefore / MINUTES_PER_DAY).let { res.getQuantityString(R.plurals.reminder_days, it, it) }
            minutesBefore % 60 == 0 -> (minutesBefore / 60).let { res.getQuantityString(R.plurals.reminder_hours, it, it) }
            else -> res.getQuantityString(R.plurals.reminder_minutes, minutesBefore, minutesBefore)
        }
    }

    fun recurrence(context: Context, rule: Recurrence): String {
        val n = rule.interval
        val res = context.resources
        // One has its own text: in some languages 21 uses the same form.
        fun every(one: Int, more: Int) = if (n == 1) context.getString(one) else res.getQuantityString(more, n, n)
        val base = when (rule.frequency) {
            Frequency.DAILY -> every(R.string.repeat_daily, R.plurals.repeat_days)
            Frequency.WEEKLY -> when {
                rule.weekdays == Recurrence.WORKDAYS && n == 1 -> context.getString(R.string.repeat_workdays)
                rule.weekdays.isEmpty() -> every(R.string.repeat_weekly, R.plurals.repeat_weeks)
                else -> {
                    val style = if (rule.weekdays.size == 1) TextStyle.FULL_STANDALONE else TextStyle.SHORT_STANDALONE
                    val days = rule.weekdays.sorted().joinToString(", ") { it.getDisplayName(style, context.appLocale) }
                    if (n == 1) context.getString(R.string.repeat_on_days, days)
                    else res.getQuantityString(R.plurals.repeat_weeks, n, n) + ": " + days
                }
            }
            Frequency.MONTHLY -> every(R.string.repeat_monthly, R.plurals.repeat_months)
            Frequency.YEARLY -> every(R.string.repeat_yearly, R.plurals.repeat_years)
        }
        val end = when {
            rule.until != null -> context.getString(R.string.repeat_until, pattern(context, "dMMMy").format(rule.until))
            rule.remaining == 1 -> context.getString(R.string.repeat_once)
            rule.remaining != null -> res.getQuantityString(R.plurals.repeat_times, rule.remaining, rule.remaining)
            else -> null
        }
        return listOfNotNull(base, end).joinToString(", ")
    }

    private fun pattern(context: Context, skeleton: String): DateTimeFormatter {
        val locale = context.appLocale
        return DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale)
    }
}
