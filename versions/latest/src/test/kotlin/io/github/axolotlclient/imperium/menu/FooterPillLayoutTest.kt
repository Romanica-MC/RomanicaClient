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

package io.github.axolotlclient.imperium.menu

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Footer pill geometry: nine entries must stay inside the 135px sidebar at both the
 * compact (short window) and full (tall window) layouts, without overlapping each other.
 */
class FooterPillLayoutTest {

	private val sidebarWidth = 135
	private val pad = 15
	private val compactPill = 14
	private val compactGap = 2

	@Test
	fun compactNinePillsWrapIntoTwoRowsInsideSidebar() {
		val rects = FooterPillLayout.compactRects(9, 240, sidebarWidth, pad, compactPill, compactGap)
		assertEquals(9, rects.size)
		val rows = rects.map { it.y }.distinct().sorted()
		assertEquals(2, rows.size, "nine compact pills must wrap into two rows")
		assertEquals(6, rects.count { it.y == rows[0] })
		assertEquals(3, rects.count { it.y == rows[1] })
		assertEquals(30, FooterPillLayout.compactHeight(9, sidebarWidth, pad, compactPill, compactGap))
		for (r in rects) {
			assertTrue(r.x >= pad, "pill starts left of the sidebar padding: $r")
			assertTrue(r.x + r.w <= sidebarWidth - pad, "pill $r reaches past the sidebar padding")
			assertTrue(r.y >= 0 && r.y + r.h <= 240 - pad, "pill $r escapes the footer band")
		}
		assertNoOverlap(rects)
	}

	@Test
	fun compactPillsStayContainedAtShortScale3Window() {
		val rects = FooterPillLayout.compactRects(9, 160, sidebarWidth, pad, compactPill, compactGap)
		assertEquals(9, rects.size)
		for (r in rects) {
			assertTrue(r.x >= pad && r.x + r.w <= sidebarWidth - pad, "pill $r escapes the sidebar at height 160")
			assertTrue(r.y >= 0 && r.y + r.h <= 160 - pad, "pill $r escapes the window at height 160")
		}
		assertNoOverlap(rects)
	}

	@Test
	fun compactLayoutHandlesZeroAndThreeEntries() {
		assertTrue(FooterPillLayout.compactRects(0, 240, sidebarWidth, pad, compactPill, compactGap).isEmpty())
		assertEquals(0, FooterPillLayout.compactHeight(0, sidebarWidth, pad, compactPill, compactGap))
		val three = FooterPillLayout.compactRects(3, 240, sidebarWidth, pad, compactPill, compactGap)
		assertEquals(3, three.size)
		assertEquals(1, three.map { it.y }.distinct().size)
		assertEquals(14, FooterPillLayout.compactHeight(3, sidebarWidth, pad, compactPill, compactGap))
		for (r in three) {
			assertTrue(r.x >= pad && r.x + r.w <= sidebarWidth - pad, "pill $r escapes the sidebar")
		}
	}

	@Test
	fun fullLayoutStacksNinePillsInsideSidebar() {
		val pillW = sidebarWidth - pad * 2
		val rects = FooterPillLayout.fullRects(9, 540, pad, pillW, 16, 5)
		assertEquals(9, rects.size)
		assertEquals(184, FooterPillLayout.fullHeight(9, 16, 5))
		for (i in rects.indices) {
			val r = rects[i]
			assertEquals(pad, r.x)
			assertEquals(pillW, r.w)
			assertTrue(r.x >= 0 && r.x + r.w <= sidebarWidth, "full pill $r escapes the sidebar")
			assertTrue(r.y >= 0 && r.y + r.h <= 540 - pad, "full pill $r escapes the footer band")
			if (i > 0) assertTrue(rects[i - 1].y + rects[i - 1].h < r.y, "full pills $i-1 and $i overlap")
		}
		assertNoOverlap(rects)
	}

	@Test
	fun pillRectContainsOnlyItsOwnArea() {
		val r = FooterPillLayout.Rect(15, 100, 14, 14)
		assertTrue(r.contains(15, 100))
		assertTrue(r.contains(28, 113))
		assertFalse(r.contains(29, 113))
		assertFalse(r.contains(15, 114))
		assertEquals(22, r.centerX())
		assertEquals(107, r.centerY())
	}

	private fun assertNoOverlap(rects: List<FooterPillLayout.Rect>) {
		for (i in rects.indices) {
			for (j in i + 1 until rects.size) {
				val a = rects[i]
				val b = rects[j]
				val overlaps = a.x < b.x + b.w && b.x < a.x + a.w && a.y < b.y + b.h && b.y < a.y + a.h
				assertFalse(overlaps, "pills $a and $b overlap")
			}
		}
	}
}
