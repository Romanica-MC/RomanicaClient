/*
 * Copyright © 2024 moehreag <moehreag@gmail.com> & Contributors
 *
 * This file is part of AxolotlClient.
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.
 *
 * For more information, see the LICENSE file.
 */

package io.github.axolotlclient.modules.hud.gui.hud.simple

import java.text.DecimalFormat
import java.text.NumberFormat
import java.util.function.Consumer

import io.github.axolotlclient.AxolotlClientConfig.api.options.Option
import io.github.axolotlclient.AxolotlClientConfig.api.util.Color
import io.github.axolotlclient.AxolotlClientConfig.impl.options.BooleanOption
import io.github.axolotlclient.AxolotlClientConfig.impl.options.ColorOption
import io.github.axolotlclient.bridge.events.Events
import io.github.axolotlclient.bridge.render.AxoRenderContext
import io.github.axolotlclient.bridge.util.AxoIdentifier
import io.github.axolotlclient.modules.hud.gui.entry.SimpleTextHudEntry
import kotlin.math.max
import kotlin.math.min

/**
 * This implementation of Hud modules is based on KronHUD.
 * <a href="https://github.com/DarkKronicle/KronHUD">Github Link.</a>
 *
 * <p>License: GPL-3.0</p>
 */
class TPSHud : SimpleTextHudEntry(true) {
	private val showInSingleplayer = BooleanOption("show_in_singleplayer", false)
	// ADAPTIVE COLOUR TIERS (Alpine parity M2): green when healthy, degrading through
	// yellow and orange to red as the server struggles. When disabled (or while the
	// first sample is still pending) the module's regular text colour option applies.
	// The tier thresholds follow the Alpine profile's four colour settings (M6).
	private val adaptiveColor = BooleanOption("adaptivecolor", true)
	private val highTpsColor = ColorOption("high_tps_color", Color(53, 219, 103).immutable())
	private val mediumTpsColor = ColorOption("medium_tps_color", Color(232, 197, 99).immutable())
	private val lowTpsColor = ColorOption("low_tps_color", Color(234, 164, 100).immutable())
	private val criticalTpsColor = ColorOption("critical_tps_color", Color(191, 34, 34).immutable())

	private val window = TpsWindow(TpsEstimator.WINDOW_SIZE)
	private var tps = -1.0

	override fun init() {
		Events.UPDATE_TIME.register(
			Consumer { ticks: Long ->
				val estimate = window.onTimeUpdate(ticks, System.nanoTime())
				if (estimate >= 0.0) {
					tps = estimate
				}
			}
		)
	}

	override fun getId(): AxoIdentifier = ID

	override fun getValue(): String {
		if (tps < 0) {
			return "--"
		}
		return FORMATTER.format(tps)
	}

	override fun getPlaceholderValue(): String = "20.0"

	override fun getLabel(): String = "TPS"

	override fun getTextColor(): Color {
		if (!adaptiveColor.get() || tps < 0) {
			return super.getTextColor()
		}
		return when (TpsEstimator.tpsTier(tps)) {
			TpsTier.HIGH -> highTpsColor.get()
			TpsTier.MEDIUM -> mediumTpsColor.get()
			TpsTier.LOW -> lowTpsColor.get()
			TpsTier.CRITICAL -> criticalTpsColor.get()
		}
	}

	override fun render(ctx: AxoRenderContext, delta: Float) {
		if (!showInSingleplayer.get() && client.`br$isLocalServer`()) {
			return
		}
		super.render(ctx, delta)
	}

	override fun getConfigurationOptions(): MutableList<Option<*>> {
		val options = super.getConfigurationOptions()
		options.add(showInSingleplayer)
		options.add(adaptiveColor)
		options.add(highTpsColor)
		options.add(mediumTpsColor)
		options.add(lowTpsColor)
		options.add(criticalTpsColor)
		return options
	}

	companion object {
		const val WINDOW_SIZE = TpsEstimator.WINDOW_SIZE
		const val MIN_PACKETS_FOR_ESTIMATE = TpsEstimator.MIN_PACKETS_FOR_ESTIMATE

		@JvmField
		val ID: AxoIdentifier = AxoIdentifier.of("kronhud", "tpshud")
		private val FORMATTER: NumberFormat = DecimalFormat("#0.0")

		/** Pure TPS estimate from a single delta (kept for compatibility). */
		@JvmStatic
		fun estimateTps(passedTicks: Int, elapsedMilli: Double): Double =
			TpsEstimator.estimateTps(passedTicks, elapsedMilli)

		/** Pure TPS estimate over a rolling window of packet deltas. */
		@JvmStatic
		fun estimateTpsWindow(samples: List<TpsSample>): Double =
			TpsEstimator.estimateTpsWindow(samples)

		@JvmStatic
		fun clampTps(value: Double): Double = TpsEstimator.clampTps(value)

		@JvmStatic
		fun tpsTier(tps: Double): TpsTier = TpsEstimator.tpsTier(tps)
	}
}

data class TpsSample(val passedTicks: Int, val elapsedMilli: Double)

enum class TpsTier { HIGH, MEDIUM, LOW, CRITICAL }

/** Pure TPS calculation helpers with no Minecraft dependencies. */
object TpsEstimator {
	const val WINDOW_SIZE = 5
	const val MIN_PACKETS_FOR_ESTIMATE = 2

	/** Pure TPS estimate from a single delta. */
	@JvmStatic
	fun estimateTps(passedTicks: Int, elapsedMilli: Double): Double {
		if (passedTicks <= 0 || elapsedMilli <= 0.0) return -1.0
		return clampTps(passedTicks * 1000.0 / elapsedMilli)
	}

	/** Pure TPS estimate over a rolling window of packet deltas. */
	@JvmStatic
	fun estimateTpsWindow(samples: List<TpsSample>): Double {
		if (samples.isEmpty()) return -1.0
		var totalTicks = 0
		var totalMillis = 0.0
		for (s in samples) {
			if (s.passedTicks <= 0 || s.elapsedMilli <= 0.0) continue
			totalTicks += s.passedTicks
			totalMillis += s.elapsedMilli
		}
		if (totalTicks <= 0 || totalMillis <= 0.0) return -1.0
		return clampTps(totalTicks * 1000.0 / totalMillis)
	}

	@JvmStatic
	fun clampTps(value: Double): Double = min(20.0, max(0.0, value))

	@JvmStatic
	fun tpsTier(tps: Double): TpsTier {
		if (tps >= 19.5) return TpsTier.HIGH
		if (tps >= 17.0) return TpsTier.MEDIUM
		if (tps >= 14.0) return TpsTier.LOW
		return TpsTier.CRITICAL
	}
}

/**
 * Rolling TPS estimator over world-time update packets. The first packet establishes
 * a baseline; the second yields the first estimate. Keeps at most [maxSamples] deltas.
 */
class TpsWindow(private val maxSamples: Int = TpsEstimator.WINDOW_SIZE) {
	private val samples = ArrayDeque<TpsSample>()
	private var packetsReceived = 0
	private var lastTick = -1L
	private var lastUpdateNano = -1L

	/** Feed a world-time packet. Returns current TPS estimate or -1 if not enough data. */
	fun onTimeUpdate(ticks: Long, nowNano: Long): Double {
		if (lastTick < 0) {
			lastTick = ticks
			lastUpdateNano = nowNano
			packetsReceived = 1
			return -1.0
		}

		val elapsedMilli = (nowNano - lastUpdateNano) / 1_000_000.0
		val passedTicks = (ticks - lastTick).toInt()
		lastTick = ticks
		lastUpdateNano = nowNano
		packetsReceived++

		if (passedTicks > 0 && elapsedMilli > 0.0) {
			samples.addLast(TpsSample(passedTicks, elapsedMilli))
			while (samples.size > maxSamples) {
				samples.removeFirst()
			}
		}

		if (packetsReceived < TpsEstimator.MIN_PACKETS_FOR_ESTIMATE) return -1.0
		return TpsEstimator.estimateTpsWindow(samples.toList())
	}

	fun packetsReceived(): Int = packetsReceived

	fun samples(): List<TpsSample> = samples.toList()

	fun reset() {
		samples.clear()
		packetsReceived = 0
		lastTick = -1L
		lastUpdateNano = -1L
	}
}
