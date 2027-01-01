package echo.music.iad1tya.ui.newyear

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NewYearTest {
  @Test
  fun greetsFromNewYearsEveToTheFirstWeek() {
    assertNull(newYearToGreet(LocalDate.of(2026, 12, 30)))
    assertEquals(2027, newYearToGreet(LocalDate.of(2026, 12, 31)))
    assertEquals(2027, newYearToGreet(LocalDate.of(2027, 1, 1)))
    assertEquals(2027, newYearToGreet(LocalDate.of(2027, 1, 7)))
    assertNull(newYearToGreet(LocalDate.of(2027, 1, 8)))
  }

  @Test
  fun sparksStartWhereTheRocketEndsAndSpreadInDepth() {
    for (shell in FireworkShow().shells) {
      val end = shell.rocketAt(shell.climb)
      assertEquals(shell.burst.y, end.y, 0.001f)
      assertEquals(shell.burst.x, end.x, 0.001f)
      assertEquals(shell.burst, shell.sparkAt(shell.sparks.first(), 0f))
      val depths = shell.sparks.map { shell.sparkAt(it, 0.5f).z }
      assertTrue(depths.max() - depths.min() > 0.3f)
    }
  }
}
