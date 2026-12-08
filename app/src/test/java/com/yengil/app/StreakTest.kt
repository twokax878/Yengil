package com.yengil.app

import org.junit.Assert.*
import org.junit.Test

class StreakTest {
    @Test fun consecutive() { assertEquals(3, Streak.current(setOf(8L, 9L, 10L), 10L)) }
    @Test fun gapResets() { assertEquals(1, Streak.current(setOf(5L, 6L, 10L), 10L)) }
    @Test fun yesterdayStillCounts() { assertEquals(2, Streak.current(setOf(8L, 9L), 10L)) }
    @Test fun noneIsZero() { assertEquals(0, Streak.current(emptySet(), 10L)); assertEquals(0, Streak.current(setOf(3L), 10L)) }
    @Test fun parseFormat() { val s = Streak.parse("1,2,x,3"); assertEquals(setOf(1L, 2L, 3L), s); assertEquals("1,2,3", Streak.format(s, 10L)) }
}
