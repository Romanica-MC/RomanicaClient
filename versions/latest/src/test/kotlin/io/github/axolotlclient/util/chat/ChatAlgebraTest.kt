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

package io.github.axolotlclient.util.chat

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/** Issue #8 acceptance: chat algebra parser, including bad input, division by zero, huge numbers. */
class ChatAlgebraTest {

    @Test
    fun specExample() {
        assertEquals("14", ChatAlgebra.resultForChatInput("=2*(3+4)"))
        assertEquals(14.0, ChatAlgebra.evaluate("2*(3+4)"))
    }

    @Test
    fun precedenceAndAssociativity() {
        assertEquals(14.0, ChatAlgebra.evaluate("2+3*4"))
        assertEquals(20.0, ChatAlgebra.evaluate("(2+3)*4"))
        assertEquals(512.0, ChatAlgebra.evaluate("2^3^2")) // right-associative
        assertEquals(1.0, ChatAlgebra.evaluate("10%3"))
        assertEquals(-6.0, ChatAlgebra.evaluate("2*-3"))
        assertEquals(-5.0, ChatAlgebra.evaluate("-(2+3)"))
        assertEquals(5.0, ChatAlgebra.evaluate("--5"))
        assertEquals(2.5, ChatAlgebra.evaluate("10/4"))
    }

    @Test
    fun decimals() {
        assertEquals(0.75, ChatAlgebra.evaluate(".5+.25"))
        assertEquals("2.5", ChatAlgebra.resultForChatInput("=10/4"))
        assertEquals("0.333333", ChatAlgebra.resultForChatInput("=1/3"))
        assertEquals("0", ChatAlgebra.resultForChatInput("=-0"))
    }

    @Test
    fun spacesAreIgnored() {
        assertEquals(14.0, ChatAlgebra.evaluate(" 2 * ( 3 + 4 ) "))
        assertEquals("14", ChatAlgebra.resultForChatInput("  = 2*(3+4)  "))
    }

    @Test
    fun badInputIsNoResult() {
        assertNull(ChatAlgebra.evaluate(""))
        assertNull(ChatAlgebra.evaluate("   "))
        assertNull(ChatAlgebra.evaluate("2++"))
        assertNull(ChatAlgebra.evaluate("abc"))
        assertNull(ChatAlgebra.evaluate("2*(3+"))
        assertNull(ChatAlgebra.evaluate("()"))
        assertNull(ChatAlgebra.evaluate("2 3"))
        assertNull(ChatAlgebra.evaluate("2e3")) // no exponent notation in the chat grammar
        assertNull(ChatAlgebra.resultForChatInput("hello"))
        assertNull(ChatAlgebra.resultForChatInput("/2+2"))
        assertNull(ChatAlgebra.resultForChatInput("="))
    }

    @Test
    fun divisionByZeroIsNoResult() {
        assertNull(ChatAlgebra.evaluate("1/0"))
        assertNull(ChatAlgebra.evaluate("1%0"))
        assertNull(ChatAlgebra.evaluate("1/(2-2)"))
    }

    @Test
    fun hugeNumbersAreNoResult() {
        assertNull(ChatAlgebra.evaluate("9^9^9"))
        assertNull(ChatAlgebra.evaluate("9".repeat(100) + "+1"))
        assertNull(ChatAlgebra.evaluate("9".repeat(50)))
        assertEquals(1.0, ChatAlgebra.evaluate("0^0")) // 0^0 = 1 in Math.pow
    }

    @Test
    fun deepNestingIsBounded() {
        assertNull(ChatAlgebra.evaluate("(".repeat(50) + "1" + ")".repeat(50)))
        assertNull(ChatAlgebra.evaluate("-".repeat(50) + "1"))
        assertEquals(1.0, ChatAlgebra.evaluate("(".repeat(10) + "1" + ")".repeat(10)))
    }
}
