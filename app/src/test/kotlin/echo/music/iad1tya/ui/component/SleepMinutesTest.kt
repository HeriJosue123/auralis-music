package echo.music.iad1tya.ui.component

import org.junit.Assert.assertEquals
import org.junit.Test

class SleepMinutesTest {
  @Test
  fun theBarGoesFromFiveMinutesToTwoHoursInStepsOfFive() {
    assertEquals(5, sleepMinutesAt(0f))
    assertEquals(120, sleepMinutesAt(1f))
    for (minutes in 5..120 step 5) assertEquals(minutes, sleepMinutesAt(sleepFractionOf(minutes)))
    for (i in 0..100) assertEquals(0, sleepMinutesAt(i / 100f) % 5)
  }
}
