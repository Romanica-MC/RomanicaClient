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

package io.github.axolotlclient.mixin

import io.github.axolotlclient.util.EntityOptimizations
import io.github.axolotlclient.util.duck.HologramRenderState
import net.minecraft.client.renderer.entity.ArmorStandRenderer
import net.minecraft.client.renderer.entity.state.ArmorStandRenderState
import net.minecraft.world.entity.decoration.ArmorStand
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo

/**
 * Marks the extracted render state when the armour stand has a custom name, which is how
 * issue #190 distinguishes an armour-stand hologram from a regular armour stand.
 */
@Mixin(ArmorStandRenderer::class)
abstract class ArmorStandOptimizeMixin {

	@Inject(
		method = ["extractRenderState(Lnet/minecraft/world/entity/decoration/ArmorStand;Lnet/minecraft/client/renderer/entity/state/ArmorStandRenderState;F)V"],
		at = [At("TAIL")]
	)
	private fun `axolotlclient$markHologram`(
		stand: ArmorStand, state: ArmorStandRenderState, partialTick: Float, ci: CallbackInfo
	) {
		val hologram = EntityOptimizations.isArmorStandHologram(true, stand.customName != null)
		(state as HologramRenderState).`axolotlclient$setHologram`(hologram)
	}
}
