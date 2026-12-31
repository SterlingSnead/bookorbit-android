package com.bookorbit.core.network

import com.bookorbit.core.model.DashboardWidgetRequest
import com.bookorbit.core.model.ReadingGoalWidget
import com.bookorbit.core.model.ReadingStreakWidget
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromJsonElement
import retrofit2.HttpException
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

data class ReadingWidgets(val streak: ReadingStreakWidget?, val goal: ReadingGoalWidget?)

/** Uses the session-authenticated dashboard API; individual widgets require official-app attestation. */
@Singleton
class ReadingWidgetsRepository @Inject constructor(private val api: ApiService, private val json: Json) {
    suspend fun load(): ReadingWidgets {
        val response = try {
            api.getDashboardWidgets(DashboardWidgetRequest(listOf("reading-streak", "reading-goal")))
        } catch (error: HttpException) {
            // Older servers predate batching. Never fall back on authentication or permission errors.
            if (error.code() !in listOf(404, 405)) throw error
            return ReadingWidgets(optional { api.getReadingStreak() }, optional { api.getReadingGoal() })
        }
        val streak = response.items.firstOrNull { it.type == "reading-streak" && !it.failed }?.data
        val goal = response.items.firstOrNull { it.type == "reading-goal" && !it.failed }?.data
        return ReadingWidgets(
            optional { streak?.let { json.decodeFromJsonElement<ReadingStreakWidget>(it) } },
            optional { goal?.let { json.decodeFromJsonElement<ReadingGoalWidget>(it) } },
        )
    }

    /**
     * Seconds spent per day (reading and listening together) for the last [days] days, oldest first and
     * zero-filled, or null if the server couldn't say. Newer servers replaced `daily-reading` with a calendar.
     */
    suspend fun dailySeconds(days: Int, today: LocalDate = LocalDate.now()): Map<LocalDate, Long>? {
        val rows = optional { api.getReadingCalendar().days.map { it.day to (it.readingSeconds + it.listeningSeconds).toLong() } }
            ?: optional { api.getDailyReading(days).map { it.day to it.readingSeconds } }
            ?: return null
        val byDay = rows.mapNotNull { (day, seconds) ->
            runCatching { LocalDate.parse(day.take(10)) }.getOrNull()?.let { it to seconds }
        }.toMap()
        return (days - 1 downTo 0).associate { back -> today.minusDays(back.toLong()).let { it to (byDay[it] ?: 0L) } }
    }

    private suspend fun <T> optional(block: suspend () -> T): T? = try {
        block()
    } catch (error: CancellationException) {
        throw error
    } catch (_: Exception) {
        null
    }
}
