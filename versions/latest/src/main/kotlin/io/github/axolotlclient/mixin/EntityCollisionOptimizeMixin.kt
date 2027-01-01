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

import com.llamalad7.mixinextras.injector.wrapoperation.Operation
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation
import io.github.axolotlclient.AxolotlClient
import io.github.axolotlclient.util.EntityOptimizations
import io.github.axolotlclient.util.PerformanceStats
import net.minecraft.client.Minecraft
import net.minecraft.world.entity.Entity
import net.minecraft.world.level.Level
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.shapes.VoxelShape
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.injection.At

/**
 * `optimize_entity_collisions` (issue #190): in `Entity.collide`, skip the client-side
 * entity-vs-entity collision shapes lookup for entities other than the local player and
 * the camera entity. Block collision shapes are collected separately by vanilla and are
 * untouched, and the server side never enters this path, so movement remains authoritative
 * on the server and the local player's own physics are unchanged.
 */
@Mixin(Entity::class)
abstract class EntityCollisionOptimizeMixin {

	@WrapOperation(
		method = ["collide(Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/Vec3;"],
		at = [At(
			value = "INVOKE",
			target = "Lnet/minecraft/world/level/Level;getEntityCollisions(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;)Ljava/util/List;"
		)]
	)
	private fun `axolotlclient$skipEntityCollisions`(
		level: Level, entity: Entity, box: AABB, original: Operation<List<VoxelShape>>
	): List<VoxelShape> {
		val config = AxolotlClient.config()
		if (config != null) {
			val mc = Minecraft.getInstance()
			val exempt = EntityOptimizations.isCollisionExempt(entity === mc.player, entity === mc.cameraEntity)
			if (EntityOptimizations.shouldSkipEntityCollisions(config.optimizeEntityCollisions.get(), level.isClientSide, exempt)) {
				PerformanceStats.entityCollisionSkipped()
				return emptyList()
			}
		}
		return original.call(level, entity, box)
	}
}
