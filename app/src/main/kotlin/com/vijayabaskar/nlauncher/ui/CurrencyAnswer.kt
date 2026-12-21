package com.vijayabaskar.nlauncher.ui

import android.text.format.DateFormat
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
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
 * older than a working week also say how many days old they are.
 */
@Composable
internal fun CurrencyRateNote(
    conversion: CurrencyConversion,
    today: LocalDate = LocalPinnedNow.current?.atZone(ZoneId.systemDefault())?.toLocalDate() ?: LocalDate.now(),
) {
    val locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    val date = rateDateLabel(conversion.rateDate, today, locale)
    val staleDays = staleRateDays(conversion.rateDate, today)
    val source = if (staleDays == null) {
        stringResource(R.string.currency_rate_date, date)
    } else {
        pluralStringResource(R.plurals.currency_rate_date_old, staleDays.toInt(), date, staleDays.toInt())
    }
    Text(
        text = stringResource(R.string.currency_rate_note, conversion.rate, source),
        style = LauncherTheme.typography.caption,
        color = LauncherTheme.colors.text2,
        textAlign = TextAlign.End,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** `19 Dec` in the user's order, with the year when it is not this year's. */
private fun rateDateLabel(date: LocalDate, today: LocalDate, locale: Locale): String {
    val skeleton = if (date.year == today.year) DAY_MONTH_SKELETON else DAY_MONTH_YEAR_SKELETON
    val pattern = DateFormat.getBestDateTimePattern(locale, skeleton)
    return date.format(DateTimeFormatter.ofPattern(pattern, locale))
}

private const val DAY_MONTH_SKELETON = "dMMM"
private const val DAY_MONTH_YEAR_SKELETON = "dMMMy"
