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
import java.util.Locale

import io.github.axolotlclient.AxolotlClientConfig.api.options.Option
import io.github.axolotlclient.AxolotlClientConfig.impl.options.BooleanOption
import io.github.axolotlclient.AxolotlClientConfig.impl.options.EnumOption
import io.github.axolotlclient.bridge.entity.AxoPlayer
import io.github.axolotlclient.bridge.util.AxoIdentifier
import io.github.axolotlclient.modules.hud.gui.entry.SimpleTextHudEntry

/**
 * This implementation of Hud modules is based on KronHUD.
 * <a href="https://github.com/DarkKronicle/KronHUD">Github Link.</a>
 *
 * <p>License: GPL-3.0</p>
 */
class SpeedHud : SimpleTextHudEntry(true) {
	private val includeVerticalSpeed = BooleanOption("include_vertical_speed", false)
	private val unit: EnumOption<SpeedUnit> = EnumOption("speedhud.unit", SpeedUnit::class.java, SpeedUnit.BPS)

	private val samples = ArrayDeque<Double>(SpeedEstimator.SAMPLE_WINDOW)
	private var currentSpeedBlocksPerTick = 0.0

	override fun getId(): AxoIdentifier = ID

	override fun tickable(): Boolean = true

	override fun tick() {
		val player: AxoPlayer? = client.`br$getPlayer`()
		if (player == null) {
			samples.clear()
			currentSpeedBlocksPerTick = 0.0
			return
		}

		val entity = player.`br$getVehicle`() ?: player
		var vec = entity.`br$getVelocity`()
		if (!includeVerticalSpeed.get() || (entity.`br$isOnGround`() && vec.y < 0)) {
			vec = vec.y(0.0)
		}

		SpeedEstimator.pushSample(samples, vec.len(), SpeedEstimator.SAMPLE_WINDOW)
		currentSpeedBlocksPerTick = SpeedEstimator.averageSpeed(samples)
	}

	override fun getConfigurationOptions(): MutableList<Option<*>> {
		val options = super.getConfigurationOptions()
		options.add(includeVerticalSpeed)
		options.add(unit)
		return options
	}

	override fun getValue(): String = formatSpeed(currentSpeedBlocksPerTick, unit.get())

	override fun getPlaceholderValue(): String = "4.35"

	override fun getLabel(): String = unit.get().label

	companion object {
		const val SAMPLE_WINDOW = SpeedEstimator.SAMPLE_WINDOW

		private val ID: AxoIdentifier = AxoIdentifier.of("kronhud", "speedhud")
		private val FORMATTER: NumberFormat = DecimalFormat("#0.00")

		/** Average horizontal/selected speed over the collected per-tick samples. */
		@JvmStatic
		fun averageSpeed(samples: Collection<Double>): Double = SpeedEstimator.averageSpeed(samples)

		/** Adds a sample and keeps only the last [windowSize] values. */
		@JvmStatic
		fun pushSample(samples: ArrayDeque<Double>, value: Double, windowSize: Int) {
			SpeedEstimator.pushSample(samples, value, windowSize)
		}

		/** Converts blocks/tick to the selected display unit. */
		@JvmStatic
		fun speedPerSecond(blocksPerTick: Double, unit: SpeedUnit): Double =
			SpeedEstimator.speedPerSecond(blocksPerTick, unit.perTickToUnit)

		/** Formats a blocks/tick speed in the selected unit. */
		@JvmStatic
		fun formatSpeed(blocksPerTick: Double, unit: SpeedUnit): String =
			FORMATTER.format(SpeedEstimator.speedPerSecond(blocksPerTick, unit.perTickToUnit))
	}
}

/** Display units (Alpine "unit", M6). */
enum class SpeedUnit(@JvmField val label: String, @JvmField val perTickToUnit: Double) {
	BPS("blocks/s", 20.0),
	MPS("m/s", 20.0),
	KMH("km/h", 72.0),
	MPH("mph", 44.7387);

	override fun toString(): String = "speedhud.unit." + name.lowercase(Locale.ROOT)
}

/** Pure speed calculation helpers with no Minecraft dependencies. */
object SpeedEstimator {
	const val SAMPLE_WINDOW = 10

	/** Average horizontal/selected speed over the collected per-tick samples. */
	@JvmStatic
	fun averageSpeed(samples: Collection<Double>): Double {
		if (samples.isEmpty()) return 0.0
		return samples.sum() / samples.size
	}

	/** Adds a sample and keeps only the last [windowSize] values. */
	@JvmStatic
	fun pushSample(samples: ArrayDeque<Double>, value: Double, windowSize: Int) {
		samples.addLast(value)
		while (samples.size > windowSize) {
			samples.removeFirst()
		}
	}

	/** Converts blocks/tick to the selected display unit. */
	@JvmStatic
	fun speedPerSecond(blocksPerTick: Double, perTickToUnit: Double): Double = blocksPerTick * perTickToUnit

	/** Formats a blocks/tick speed in the selected unit. */
	@JvmStatic
	fun formatSpeed(blocksPerTick: Double, perTickToUnit: Double, formatter: NumberFormat = DecimalFormat("#0.00")): String =
		formatter.format(speedPerSecond(blocksPerTick, perTickToUnit))
}
