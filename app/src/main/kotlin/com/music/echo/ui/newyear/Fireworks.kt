package echo.music.iad1tya.ui.newyear

import java.time.LocalDate
import java.time.Month
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** The year to greet on [today], or null outside the holidays (31 December to 7 January). */
fun newYearToGreet(today: LocalDate): Int? =
  when {
    today.month == Month.DECEMBER && today.dayOfMonth == 31 -> today.year + 1
    today.month == Month.JANUARY && today.dayOfMonth <= 7 -> today.year
    else -> null
  }

/** A point in the scene: x to the right, y up, z away from the viewer; 1 is half the screen width. */
data class Point3(val x: Float, val y: Float, val z: Float)

/** One rocket: it climbs from the ground to [burst] and opens there into [sparks]. */
class Shell(
  val launchAt: Float,
  val climb: Float,
  val burst: Point3,
  val color: Int,
  val accent: Int,
  /** How fast each spark leaves the centre, one per direction. */
  val sparks: List<Point3>,
  val sparkLife: Float,
  val gravity: Float,
) {
  val burstAt: Float
    get() = launchAt + climb

  /** Where the rocket is [t] seconds after launch, slowing down as it nears the burst. */
  fun rocketAt(t: Float): Point3 {
    val p = (t / climb).coerceIn(0f, 1f)
    val eased = 1f - (1f - p) * (1f - p)
    val sway = sin(p * 9f) * 0.012f * (1f - p)
    return Point3(
      burst.x * (0.75f + 0.25f * eased) + sway,
      GROUND + (burst.y - GROUND) * eased,
      burst.z,
    )
  }

  /** Where [spark] is [t] seconds after the burst: thrown out, held back by the air, then falling. */
  fun sparkAt(spark: Point3, t: Float): Point3 {
    val reach = (1f - exp(-DRAG * t)) / DRAG
    return Point3(
      burst.x + spark.x * reach,
      burst.y + spark.y * reach - gravity * t * t / 2f,
      burst.z + spark.z * reach,
    )
  }

  companion object {
    const val GROUND = -1.9f
    private const val DRAG = 2.4f
  }
}

/** A looping show. Everything is a function of time, so a frame costs no memory. */
class FireworkShow(seed: Int = 2027) {
  val duration = SHELLS * SPACING
  val shells: List<Shell> = buildList {
    val random = Random(seed)
    repeat(SHELLS) { i ->
      val (color, accent) = PALETTE[i % PALETTE.size]
      val side = if (i % 2 == 0) -1f else 1f
      add(
        Shell(
          launchAt = i * SPACING + random.nextFloat() * 0.2f,
          climb = 0.85f + random.nextFloat() * 0.3f,
          burst =
            Point3(
              side * (0.15f + random.nextFloat() * 0.5f),
              0.75f + random.nextFloat() * 0.75f,
              random.nextFloat() * 1.2f - 0.4f,
            ),
          color = color,
          accent = accent,
          sparks = if (i % 4 == 3) ring(random) else sphere(random, 1.5f + random.nextFloat() * 0.5f),
          sparkLife = 1.7f + random.nextFloat() * 0.5f,
          gravity = 0.35f,
        ),
      )
    }
  }

  private fun sphere(random: Random, speed: Float): List<Point3> =
    List(SPARKS) { i ->
      val y = 1f - 2f * (i + 0.5f) / SPARKS
      val r = sqrt(1f - y * y)
      val a = i * GOLDEN_ANGLE
      val s = speed * (0.88f + random.nextFloat() * 0.2f)
      Point3(cos(a) * r * s, y * s, sin(a) * r * s)
    }

  /** A tilted ring around a small ball, like a planet. */
  private fun ring(random: Random): List<Point3> {
    val tilt = 0.5f + random.nextFloat() * 0.7f
    val band =
      List(SPARKS / 2) { i ->
        val a = (i * 2 * PI / (SPARKS / 2)).toFloat()
        val z = sin(a) * 2f
        Point3(cos(a) * 2f, z * sin(tilt), z * cos(tilt))
      }
    return band + sphere(random, 0.9f).filterIndexed { i, _ -> i % 2 == 0 }
  }

  companion object {
    private const val SHELLS = 20
    private const val SPACING = 0.5f
    private const val SPARKS = 110
    private const val GOLDEN_ANGLE = 2.3999632f

    /** Auralis magenta, violet, blue and cyan, with gold and white for the party. */
    private val PALETTE =
      listOf(
        0xFFFF2BD6.toInt() to 0xFFFFC2F3.toInt(),
        0xFF29E0FF.toInt() to 0xFFFFFFFF.toInt(),
        0xFFFFC34D.toInt() to 0xFFFFF1C9.toInt(),
        0xFF8A5BFF.toInt() to 0xFF29E0FF.toInt(),
        0xFF3D7BFF.toInt() to 0xFFFF7BE5.toInt(),
      )
  }
}
