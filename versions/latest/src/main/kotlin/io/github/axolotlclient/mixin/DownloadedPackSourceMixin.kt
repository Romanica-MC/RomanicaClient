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

import io.github.axolotlclient.util.ServerPackSkip
import net.minecraft.client.resources.server.DownloadedPackSource
import net.minecraft.client.resources.server.PackReloadConfig
import net.minecraft.client.resources.server.ServerPackManager
import net.minecraft.network.Connection
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo

/**
 * Connection bookkeeping for the same-hash server pack reuse (issue #125): every new
 * connection resets the "pushed" marker used by the packless-join sweep, and the hooks
 * also (re-)install the recording downloader/feedback wrappers. See [ServerPackSkip].
 */
@Mixin(DownloadedPackSource::class)
abstract class DownloadedPackSourceMixin {

	@Inject(method = ["configureForServerControl"], at = [At("TAIL")])
	private fun `axolotlclient$onConfigureForServerControl`(
		connection: Connection,
		promptStatus: ServerPackManager.PackPromptStatus,
		ci: CallbackInfo
	) {
		ServerPackSkip.onConnectionConfigured(this as DownloadedPackSourceAccessor)
	}

	@Inject(method = ["configureForLocalWorld"], at = [At("TAIL")])
	private fun `axolotlclient$onConfigureForLocalWorld`(ci: CallbackInfo) {
		ServerPackSkip.onConnectionConfigured(this as DownloadedPackSourceAccessor)
	}

	@Inject(method = ["cleanupAfterDisconnect"], at = [At("HEAD")])
	private fun `axolotlclient$onCleanupAfterDisconnectStart`(ci: CallbackInfo) {
		ServerPackSkip.setDisconnectCleanupInProgress(true)
	}

	@Inject(method = ["cleanupAfterDisconnect"], at = [At("TAIL")])
	private fun `axolotlclient$onCleanupAfterDisconnectEnd`(ci: CallbackInfo) {
		ServerPackSkip.setDisconnectCleanupInProgress(false)
	}

	@Inject(method = ["startReload"], at = [At("HEAD")])
	private fun `axolotlclient$onStartReload`(callbacks: PackReloadConfig.Callbacks, ci: CallbackInfo) {
		ServerPackSkip.onReloadScheduled()
	}
}
