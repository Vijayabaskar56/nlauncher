package com.vijayabaskar.nlauncher.ui

import android.text.format.DateFormat
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.commands.CurrencyConversion
import com.vijayabaskar.nlauncher.commands.staleRateDays
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The line under a currency answer: the unit rate and the day the ECB set it, such as
 * `1 USD = 0.93423 EUR · ECB rate, 19 Dec`. Offline the last rates fetched still answer, so rates
 * older than a working week also say how many days old they are, in the full ink.
 */
@Composable
internal fun CurrencyRateNote(
    conversion: CurrencyConversion,
    today: LocalDate = LocalPinnedNow.current?.atZone(ZoneId.systemDefault())?.toLocalDate() ?: LocalDate.now(),
) {
    val locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    val date = rateDateLabel(conversion.rateDate, today, locale)
    val staleDays = staleRateDays(conversion.rateDate, today)
    val note = stringResource(R.string.currency_rate_note, conversion.rate, stringResource(R.string.currency_rate_date, date))
    val text = if (staleDays == null) {
        AnnotatedString(note)
    } else {
        val age = pluralStringResource(R.plurals.currency_rate_age, staleDays.toInt(), staleDays.toInt())
        staleNote(stringResource(R.string.currency_rate_note, note, age), age, LauncherTheme.colors.text)
    }
    Text(
        text = text,
        style = LauncherTheme.typography.caption,
        color = LauncherTheme.colors.text2,
        textAlign = TextAlign.End,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** [note] with its [age] in [ink], so an old rate does not read like today's. */
internal fun staleNote(note: String, age: String, ink: Color): AnnotatedString = buildAnnotatedString {
    append(note)
    val start = note.lastIndexOf(age)
    if (start >= 0) addStyle(SpanStyle(color = ink), start, start + age.length)
}

/** `19 Dec` in the user's order, with the year when it is not this year's. */
private fun rateDateLabel(date: LocalDate, today: LocalDate, locale: Locale): String {
    val skeleton = if (date.year == today.year) DAY_MONTH_SKELETON else DAY_MONTH_YEAR_SKELETON
    val pattern = DateFormat.getBestDateTimePattern(locale, skeleton)
    return date.format(DateTimeFormatter.ofPattern(pattern, locale))
}

private const val DAY_MONTH_SKELETON = "dMMM"
private const val DAY_MONTH_YEAR_SKELETON = "dMMMy"
