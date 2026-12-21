package com.hisabbook.app.domain

import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Rules for correcting a transaction's business date (Stage 10, section 6.5). */
class CustomerDatesTest {

    private val zone = ZoneId.of("Asia/Karachi")
    private fun ms(y: Int, m: Int, d: Int, h: Int = 0, mi: Int = 0): Long =
        ZonedDateTime.of(y, m, d, h, mi, 0, 0, zone).toInstant().toEpochMilli()

    private val now = ms(2026, 12, 19, 10, 30)

    @Test fun correctionKeepsTheTimeOfDay() {
        val plan = DateCorrectionMath.plan(ms(2026, 12, 10, 18, 45), LocalDate.of(2026, 12, 8), now, zone)
        assertEquals(DateCorrectionPlan.Ok(ms(2026, 12, 8, 18, 45)), plan)
    }

    @Test fun sameDayIsUnchanged() {
        val plan = DateCorrectionMath.plan(ms(2026, 12, 10, 18, 45), LocalDate.of(2026, 12, 10), now, zone)
        assertEquals(DateCorrectionPlan.Unchanged, plan)
    }

    @Test fun futureDatesAreRefused() {
        val plan = DateCorrectionMath.plan(ms(2026, 12, 10, 9, 0), LocalDate.of(2026, 12, 20), now, zone)
        assertEquals(DateCorrectionPlan.InFuture, plan)
    }

    @Test fun movingToTodayNeverLandsAfterNow() {
        // The bill was at 18:45; moving it to today (now = 10:30) is capped at now, not 18:45 today.
        val plan = DateCorrectionMath.plan(ms(2026, 12, 10, 18, 45), LocalDate.of(2026, 12, 19), now, zone) as DateCorrectionPlan.Ok
        assertEquals(now, plan.newTime)
    }

    @Test fun recordWithoutARealTimeIsPlacedAtNoon() {
        val plan = DateCorrectionMath.plan(0L, LocalDate.of(2026, 12, 8), now, zone)
        assertEquals(DateCorrectionPlan.Ok(ms(2026, 12, 8, 12, 0)), plan)
    }

    @Test fun missingDatesAreNeverTreatedAsRealDates() {
        assertFalse(isKnownTime(null))
        assertFalse(isKnownTime(0L))
        assertFalse(isKnownTime(-5L))
        assertTrue(isKnownTime(ms(2026, 12, 8)))
    }

    @Test fun amountsAreNotPartOfTheCorrection() {
        // The plan carries only a new timestamp; there is no amount to change.
        val ok = DateCorrectionMath.plan(ms(2026, 12, 10, 9, 0), LocalDate.of(2026, 12, 9), now, zone)
        assertTrue(ok is DateCorrectionPlan.Ok)
    }
}
