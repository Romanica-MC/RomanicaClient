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

package io.github.axolotlclient.util

import com.google.common.hash.HashCode
import com.google.common.hash.Hashing
import io.github.axolotlclient.mixin.DownloadedPackSourceAccessor
import io.github.axolotlclient.mixin.ServerPackManagerAccessor
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.minecraft.client.resources.server.PackDownloader
import net.minecraft.client.resources.server.PackLoadFeedback
import net.minecraft.client.resources.server.ServerPackManager
import net.minecraft.server.packs.DownloadQueue
import org.slf4j.LoggerFactory
import java.io.IOException
import java.net.URL
import java.nio.file.Files
import java.nio.file.Path
import java.util.UUID
import java.util.function.Consumer

/**
 * Skips the full resource reload when a server pushes a pack identical to the one that is
 * already loaded (issue #125): rejoining a server used to reload every texture for ~13 s
 * even though the pack file was unchanged and already on disk.
 *
 * How it works, against vanilla's [ServerPackManager] flow:
 *
 * - Every pack the game downloads passes through our recording [PackDownloader] wrapper,
 *   which learns the real file behind each pack id; every load/confirm/failure report passes
 *   through our recording [PackLoadFeedback] wrapper, which learns which pack the game
 *   actually applied (`APPLIED`) and when one stops being loaded.
 * - On disconnect ([ServerPackManager.popAll]) we keep a fully-loaded, hash-verified server
 *   pack applied instead of unloading it (vanilla would trigger a full reload).
 * - When a server then pushes a pack, we re-hash the real file behind the loaded pack and
 *   compare it with the hash the server is asking for. If they match, the push is answered
 *   with the same ACCEPTED/DOWNLOADED/APPLIED feedback vanilla would send after a real load
 *   and the reload is skipped. If not, vanilla runs untouched.
 *
 * The reload is only ever skipped when the file on disk verifies against the hash the server
 * is asking for right now - never based on the pack's name or URL, and never when the hash
 * is missing, the file was deleted or it no longer matches (corrupted). Leaving for another
 * server still removes or replaces the pack through the normal vanilla paths.
 */
object ServerPackSkip {

	private val LOGGER = LoggerFactory.getLogger("ServerPackSkip")

	private val lock = Any()

	/** Bookkeeping for one pack entry the manager holds (or answered synthetically). */
	private class PackRecord {
		/** The hash the server declared for this pack, if any (local world packs have none). */
		var hash: HashCode? = null

		/** The real file backing this pack, learned from the download result. */
		var path: Path? = null
	}

	/** Every pack entry that has not reported a final result yet, by id. */
	private val packs = HashMap<UUID, PackRecord>()

	/** Ids the game confirmed as loaded (APPLIED final result) and that are not finalized. */
	private val appliedIds = HashSet<UUID>()

	/** Ids vanilla actually added to the manager (synthetic same-hash answers are not in it). */
	private val managerEntries = HashSet<UUID>()

	/** Ids answered synthetically by the same-hash fast path; the manager holds no entry for them. */
	private val fastPathIds = HashSet<UUID>()

	/** The manager entry that is currently applied, i.e. the pack that is really loaded. */
	private var activeManagerId: UUID? = null

	/** Whether the current connection already pushed a pack (guards the packless-join sweep). */
	private var pushedSinceConnectionStart = false

	/** True while the disconnect teardown runs; retention only applies inside it. */
	private var disconnectCleanupInProgress = false

	/** Server-pack reloads scheduled since client start; tests read the delta. */
	private var reloadCount = 0L

	private var manager: ServerPackManager? = null

	/**
	 * Test seam: when non-null, the recording downloader delegates here instead of the
	 * vanilla one, so gametests can run the real manager state machine without a network.
	 * Null in normal play.
	 */
	@JvmField
	var downloadDelegate: PackDownloader? = null

	fun init() {
		ClientPlayConnectionEvents.JOIN.register { _, _, _ -> onPlayConnectionJoined() }
	}

	/**
	 * Called when a connection is configured (remote server or local world), before any pack
	 * push. Always runs before the first push of that connection, so wrapping here covers
	 * every download and feedback report without needing the Minecraft instance at startup.
	 */
	@JvmStatic
	fun onConnectionConfigured(source: DownloadedPackSourceAccessor) {
		val accessor = source.`axolotlclient$getManager`() as ServerPackManagerAccessor
		synchronized(lock) {
			manager = source.`axolotlclient$getManager`()
			pushedSinceConnectionStart = false
		}
		// Wrap the vanilla downloader/feedback once; Auth re-installs a fresh vanilla
		// downloader on account logins, so re-wrap whenever ours is no longer in place.
		val downloader = accessor.`axolotlclient$getDownloader`()
		if (downloader != null && downloader !is RecordingDownloader) {
			accessor.`axolotlclient$setDownloader`(RecordingDownloader(downloader))
		}
		val feedback = accessor.`axolotlclient$getPackLoadFeedback`()
		if (feedback != null && feedback !is RecordingFeedback) {
			accessor.`axolotlclient$setPackLoadFeedback`(RecordingFeedback(feedback))
		}
	}

	/**
	 * Called before vanilla pushes a server pack. Returns true when the push was answered
	 * synthetically because an identical pack is already loaded (the caller then cancels the
	 * vanilla push); false when vanilla must run unchanged.
	 */
	fun onPushPack(
		id: UUID,
		url: URL?,
		hash: HashCode?,
		promptStatus: ServerPackManager.PackPromptStatus?,
		fallbackFeedback: PackLoadFeedback?
	): Boolean {
		synchronized(lock) {
			if (promptStatus == ServerPackManager.PackPromptStatus.DECLINED) {
				return false // vanilla reports DECLINED; nothing is added to the manager
			}
			pushedSinceConnectionStart = true
			if (promptStatus != ServerPackManager.PackPromptStatus.ALLOWED || hash == null) {
				retireLoadedPack()
				recordManagerEntry(id, hash, null)
				return false
			}
			val feedback = fallbackFeedback ?: return false
			// The skip is only allowed when the pack is really identical: hash the real file
			// behind the currently loaded pack and compare it with what the server asks for.
			val loaded = packs[activeManagerId]?.takeIf { record -> verifyFile(record, hash) }
			if (loaded == null) {
				retireLoadedPack()
				recordManagerEntry(id, hash, null)
				LOGGER.debug("Server pack {} cannot reuse the loaded pack; using the normal download/reload", id)
				return false
			}
			// Answer exactly as vanilla would after a successful download and load.
			fastPathIds.add(id)
			packs[id] = loaded
			feedback.reportUpdate(id, PackLoadFeedback.Update.ACCEPTED)
			feedback.reportUpdate(id, PackLoadFeedback.Update.DOWNLOADED)
			feedback.reportFinalResult(id, PackLoadFeedback.FinalResult.APPLIED)
			LOGGER.info("Server pack {} is identical to the already loaded pack (SHA-1 match on disk); skipping the resource reload", id)
			return true
		}
	}

	private fun recordManagerEntry(id: UUID, hash: HashCode?, path: Path?) {
		val record = packs.getOrPut(id) { PackRecord() }
		if (hash != null) {
			record.hash = hash
		}
		if (path != null) {
			record.path = path
		}
		managerEntries.add(id)
	}

	/** Drops the bookkeeping of the pack loaded before a newly pushed server pack. */
	private fun retireLoadedPack() {
		appliedIds.clear()
		managerEntries.clear()
		fastPathIds.clear()
		packs.clear()
		activeManagerId = null
	}

	/** Re-hashes the real file and compares it with the hash the server is asking for. */
	private fun verifyFile(record: PackRecord?, requested: HashCode): Boolean {
		val path = record?.path ?: return false
		if (!Files.isRegularFile(path)) {
			return false
		}
		return try {
			com.google.common.io.Files.asByteSource(path.toFile()).hash(Hashing.sha1()).equals(requested)
		} catch (e: IOException) {
			LOGGER.debug("Could not hash the cached server pack at {}", path, e)
			false
		}
	}

	/**
	 * Disconnect teardown ([ServerPackManager.popAll] while [cleanupAfterDisconnect] runs):
	 * when every pack the manager holds is a fully-loaded, hash-verified server pack with its
	 * file still on disk, keep it applied (no unload reload). Anything else - a world pack, a
	 * prompt still pending, a download in flight - lets vanilla run.
	 */
	@JvmStatic
	fun setDisconnectCleanupInProgress(inProgress: Boolean) {
		synchronized(lock) {
			disconnectCleanupInProgress = inProgress
		}
	}

	fun shouldRetainOnPopAll(): Boolean {
		synchronized(lock) {
			if (!disconnectCleanupInProgress) {
				return false
			}
			if (managerEntries.isEmpty()) {
				return false
			}
			val retainable = managerEntries.all { id ->
				id in appliedIds && packs[id]?.hash != null && packs[id]?.path != null
			} && packs.keys.all { it in managerEntries || it in fastPathIds }
			if (!retainable) {
				return false
			}
			if (packs.values.any { record -> record.path?.let(Files::isRegularFile) != true }) {
				return false
			}
			LOGGER.info("Keeping the server pack loaded while disconnected; the reload is skipped if the next server pushes the same pack")
			return true
		}
	}

	/** Called before vanilla adds a local world pack (no server hash) to the manager. */
	fun onPushLocalPack(id: UUID, path: Path) {
		synchronized(lock) {
			pushedSinceConnectionStart = true
			recordManagerEntry(id, null, path)
		}
	}

	/** Counts scheduled server-pack-driven reloads; gametests read the delta. */
	@JvmStatic
	fun onReloadScheduled() {
		synchronized(lock) {
			reloadCount++
		}
		LOGGER.debug("Server pack reload scheduled")
	}

	/**
	 * Play-phase start of a new connection. When nothing was pushed by now, the pack kept
	 * from the previous connection must go: remove it through the normal vanilla path.
	 */
	@JvmStatic
	fun onPlayConnectionJoined() {
		val manager = manager ?: return
		synchronized(lock) {
			if (pushedSinceConnectionStart || managerEntries.isEmpty()) {
				return
			}
			LOGGER.info("The new connection pushed no server pack; removing the pack kept from the previous connection")
			managerEntries.toList().forEach(manager::popPack)
			clearBookkeeping()
		}
	}

	private fun clearBookkeeping() {
		packs.clear()
		appliedIds.clear()
		managerEntries.clear()
		fastPathIds.clear()
		activeManagerId = null
	}

	private class RecordingDownloader(private val delegate: PackDownloader) : PackDownloader {

		override fun download(
			requests: MutableMap<UUID, DownloadQueue.DownloadRequest>,
			consumer: Consumer<DownloadQueue.BatchResult>
		) {
			(ServerPackSkip.downloadDelegate ?: delegate).download(requests) { result ->
				synchronized(lock) {
					for ((id, path) in result.downloaded()) {
						recordManagerEntry(id, requests[id]?.hash(), path)
					}
					for (id in result.failed()) {
						packs.remove(id)
						appliedIds.remove(id)
						managerEntries.remove(id)
					}
				}
				consumer.accept(result)
			}
		}
	}

	private class RecordingFeedback(private val delegate: PackLoadFeedback) : PackLoadFeedback {

		override fun reportUpdate(id: UUID, update: PackLoadFeedback.Update) {
			delegate.reportUpdate(id, update)
		}

		override fun reportFinalResult(id: UUID, result: PackLoadFeedback.FinalResult) {
			delegate.reportFinalResult(id, result)
			synchronized(lock) {
				if (result == PackLoadFeedback.FinalResult.APPLIED) {
					if (id in fastPathIds) {
						appliedIds.add(id)
						return
					}
					// A reload re-reports packs it kept from earlier connections; only
					// ids recorded for the current push still belong to this bookkeeping.
					val record = packs[id]
					if (record == null && id !in managerEntries) {
						return
					}
					appliedIds.add(id)
					if (record?.hash != null && record.path != null) {
						activeManagerId = id
					}
				} else {
					appliedIds.remove(id)
					packs.remove(id)
					managerEntries.remove(id)
					if (activeManagerId == id) {
						activeManagerId = null
					}
				}
			}
		}
	}

	// ── test surface ─────────────────────────────────────────────────────────────────────

	/** True when the game reported the pack with this id as loaded (APPLIED). */
	@JvmStatic
	fun isAppliedForTesting(id: UUID): Boolean {
		synchronized(lock) {
			return id in appliedIds
		}
	}

	/**
	 * Drops the recorded file of the active pack so the next push sees a missing file.
	 * Windows keeps the loaded pack zip locked, so gametests cannot unlink it there.
	 */
	@JvmStatic
	fun forgetActiveFileForTesting() {
		synchronized(lock) {
			activeManagerId?.let { id -> packs[id]?.path = null }
		}
	}

	/** Wipes all bookkeeping; gametests start from a clean slate. */
	@JvmStatic
	fun resetForTesting() {
		synchronized(lock) {
			clearBookkeeping()
			pushedSinceConnectionStart = false
			downloadDelegate = null
		}
	}

	/** Number of server-pack reloads scheduled so far (deltas are what tests assert). */
	@JvmStatic
	fun reloadCountForTesting(): Long {
		synchronized(lock) {
			return reloadCount
		}
	}
}
