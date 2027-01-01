/*
 * Copyright © 2026 moehreag <moehreag@gmail.com> & Contributors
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

import kotlin.math.max

object FpsFormatter {
	/**
	 * Formats FPS for display. When [showMinMax] is true, appends the 1% low and max
	 * over the sampled window. "1% low" is the minimum sample in the 5-second window
	 * (one sample per second), which is a conservative low for that window.
	 */
	@JvmStatic
	fun format(currentFps: Int, samples: IntArray, sampleCount: Int, showMinMax: Boolean): String {
		if (!showMinMax || sampleCount <= 0) {
			return "$currentFps FPS"
		}
		var min = Int.MAX_VALUE
		var maxVal = Int.MIN_VALUE
		val count = max(0, minOf(sampleCount, samples.size))
		for (i in 0 until count) {
			val v = samples[i]
			if (v < min) min = v
			if (v > maxVal) maxVal = v
		}
		if (count == 0) {
			return "$currentFps FPS"
		}
		return "$currentFps FPS ($min 1% low / $maxVal max)"
	}
}
