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

package io.github.axolotlclient;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import com.google.common.hash.HashCode;
import com.google.common.hash.Hashing;
import io.github.axolotlclient.mixin.DownloadedPackSourceAccessor;
import io.github.axolotlclient.util.ServerPackSkip;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.server.PackDownloader;
import net.minecraft.server.packs.DownloadQueue;

/**
 * The same-hash server pack skip (issue #125): driving the client's real
 * {@code DownloadedPackSource}/{@code ServerPackManager} with a fake network layer, it pins
 * that an identical re-push is answered without a reload (SHA-1 re-hashed from the real
 * file on disk), while a changed, missing, corrupt or hash-less pack and a server switch
 * all fall back to the normal vanilla download-and-reload behaviour.
 *
 * <p>The network is faked (like ClientAuthGameTest), everything above it - the manager
 * state machine, the pack files, the hash verification, the reload scheduling - is the
 * real thing. The measured join-time win is owner-PC verification (issue #125).</p>
 */
public class ServerPackSkipGameTest implements FabricClientGameTest {

	/** Generous: a full (small) resource reload must finish well inside this on any runner. */
	private static final int RELOAD_TIMEOUT_TICKS = 20 * 30;

	/** Longer than a reload would ever need to show up in the counter. */
	private static final int NO_RELOAD_WINDOW_TICKS = 20 * 5;

	private static final UUID ID_A = UUID.fromString("10000000-0000-0000-0000-000000000001");
	private static final UUID ID_A2 = UUID.fromString("10000000-0000-0000-0000-000000000002");
	private static final UUID ID_B = UUID.fromString("20000000-0000-0000-0000-000000000001");
	private static final UUID ID_NO_HASH = UUID.fromString("30000000-0000-0000-0000-000000000001");
	private static final UUID ID_CORRUPT = UUID.fromString("40000000-0000-0000-0000-000000000001");
	private static final UUID ID_MISSING = UUID.fromString("50000000-0000-0000-0000-000000000001");
	private static final UUID ID_C = UUID.fromString("60000000-0000-0000-0000-000000000001");

	private FakeDownloader fake;
	private Path packA;
	private Path packB;
	private Path packC;

	@Override
	public void runTest(ClientGameTestContext context) {
		GametestBookkeeping.executed(getClass().getSimpleName());

		try {
			packA = writePack("a");
			packB = writePack("b");
			packC = writePack("c");
		} catch (IOException e) {
			throw new RuntimeException("ServerPackSkipGameTest: could not create the test pack files", e);
		}
		fake = new FakeDownloader();

		context.runOnClient(mc -> ServerPackSkip.resetForTesting());
		try {
			firstJoinDownloadsAndReloads(context);
			sameHashSkipsReload(context);
			changedHashReloadsAndReplaces(context);
			noHashFallsBack(context);
			corruptFileFallsBack(context);
			missingFileFallsBack(context);
			disconnectKeepsPackLoaded(context);
			serverSwitchReplacesKeptPack(context);
			packlessJoinRemovesKeptPack(context);
		} finally {
			// Leave the client's pack manager empty for whatever test runs after us.
			teardown(context);
		}
	}

	// ── the scenarios ────────────────────────────────────────────────────────────────────

	private void firstJoinDownloadsAndReloads(ClientGameTestContext context) {
		long before = reloadCount(context);

		beginConnection(context);
		fake.responses.put(ID_A, packA);
		push(context, ID_A, packA, sha1(packA));

		waitUntil(context, mc -> ServerPackSkip.isAppliedForTesting(ID_A), "the first push must load the pack");
		check(reloadCount(context) > before, "the first push of a pack must schedule a reload");
		check(fake.requests.containsKey(ID_A), "the first push of a pack must be downloaded");
	}

	private void sameHashSkipsReload(ClientGameTestContext context) {
		long before = reloadCount(context);

		beginConnection(context);
		push(context, ID_A2, packA, sha1(packA));

		check(ServerPackSkip.isAppliedForTesting(ID_A2),
			"a same-hash re-push must be reported as loaded (APPLIED)");
		context.waitTicks(NO_RELOAD_WINDOW_TICKS);
		check(reloadCount(context) == before, "a same-hash re-push must not schedule a reload");
		check(!fake.requests.containsKey(ID_A2), "a same-hash re-push must not download");
	}

	private void changedHashReloadsAndReplaces(ClientGameTestContext context) {
		long before = reloadCount(context);

		beginConnection(context);
		fake.responses.put(ID_B, packB);
		push(context, ID_B, packB, sha1(packB));

		waitUntil(context, mc -> ServerPackSkip.isAppliedForTesting(ID_B), "a changed pack must load");
		check(reloadCount(context) > before, "a push with a changed hash must schedule a reload");
		waitUntil(context, mc -> !ServerPackSkip.isAppliedForTesting(ID_A),
			"loading a different pack must retire the previous server's pack");
	}

	private void noHashFallsBack(ClientGameTestContext context) {
		long before = reloadCount(context);

		beginConnection(context);
		fake.responses.put(ID_NO_HASH, packB);
		push(context, ID_NO_HASH, packB, null);

		waitUntil(context, mc -> ServerPackSkip.isAppliedForTesting(ID_NO_HASH),
			"a pack without a hash must load through the normal path");
		check(reloadCount(context) > before, "a push without a hash must schedule a reload (no skip without proof)");
		check(fake.requests.containsKey(ID_NO_HASH), "a push without a hash must be downloaded");
	}

	private void corruptFileFallsBack(ClientGameTestContext context) {
		HashCode originalHash = sha1(packB);

		long before = reloadCount(context);
		beginConnection(context);
		fake.responses.put(ID_CORRUPT, packB);
		// The push must see the corrupted file (fast path declines); the reload afterwards
		// reads the restored one. One client task, so no manager tick can interleave.
		context.runOnClient(mc -> {
			try {
				Files.writeString(packB, "corrupted: not a zip anymore");
				((DownloadedPackSourceAccessor) mc.getDownloadedPackSource()).axolotlclient$getManager()
					.pushPack(ID_CORRUPT, packB.toUri().toURL(), originalHash);
				writePack(packB, "b"); // the server's copy is intact; the download restores the file
			} catch (IOException e) {
				throw new RuntimeException("ServerPackSkipGameTest: could not corrupt the cached pack file", e);
			}
		});

		waitUntil(context, mc -> ServerPackSkip.isAppliedForTesting(ID_CORRUPT),
			"a push whose cached file changed on disk must load through the normal path");
		check(reloadCount(context) > before, "a push whose cached file changed on disk must schedule a reload");
		check(fake.requests.containsKey(ID_CORRUPT), "a push whose cached file changed on disk must be re-downloaded");
	}

	private void missingFileFallsBack(ClientGameTestContext context) {
		HashCode hash = sha1(packB);

		long before = reloadCount(context);
		beginConnection(context);
		fake.responses.put(ID_MISSING, packB);
		// The push must see the file gone (fast path declines); the reload afterwards reads
		// the re-created one. One client task, so no manager tick can interleave.
		context.runOnClient(mc -> {
			try {
				// Windows keeps the loaded pack zip open, so emulate the deleted file
				// through the bookkeeping seam instead of unlinking the path.
				ServerPackSkip.forgetActiveFileForTesting();
				((DownloadedPackSourceAccessor) mc.getDownloadedPackSource()).axolotlclient$getManager()
					.pushPack(ID_MISSING, packB.toUri().toURL(), hash);
				writePack(packB, "b");
			} catch (IOException e) {
				throw new RuntimeException("ServerPackSkipGameTest: could not push the missing pack", e);
			}
		});

		waitUntil(context, mc -> ServerPackSkip.isAppliedForTesting(ID_MISSING),
			"a push whose cached file was deleted must load through the normal path");
		check(reloadCount(context) > before, "a push whose cached file was deleted must schedule a reload");
		check(fake.requests.containsKey(ID_MISSING), "a push whose cached file was deleted must be re-downloaded");
	}

	private void disconnectKeepsPackLoaded(ClientGameTestContext context) {
		long before = reloadCount(context);

		context.runOnClient(mc -> mc.getDownloadedPackSource().cleanupAfterDisconnect());
		context.waitTicks(NO_RELOAD_WINDOW_TICKS);

		check(reloadCount(context) == before,
			"disconnecting with a verified server pack must not schedule an unload reload");
		check(ServerPackSkip.isAppliedForTesting(ID_MISSING),
			"disconnecting with a verified server pack must keep the pack applied");
	}

	private void serverSwitchReplacesKeptPack(ClientGameTestContext context) {
		long before = reloadCount(context);

		beginConnection(context); // another server is joined
		fake.responses.put(ID_C, packC);
		push(context, ID_C, packC, sha1(packC));

		waitUntil(context, mc -> ServerPackSkip.isAppliedForTesting(ID_C), "the new server's pack must load");
		check(reloadCount(context) > before, "a server switch with a different pack must schedule a reload");
		waitUntil(context, mc -> !ServerPackSkip.isAppliedForTesting(ID_MISSING),
			"a server switch with a different pack must retire the previous server's pack");
	}

	private void packlessJoinRemovesKeptPack(ClientGameTestContext context) {
		context.runOnClient(mc -> mc.getDownloadedPackSource().cleanupAfterDisconnect());
		check(ServerPackSkip.isAppliedForTesting(ID_C),
			"the disconnect in front of a packless join must keep the pack applied");

		long before = reloadCount(context);
		beginConnection(context); // a connection that never pushes a pack
		context.runOnClient(mc -> ServerPackSkip.onPlayConnectionJoined());
		context.waitTicks(NO_RELOAD_WINDOW_TICKS);

		check(reloadCount(context) > before,
			"joining a server that pushes no pack must remove the pack kept from the previous one");
		check(!ServerPackSkip.isAppliedForTesting(ID_C),
			"joining a server that pushes no pack must unload the kept pack");
	}

	private void teardown(ClientGameTestContext context) {
		context.runOnClient(mc -> {
			ServerPackSkip.resetForTesting();
			// Bookkeeping is gone, so retention can no longer cancel this vanilla teardown.
			mc.getDownloadedPackSource().cleanupAfterDisconnect();
		});
		context.waitTicks(NO_RELOAD_WINDOW_TICKS);
	}

	// ── helpers ──────────────────────────────────────────────────────────────────────────

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError("ServerPackSkipGameTest: " + message);
		}
	}

	/** Waits for a condition, failing with a message when it never arrives. */
	private static void waitUntil(ClientGameTestContext context, java.util.function.Predicate<Minecraft> condition, String message) {
		try {
			context.waitFor(condition, RELOAD_TIMEOUT_TICKS);
		} catch (AssertionError e) {
			throw new AssertionError("ServerPackSkipGameTest: " + message + " (" + e.getMessage() + ")");
		}
	}

	private static long reloadCount(ClientGameTestContext context) {
		return context.computeOnClient(mc -> ServerPackSkip.reloadCountForTesting());
	}

	/** Starts a fresh connection against the fake network, with server packs allowed. */
	private void beginConnection(ClientGameTestContext context) {
		context.runOnClient(mc -> {
			DownloadedPackSourceAccessor source = (DownloadedPackSourceAccessor) mc.getDownloadedPackSource();
			ServerPackSkip.onConnectionConfigured(source);
			ServerPackSkip.downloadDelegate = fake;
			source.axolotlclient$getManager().allowServerPacks();
		});
	}

	private static void push(ClientGameTestContext context, UUID id, Path pack, HashCode hash) {
		context.runOnClient(mc -> {
			try {
				((DownloadedPackSourceAccessor) mc.getDownloadedPackSource()).axolotlclient$getManager()
					.pushPack(id, pack.toUri().toURL(), hash);
			} catch (java.net.MalformedURLException e) {
				throw new RuntimeException("ServerPackSkipGameTest: could not build the pack url", e);
			}
		});
	}

	/** Writes a minimal valid resource pack with the given marker into its description. */
	private static Path writePack(String marker) throws IOException {
		Path zip = Files.createTempFile("romanica-pack-" + marker, ".zip");
		writePack(zip, marker);
		return zip;
	}

	private static void writePack(Path zip, String marker) throws IOException {
		try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(zip))) {
			out.putNextEntry(new ZipEntry("pack.mcmeta"));
			out.write(("{\"pack\":{\"description\":\"" + marker + "\","
				+ "\"pack_format\":99,\"supported_formats\":{\"min_inclusive\":1,\"max_inclusive\":999}}}")
				.getBytes(StandardCharsets.UTF_8));
		}
	}

	private static HashCode sha1(Path file) {
		try {
			return com.google.common.io.Files.asByteSource(file.toFile()).hash(Hashing.sha1());
		} catch (IOException e) {
			throw new java.io.UncheckedIOException("ServerPackSkipGameTest: could not hash the pack file", e);
		}
	}

	/**
	 * Stands in for the network: records every download request and answers each batch from
	 * the {@code responses} map, on the main thread like vanilla's real downloader.
	 */
	private static final class FakeDownloader implements PackDownloader {

		final Map<UUID, DownloadQueue.DownloadRequest> requests = new ConcurrentHashMap<>();
		final Map<UUID, Path> responses = new ConcurrentHashMap<>();

		@Override
		public void download(Map<UUID, DownloadQueue.DownloadRequest> batch, Consumer<DownloadQueue.BatchResult> consumer) {
			requests.putAll(batch);
			Map<UUID, Path> downloaded = new HashMap<>();
			Set<UUID> failed = new HashSet<>();
			for (UUID id : batch.keySet()) {
				Path response = responses.get(id);
				if (response != null) {
					downloaded.put(id, response);
				} else {
					failed.add(id);
				}
			}
			DownloadQueue.BatchResult result = new DownloadQueue.BatchResult(downloaded, failed);
			Minecraft.getInstance().execute(() -> consumer.accept(result));
		}
	}
}
