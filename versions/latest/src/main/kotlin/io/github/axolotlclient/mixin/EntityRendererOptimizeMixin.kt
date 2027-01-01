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

import io.github.axolotlclient.AxolotlClient
import io.github.axolotlclient.util.DisplayNameCache
import io.github.axolotlclient.util.EntityOptimizations
import io.github.axolotlclient.util.PerformanceStats
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.entity.EntityRenderer
import net.minecraft.client.renderer.entity.state.EntityRenderState
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.entity.player.Player
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable

/**
 * Issue #190 render optimizations on `EntityRenderer`:
 *
 * - `optimize_display_name` caches the formatted name-tag component per entity until the
 *   name, its style, team formatting or the entity identity changes.
 * - `hide_mob_nametags` drops the name tag of living non-player mobs right after vanilla
 *   extracts it, so the submit side never sees it. The camera entity stays exempt.
 */
@Mixin(EntityRenderer::class)
abstract class EntityRendererOptimizeMixin {

	@Inject(
		method = ["getNameTag(Lnet/minecraft/world/entity/Entity;)Lnet/minecraft/network/chat/Component;"],
		at = [At("HEAD")],
		cancellable = true
	)
	private fun `axolotlclient$cacheDisplayName`(entity: Entity, cir: CallbackInfoReturnable<Component>) {
		val config = AxolotlClient.config() ?: return
		if (!config.optimizeDisplayName.get()) {
			return
		}
		val lookup = DisplayNameCacheHolder.cache.get(entity.id, displayNameSignature(entity)) { entity.displayName }
		if (lookup.cached) {
			PerformanceStats.displayNameCacheHit()
		} else {
			PerformanceStats.displayNameRecomputed()
		}
		cir.setReturnValue(lookup.value)
	}

	@Inject(
		method = ["extractNameTags(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/entity/state/EntityRenderState;FDD)V"],
		at = [At("TAIL")]
	)
	private fun `axolotlclient$hideMobNameTags`(
		entity: Entity, state: EntityRenderState, partialTick: Float, nameTagDistance: Double,
		scoreDistance: Double, ci: CallbackInfo
	) {
		val config = AxolotlClient.config() ?: return
		if (state.nameTag == null || !config.hideMobNametags.get()) {
			return
		}
		val isMob = EntityOptimizations.isMob(entity is LivingEntity, entity is Player, entity is ArmorStand)
		val isCamera = entity === Minecraft.getInstance().cameraEntity
		if (EntityOptimizations.shouldHideMobNameTag(true, isMob, isCamera)) {
			state.nameTag = null
			PerformanceStats.mobNameTagHidden()
		}
	}

	/**
	 * Everything `Entity.getDisplayName()` depends on for a non-player entity, plus the
	 * player profile and team formatting for players. `Component.equals` compares text,
	 * style and siblings, so a style-only change invalidates the entry too.
	 */
	private fun displayNameSignature(entity: Entity): Any {
		val team = entity.team
		val common = listOf(
			entity.customName, entity.uuid, team?.playerPrefix, team?.playerSuffix, team?.color
		)
		return if (entity is Player) {
			common + entity.gameProfile
		} else {
			common + entity.type
		}
	}

	private object DisplayNameCacheHolder {
		val cache = DisplayNameCache<Int, Any, Component>()
	}
}
