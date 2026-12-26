package com.mea.todoapp.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mea.todoapp.R
import com.mea.todoapp.ui.LocalNow
import com.mea.todoapp.ui.LocalSettings
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import kotlinx.coroutines.launch

private const val PAGES = 2400
private const val START_PAGE = PAGES / 2
private const val WEEK_PAGES = 10_400
private const val START_WEEK = WEEK_PAGES / 2

/** A month that swipes. [marks] gives up to three dots per day. */
@Composable
fun MonthCalendar(
    selected: LocalDate?,
    onSelect: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    marks: Map<LocalDate, List<Color>> = emptyMap(),
    onMonthShown: (YearMonth) -> Unit = {},
) {
    val today = LocalNow.current.toLocalDate()
    val scope = rememberCoroutineScope()
    val base = remember { YearMonth.from(today) }
    fun pageOf(month: YearMonth) = START_PAGE + ChronoUnit.MONTHS.between(base, month).toInt()
    fun monthAt(page: Int) = base.plusMonths((page - START_PAGE).toLong())

    val pager = rememberPagerState(pageOf(YearMonth.from(selected ?: today))) { PAGES }
    LaunchedEffect(selected) { selected?.let { pager.animateScrollToPage(pageOf(YearMonth.from(it))) } }
    LaunchedEffect(pager.settledPage) { onMonthShown(monthAt(pager.settledPage)) }

    Column(modifier) {
        CalendarTitle(monthAt(pager.currentPage), { scope.launch { pager.animateScrollToPage(pager.currentPage + it) } })
        val weekStart = LocalSettings.current.weekStart
        WeekdayNames(weekStart)
        HorizontalPager(pager, verticalAlignment = Alignment.Top) { page ->
            val month = monthAt(page)
            val first = month.atDay(1).with(TemporalAdjusters.previousOrSame(weekStart))
            Column {
                repeat(6) { week ->
                    Row(Modifier.fillMaxWidth()) {
                        repeat(7) { day ->
                            val date = first.plusDays(week * 7L + day)
                            DayCell(
                                date = date,
                                inMonth = YearMonth.from(date) == month,
                                isToday = date == today,
                                isSelected = date == selected,
                                marks = marks[date].orEmpty(),
                                onClick = { onSelect(date) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Like [MonthCalendar], but a single week, which leaves more room for the tasks. */
@Composable
fun WeekCalendar(
    selected: LocalDate,
    onSelect: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    marks: Map<LocalDate, List<Color>> = emptyMap(),
    onMonthShown: (YearMonth) -> Unit = {},
) {
    val today = LocalNow.current.toLocalDate()
    val weekStart = LocalSettings.current.weekStart
    val scope = rememberCoroutineScope()
    val base = remember(weekStart) { today.with(TemporalAdjusters.previousOrSame(weekStart)) }
    fun pageOf(date: LocalDate) = START_WEEK + Math.floorDiv(ChronoUnit.DAYS.between(base, date), 7L).toInt()
    fun weekAt(page: Int) = base.plusWeeks((page - START_WEEK).toLong())
    // A week belongs to the month that has most of its days.
    fun monthAt(page: Int) = YearMonth.from(weekAt(page).plusDays(3))

    val pager = rememberPagerState(pageOf(selected)) { WEEK_PAGES }
    LaunchedEffect(selected, base) { pager.animateScrollToPage(pageOf(selected)) }
    LaunchedEffect(pager.settledPage) { onMonthShown(monthAt(pager.settledPage)) }

    Column(modifier) {
        CalendarTitle(monthAt(pager.currentPage), { scope.launch { pager.animateScrollToPage(pager.currentPage + it) } })
        WeekdayNames(weekStart)
        HorizontalPager(pager, verticalAlignment = Alignment.Top) { page ->
            Row(Modifier.fillMaxWidth()) {
                repeat(7) { day ->
                    val date = weekAt(page).plusDays(day.toLong())
                    DayCell(date, true, date == today, date == selected, marks[date].orEmpty(), { onSelect(date) }, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun CalendarTitle(month: YearMonth, onMove: (Int) -> Unit) =
    Row(Modifier.fillMaxWidth().padding(start = 12.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(DateFormats.month(LocalContext.current, month), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
        IconButton({ onMove(-1) }) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, stringResource(R.string.previous)) }
        IconButton({ onMove(1) }) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, stringResource(R.string.next)) }
    }

@Composable
private fun WeekdayNames(weekStart: DayOfWeek) = Row(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
    val context = LocalContext.current
    repeat(7) { offset ->
        Text(
            DateFormats.weekday(context, weekStart.plus(offset.toLong()), TextStyle.SHORT_STANDALONE),
            Modifier.weight(1f),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    inMonth: Boolean,
    isToday: Boolean,
    isSelected: Boolean,
    marks: List<Color>,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val label = DateFormats.full(LocalContext.current, date)
    val fill by animateColorAsState(
        when {
            isSelected -> colors.primary
            isToday -> colors.primaryContainer
            else -> colors.primary.copy(alpha = 0f)
        },
        label = "day",
    )
    Column(
        modifier
            .height(50.dp)
            .selectable(isSelected, interactionSource = null, indication = null, onClick = onClick)
            .semantics { contentDescription = label },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.size(36.dp).background(fill, RoundedCornerShape(if (isSelected) 13.dp else 18.dp)), contentAlignment = Alignment.Center) {
            Text(
                date.dayOfMonth.toString(),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (isToday || isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                color = when {
                    isSelected -> colors.onPrimary
                    isToday -> colors.onPrimaryContainer
                    !inMonth -> colors.onSurfaceVariant.copy(alpha = 0.5f)
                    else -> colors.onSurface
                },
            )
        }
        Row(Modifier.height(8.dp), Arrangement.spacedBy(3.dp), Alignment.CenterVertically) {
            marks.take(3).forEach { Box(Modifier.size(5.dp).background(it, CircleShape)) }
        }
    }
}
