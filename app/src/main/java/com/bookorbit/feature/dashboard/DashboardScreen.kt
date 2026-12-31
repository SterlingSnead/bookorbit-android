package com.bookorbit.feature.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bookorbit.R
import com.bookorbit.core.model.BookCard
import com.bookorbit.core.model.BookFiles
import com.bookorbit.core.model.ReadingGoalWidget
import com.bookorbit.core.model.ReadingStreakWidget
import com.bookorbit.ui.components.BookCarousel
import com.bookorbit.ui.components.CarouselDots
import com.bookorbit.ui.components.HorizontalBookScroller
import com.bookorbit.ui.components.OrbitCard
import com.bookorbit.ui.components.ReadListenBar
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.TextStyle

/** Home: greeting, a fan of current books with Read and Listen, the week's reading, then the shelves. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    userName: String,
    onOpenProfile: () -> Unit,
    onOpenStats: () -> Unit,
    onBookClick: (Int) -> Unit,
    onRead: (Int) -> Unit,
    onReadPdf: (Int) -> Unit,
    onReadComic: (Int) -> Unit,
    onListen: (Int) -> Unit,
    vm: DashboardViewModel = hiltViewModel(),
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val isEmpty = !ui.loading && ui.continueReading.isEmpty() && ui.continueListening.isEmpty() && ui.recentlyAdded.isEmpty()

    PullToRefreshBox(
        isRefreshing = ui.loading,
        onRefresh = { vm.refresh() },
        modifier = Modifier.fillMaxSize(),
    ) {
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            HomeHeader(userName = userName, onOpenProfile = onOpenProfile)

            when {
                ui.error -> Box(Modifier.fillMaxWidth().padding(vertical = 64.dp), Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(stringResource(R.string.couldn_t_load_your_dashboard), color = MaterialTheme.colorScheme.error)
                        Button(onClick = { vm.refresh() }, modifier = Modifier.padding(top = 12.dp)) { Text(stringResource(R.string.retry)) }
                    }
                }
                isEmpty -> Box(Modifier.fillMaxWidth().padding(vertical = 64.dp), Alignment.Center) {
                    Text(
                        stringResource(R.string.nothing_here_yet_add_books),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                else -> {
                    if (ui.carousel.isNotEmpty()) {
                        CurrentBooks(ui.carousel, onBookClick, onRead, onReadPdf, onReadComic, onListen)
                    }
                    WeekCard(week = ui.week, streak = ui.streak, goal = ui.goal, onClick = onOpenStats)
                    if (ui.continueReading.isNotEmpty()) HorizontalBookScroller(stringResource(R.string.home_continue_reading), ui.continueReading, onBookClick)
                    if (ui.continueListening.isNotEmpty()) HorizontalBookScroller(stringResource(R.string.continue_listening), ui.continueListening, onBookClick)
                    if (ui.recentlyAdded.isNotEmpty()) HorizontalBookScroller(stringResource(R.string.recently_added), ui.recentlyAdded, onBookClick)
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun HomeHeader(userName: String, onOpenProfile: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.home_greeting_name, greeting(), userName.substringBefore(' ')),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer)
                .clickable(onClickLabel = stringResource(R.string.open_profile), onClick = onOpenProfile),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                userName.firstOrNull()?.uppercase() ?: "",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

@Composable
private fun greeting(): String = stringResource(
    when (LocalTime.now().hour) {
        in 5..11 -> R.string.home_good_morning
        in 12..17 -> R.string.home_good_afternoon
        else -> R.string.home_good_evening
    },
)

/** The fan of covers, and what the front one is with the ways to open it. */
@Composable
private fun CurrentBooks(
    books: List<BookCard>,
    onBookClick: (Int) -> Unit,
    onRead: (Int) -> Unit,
    onReadPdf: (Int) -> Unit,
    onReadComic: (Int) -> Unit,
    onListen: (Int) -> Unit,
) {
    var front by rememberSaveable { mutableIntStateOf(0) }
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        BookCarousel(
            books = books,
            initialFront = front,
            onFrontChanged = { front = it },
            onOpen = { onBookClick(it.id) },
        )
        CarouselDots(books.size, front.coerceIn(books.indices), Modifier.padding(top = 10.dp))
        val book = books[front.coerceIn(books.indices)]
        Text(
            book.title ?: stringResource(R.string.home_untitled),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 12.dp),
        )
        val percent = (book.readingProgress ?: 0.0).coerceIn(0.0, 100.0).toInt()
        Text(
            listOfNotNull(
                book.authors.firstOrNull(),
                if (percent > 0) stringResource(R.string.home_percent_complete, percent) else null,
            ).joinToString("  ·  "),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 24.dp),
        )
        val read: (() -> Unit)? = when (BookFiles.readingTarget(book.files)) {
            is BookFiles.ReadingTarget.Foliate -> ({ onRead(book.id) })
            is BookFiles.ReadingTarget.Pdf -> ({ onReadPdf(book.id) })
            is BookFiles.ReadingTarget.Comic -> ({ onReadComic(book.id) })
            BookFiles.ReadingTarget.None -> null
        }
        ReadListenBar(
            onRead = read,
            onListen = if (BookFiles.hasAudio(book.files)) ({ onListen(book.id) }) else null,
            modifier = Modifier.padding(horizontal = 16.dp).padding(top = 14.dp),
        )
    }
}

/** Time this week with a bar per day, then streak and yearly goal. A part the server can't give is left out. */
@Composable
internal fun WeekCard(week: Map<LocalDate, Long>?, streak: ReadingStreakWidget?, goal: ReadingGoalWidget?, onClick: (() -> Unit)?) {
    if (week == null && streak == null && goal == null) return
    OrbitCard(Modifier.padding(horizontal = 16.dp).padding(top = 20.dp), onClick = onClick) {
        Column(Modifier.padding(20.dp)) {
            if (week != null) {
                Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        val minutes = week.values.sum() / 60
                        Text(
                            if (minutes >= 60) stringResource(R.string.duration_h_m, minutes / 60, minutes % 60) else stringResource(R.string.duration_m, minutes),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(stringResource(R.string.home_this_week), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            stringResource(R.string.home_days_of_seven, week.values.count { it > 0 }),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    WeekBars(week)
                }
            }
            if (streak != null || goal != null) {
                if (week != null) HorizontalDivider(Modifier.padding(vertical = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                Row(Modifier.fillMaxWidth()) {
                    if (streak != null) {
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.LocalFireDepartment, contentDescription = null, modifier = Modifier.size(28.dp))
                                Text("${streak.currentStreak}", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 6.dp))
                            }
                            Text(stringResource(R.string.home_day_streak), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (goal != null) {
                        Column(Modifier.weight(1f)) {
                            Text("${goal.completedBooks}", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                            val target = goal.goalBooks ?: 0
                            Text(
                                when {
                                    target <= 0 -> pluralStringResource(R.plurals.home_books_this_year, goal.completedBooks)
                                    goal.completedBooks >= target -> stringResource(R.string.home_goal_met, target)
                                    else -> stringResource(R.string.home_goal_of, target)
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekBars(week: Map<LocalDate, Long>) {
    val most = week.values.maxOrNull()?.coerceAtLeast(1) ?: 1
    val locale = LocalConfiguration.current.locales[0]
    val today = week.keys.maxOrNull()
    val spoken = week.entries.map { (day, seconds) ->
        day.dayOfWeek.getDisplayName(TextStyle.FULL, locale) + " " + stringResource(R.string.duration_m, seconds / 60)
    }.joinToString(", ")
    Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.clearAndSetSemantics { contentDescription = spoken }) {
        week.forEach { (day, seconds) ->
            val isToday = day == today
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.height(48.dp).width(14.dp), contentAlignment = Alignment.BottomCenter) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            // A day with nothing keeps a sliver, so the row still reads as seven days.
                            .height(if (seconds <= 0) 3.dp else (48f * seconds / most).coerceAtLeast(8f).dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
                    )
                }
                Text(
                    day.dayOfWeek.getDisplayName(TextStyle.NARROW, locale),
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = FontFamily.Default,
                    fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
}
