package io.github.axolotlclient.modules.hud.gui.hud.simple

import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

object StopwatchFormat {
	private const val NANOS_PER_CENTISECOND = 10_000_000L
	private const val CENTISECONDS_PER_SECOND = 100L
	private const val SECONDS_PER_MINUTE = 60L
	private const val MINUTES_PER_HOUR = 60L

	@JvmStatic
	fun formatElapsedNanos(nanos: Long): String {
		val totalCentiseconds = (nanos.coerceAtLeast(0) / NANOS_PER_CENTISECOND)
		val centiseconds = (totalCentiseconds % CENTISECONDS_PER_SECOND).toInt()
		val totalSeconds = totalCentiseconds / CENTISECONDS_PER_SECOND
		val seconds = (totalSeconds % SECONDS_PER_MINUTE).toInt()
		val totalMinutes = totalSeconds / SECONDS_PER_MINUTE
		val minutes = (totalMinutes % MINUTES_PER_HOUR).toInt()
		val hours = totalMinutes / MINUTES_PER_HOUR
		return if (hours > 0) {
			String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
		} else {
			String.format(Locale.ROOT, "%02d:%02d.%02d", minutes, seconds, centiseconds)
		}
	}
}

object ReachFormat {
	@JvmStatic
	fun formatDistance(distance: Double, decimalPlaces: Int): String {
		val clampedPlaces = decimalPlaces.coerceIn(0, 15)
		val format = StringBuilder("0")
		if (clampedPlaces > 0) {
			format.append(".")
			format.append("0".repeat(clampedPlaces))
		}
		val formatter = DecimalFormat(format.toString(), DecimalFormatSymbols.getInstance(Locale.ROOT))
		formatter.roundingMode = RoundingMode.HALF_UP
		return formatter.format(distance.coerceAtLeast(0.0))
	}
}
