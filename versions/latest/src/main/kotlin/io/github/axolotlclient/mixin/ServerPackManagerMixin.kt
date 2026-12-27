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

package io.github.axolotlclient.mixin

import com.google.common.hash.HashCode
import io.github.axolotlclient.util.ServerPackSkip
import net.minecraft.client.resources.server.ServerPackManager
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo
import java.net.URL
import java.util.UUID

/**
 * Same-hash server pack reuse (issue #125): a rejoin with an identical pack skips the
 * download-and-reload round trip, and the disconnect teardown keeps a verified pack loaded.
 * See [ServerPackSkip] for the decision logic.
 */
@Mixin(ServerPackManager::class)
abstract class ServerPackManagerMixin {

	@Inject(method = ["pushPack"], at = [At("HEAD")], cancellable = true)
	private fun `axolotlclient$onPushPack`(id: UUID, url: URL, hash: HashCode?, ci: CallbackInfo) {
		val self = this as ServerPackManagerAccessor
		if (
			ServerPackSkip.onPushPack(
				id, url, hash,
				self.`axolotlclient$getPromptStatus`(),
				self.`axolotlclient$getPackLoadFeedback`()
			)
		) {
			ci.cancel()
		}
	}

	@Inject(method = ["pushLocalPack"], at = [At("HEAD")])
	private fun `axolotlclient$onPushLocalPack`(id: UUID, path: java.nio.file.Path, ci: CallbackInfo) {
		ServerPackSkip.onPushLocalPack(id, path)
	}

	@Inject(method = ["popAll"], at = [At("HEAD")], cancellable = true)
	private fun `axolotlclient$onPopAll`(ci: CallbackInfo) {
		// Retention only applies to the disconnect teardown: a server-sent pack-pop or a
		// failed world load must still remove the pack through the vanilla path.
		if (ServerPackSkip.shouldRetainOnPopAll()) {
			ci.cancel()
		}
	}
}
