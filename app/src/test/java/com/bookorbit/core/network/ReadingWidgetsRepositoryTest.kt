package com.bookorbit.core.network

import com.bookorbit.core.model.DashboardWidgetRequest
import com.bookorbit.core.model.DashboardWidgetResponse
import com.bookorbit.core.model.ReadingCalendar
import com.bookorbit.core.model.ReadingCalendarDay
import com.bookorbit.core.model.ReadingGoalWidget
import com.bookorbit.core.model.UserDailyReading
import java.time.LocalDate
import com.bookorbit.core.model.ReadingStreakWidget
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

class ReadingWidgetsRepositoryTest {
    private val api = mockk<ApiService>()
    private val json = Json { ignoreUnknownKeys = true }
    private val repo = ReadingWidgetsRepository(api, json)

    @Test
    fun `3_8 widgets use the session batch route and decode by type`() = runTest {
        coEvery { api.getDashboardWidgets(DashboardWidgetRequest(listOf("reading-streak", "reading-goal"))) } returns
            json.decodeFromString<DashboardWidgetResponse>("""{"items":[
                {"type":"reading-goal","data":{"goalBooks":24,"completedBooks":8,"year":2026},"failed":false},
                {"type":"reading-streak","data":{"currentStreak":5,"longestStreak":12,"lastSevenDays":[true,false]},"failed":false}
            ]}""")

        val result = repo.load()
        assertEquals(5, result.streak?.currentStreak)
        assertEquals(listOf(true, false), result.streak?.lastSevenDays)
        assertEquals(24, result.goal?.goalBooks)
        assertEquals(8, result.goal?.completedBooks)
        coVerify(exactly = 0) { api.getReadingStreak() }
        coVerify(exactly = 0) { api.getReadingGoal() }
    }

    @Test
    fun `failed malformed or absent widgets do not cost the other widget`() = runTest {
        for (streak in listOf(
            """{"type":"reading-streak","failed":true,"data":null},""",
            """{"type":"reading-streak","failed":false,"data":{"currentStreak":"bad"}},""",
            "",
        )) {
            coEvery { api.getDashboardWidgets(any()) } returns json.decodeFromString<DashboardWidgetResponse>(
                """{"items":[$streak{"type":"reading-goal","data":{"goalBooks":12,"completedBooks":3,"year":2026},"failed":false}]}"""
            )
            val result = repo.load()
            assertNull(result.streak)
            assertEquals(3, result.goal?.completedBooks)
        }
    }

    @Test
    fun `older servers fall back and retain a successful individual widget`() = runTest {
        for (code in listOf(404, 405)) {
            coEvery { api.getDashboardWidgets(any()) } throws httpError(code)
            coEvery { api.getReadingStreak() } throws httpError(403)
            coEvery { api.getReadingGoal() } returns ReadingGoalWidget(12, 3, 2026)
            assertEquals(ReadingWidgets(null, ReadingGoalWidget(12, 3, 2026)), repo.load())
        }
    }

    @Test
    fun `permission and server errors do not fall back to guarded routes`() = runTest {
        for (code in listOf(401, 403, 429, 500)) {
            coEvery { api.getDashboardWidgets(any()) } throws httpError(code)
            try {
                repo.load()
                fail("Expected HTTP $code")
            } catch (error: HttpException) {
                assertEquals(code, error.code())
            }
        }
        coVerify(exactly = 0) { api.getReadingStreak() }
        coVerify(exactly = 0) { api.getReadingGoal() }
    }

    @Test
    fun `the week adds reading and listening and fills quiet days with zero`() = runTest {
        coEvery { api.getReadingCalendar(any()) } returns ReadingCalendar(
            listOf(ReadingCalendarDay("2026-12-30", 600.0, 1200.0), ReadingCalendarDay("2026-12-28", 60.0), ReadingCalendarDay("2026-01-01", 9.0)),
        )
        val week = repo.dailySeconds(3, LocalDate.of(2026, 12, 30))!!
        assertEquals(listOf(60L, 0L, 1800L), week.values.toList())
        assertEquals(LocalDate.of(2026, 12, 28), week.keys.first())
        coVerify(exactly = 0) { api.getDailyReading(any()) }
    }

    @Test
    fun `older servers give the week from daily reading, and none at all is null`() = runTest {
        coEvery { api.getReadingCalendar(any()) } throws httpError(404)
        coEvery { api.getDailyReading(any()) } returns listOf(UserDailyReading("2026-12-30T00:00:00Z", 120))
        assertEquals(listOf(0L, 120L), repo.dailySeconds(2, LocalDate.of(2026, 12, 30))!!.values.toList())
        coEvery { api.getDailyReading(any()) } throws httpError(500)
        assertNull(repo.dailySeconds(2))
    }

    @Test
    fun `legacy fallback propagates cancellation`() = runTest {
        coEvery { api.getDashboardWidgets(any()) } throws httpError(404)
        coEvery { api.getReadingStreak() } throws CancellationException()
        try {
            repo.load()
            fail("Expected cancellation")
        } catch (_: CancellationException) {
            coVerify(exactly = 0) { api.getReadingGoal() }
        }
    }

    private fun httpError(code: Int) = HttpException(Response.error<Any>(code, "{}".toResponseBody()))
}
