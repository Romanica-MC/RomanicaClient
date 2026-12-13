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

import java.util.Locale
import kotlin.math.abs
import kotlin.math.pow

/**
 * Chat algebra (issue #8): if the chat box holds a maths expression (`=2*(3+4)`), the result
 * shows as a hint and Tab inserts it. The expression is never sent. Hand-written recursive
 * descent parser — never a script engine — with hard limits so bad input, division by zero
 * and huge numbers all resolve to "no result" instead of hanging or crashing the client.
 */
object ChatAlgebra {
    private const val MAX_LENGTH = 100
    private const val MAX_DEPTH = 32

    /** Formatted result for a chat-box input, or null when it is not a valid `=expr`. */
    @JvmStatic
    fun resultForChatInput(input: String): String? {
        val trimmed = input.trim()
        if (!trimmed.startsWith("=")) {
            return null
        }
        val value = evaluate(trimmed.substring(1)) ?: return null
        return formatResult(value)
    }

    /** Hint text for the chat box (`"= 14"`), or null when there is nothing to hint. */
    @JvmStatic
    fun hintForChatInput(input: String): String? = resultForChatInput(input)?.let { "= $it" }

    /** Evaluates a bare arithmetic expression; null on any invalid or non-finite result. */
    @JvmStatic
    fun evaluate(expression: String): Double? {
        if (expression.length > MAX_LENGTH) {
            return null
        }
        val parser = Parser(expression)
        val value = parser.parseExpression(0) ?: return null
        if (!parser.atEndAfterSpaces()) {
            return null
        }
        return value.takeIf { it.isFinite() }
    }

    @JvmStatic
    fun formatResult(value: Double): String {
        if (value == 0.0) {
            return "0"
        }
        if (abs(value) < 1e15 && value == Math.floor(value)) {
            return value.toLong().toString()
        }
        val formatted = String.format(Locale.ROOT, "%.6f", value).trimEnd('0').trimEnd('.')
        return if (formatted == "-0" || formatted.isEmpty()) "0" else formatted
    }

    private class Parser(private val input: String) {
        private var pos = 0

        fun atEndAfterSpaces(): Boolean {
            skipSpaces()
            return pos >= input.length
        }

        fun parseExpression(depth: Int): Double? {
            var value = parseTerm(depth) ?: return null
            while (true) {
                skipSpaces()
                val op = peek() ?: return value
                if (op != '+' && op != '-') {
                    return value
                }
                pos++
                val rhs = parseTerm(depth) ?: return null
                value = finite(if (op == '+') value + rhs else value - rhs) ?: return null
            }
        }

        private fun parseTerm(depth: Int): Double? {
            var value = parseFactor(depth) ?: return null
            while (true) {
                skipSpaces()
                val op = peek() ?: return value
                if (op != '*' && op != '/' && op != '%') {
                    return value
                }
                pos++
                val rhs = parseFactor(depth) ?: return null
                value = when (op) {
                    '*' -> finite(value * rhs) ?: return null
                    '/' -> finite(if (rhs == 0.0) return null else value / rhs) ?: return null
                    else -> finite(if (rhs == 0.0) return null else value % rhs) ?: return null
                }
            }
        }

        private fun parseFactor(depth: Int): Double? {
            if (depth > MAX_DEPTH) {
                return null
            }
            val base = parseUnary(depth) ?: return null
            skipSpaces()
            if (peek() != '^') {
                return base
            }
            pos++
            val exponent = parseFactor(depth + 1) ?: return null
            return finite(base.pow(exponent))
        }

        private fun parseUnary(depth: Int): Double? {
            skipSpaces()
            return when (peek()) {
                '-' -> {
                    pos++
                    parseUnary(depth + 1)?.let { finite(-it) }
                }

                '+' -> {
                    pos++
                    parseUnary(depth + 1)
                }

                else -> parsePrimary(depth)
            }
        }

        private fun parsePrimary(depth: Int): Double? {
            if (depth > MAX_DEPTH) {
                return null
            }
            skipSpaces()
            if (peek() == '(') {
                pos++
                val value = parseExpression(depth + 1) ?: return null
                skipSpaces()
                if (peek() != ')') {
                    return null
                }
                pos++
                return value
            }
            return parseNumber()
        }

        private fun parseNumber(): Double? {
            skipSpaces()
            val start = pos
            var sawDigit = false
            var sawDot = false
            while (pos < input.length) {
                val c = input[pos]
                if (c.isDigit()) {
                    sawDigit = true
                    pos++
                } else if (c == '.' && !sawDot) {
                    sawDot = true
                    pos++
                } else {
                    break
                }
            }
            if (!sawDigit) {
                return null
            }
            // Bound the magnitude of a literal before parsing so "99999...9" (100 digits)
            // becomes "no result" rather than Infinity leaking through.
            val text = input.substring(start, pos)
            if (text.count { it.isDigit() } > 15) {
                return null
            }
            val value = text.toDoubleOrNull() ?: return null
            return finite(value)
        }

        private fun peek(): Char? = input.getOrNull(pos)

        private fun skipSpaces() {
            while (pos < input.length && input[pos] == ' ') {
                pos++
            }
        }

        private fun finite(value: Double): Double? = value.takeIf { it.isFinite() }
    }
}
