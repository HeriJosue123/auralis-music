package echo.music.iad1tya.ui.component

import org.junit.Assert.assertEquals
import org.junit.Test

class SleepMinutesTest {
  @Test
  fun aFullTurnOfTheRecordIsTwoHoursInStepsOfFive() {
    assertEquals(30, sleepMinutesAt(0.25f, 30))
    assertEquals(60, sleepMinutesAt(0.5f, 55))
    for (minutes in 5..120 step 5) assertEquals(minutes, sleepMinutesAt(minutes / 120f, minutes))
    for (i in 0..100) assertEquals(0, sleepMinutesAt(i / 100f, 60) % 5)
  }

  @Test
  fun passingTheTopStopsInsteadOfJumping() {
    assertEquals(120, sleepMinutesAt(0.02f, 120))
    assertEquals(5, sleepMinutesAt(0.98f, 5))
    assertEquals(5, sleepMinutesAt(0f, 5))
  }

  @Test
  fun turnsStartAtTheTopAndGoClockwise() {
    assertEquals(0f, turnOf(0f, -10f), 0.001f)
    assertEquals(0.25f, turnOf(10f, 0f), 0.001f)
    assertEquals(0.5f, turnOf(0f, 10f), 0.001f)
    assertEquals(0.75f, turnOf(-10f, 0f), 0.001f)
  }
}
