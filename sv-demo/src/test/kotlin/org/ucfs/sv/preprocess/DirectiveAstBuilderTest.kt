package org.ucfs.sv.preprocess

import org.ucfs.sv.condition.ConditionFactory
import org.ucfs.sv.condition.evaluate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class DirectiveAstBuilderTest {
    private val builder = DirectiveAstBuilder()

    private fun activeTokens(source: String, config: Map<String, Boolean>): List<String> =
        builder.build(source).tokens()
            .filter { it.guard.evaluate(config) }
            .map { it.token.text }

    @Test
    fun `selects ifdef and else branches`() {
        val source = """
            `ifdef A
            one
            `else
            two
            `endif
            always
        """.trimIndent()

        assertEquals(listOf("one", "always"), activeTokens(source, mapOf("A" to true)))
        assertEquals(listOf("two", "always"), activeTokens(source, mapOf("A" to false)))
    }

    @Test
    fun `selects nested ifndef branches`() {
        val source = """
            `ifndef A
            x
            `ifndef B
            y
            `else
            z
            `endif
            `endif
        """.trimIndent()

        assertEquals(listOf("x", "y"), activeTokens(source, mapOf("A" to false, "B" to false)))
        assertEquals(listOf("x", "z"), activeTokens(source, mapOf("A" to false, "B" to true)))
        assertEquals(emptyList(), activeTokens(source, mapOf("A" to true, "B" to false)))
    }

    @Test
    fun `elsif chains negate previous selectors`() {
        val source = """
            `ifdef A
            a
            `elsif B
            b
            `elsif C
            c
            `else
            d
            `endif
        """.trimIndent()

        assertEquals(listOf("a"), activeTokens(source, mapOf("A" to true, "B" to true, "C" to true)))
        assertEquals(listOf("b"), activeTokens(source, mapOf("A" to false, "B" to true, "C" to true)))
        assertEquals(listOf("c"), activeTokens(source, mapOf("A" to false, "B" to false, "C" to true)))
        assertEquals(listOf("d"), activeTokens(source, mapOf("A" to false, "B" to false, "C" to false)))
    }

    @Test
    fun `conditionals without else have an implicit empty branch`() {
        val source = """
            `ifdef A
            a
            `endif
            after
        """.trimIndent()

        assertEquals(listOf("a", "after"), activeTokens(source, mapOf("A" to true)))
        assertEquals(listOf("after"), activeTokens(source, mapOf("A" to false)))
    }

    @Test
    fun `define inside conditional makes macro defined only on that path`() {
        val source = """
            `ifdef OVR
            `define BUS
            `endif
            `ifdef BUS
            defined_branch
            `endif
            after
        """.trimIndent()

        assertEquals(
            listOf("defined_branch", "after"),
            activeTokens(source, mapOf("OVR" to true, "BUS" to false)),
        )
        assertEquals(
            listOf("defined_branch", "after"),
            activeTokens(source, mapOf("OVR" to false, "BUS" to true)),
        )
        assertEquals(
            listOf("after"),
            activeTokens(source, mapOf("OVR" to false, "BUS" to false)),
        )
    }

    @Test
    fun `undef resets a previously conditionally defined macro`() {
        val source = """
            `ifdef OVR
            `define BUS
            `else
            `ifndef BUS
            `define BUS
            `endif
            `endif
            `undef BUS
            `ifndef BUS
            fallback
            `endif
        """.trimIndent()

        assertTrue(
            activeTokens(source, mapOf("OVR" to true, "BUS" to true)) == listOf("fallback")
        )
        assertTrue(
            activeTokens(source, mapOf("OVR" to false, "BUS" to true)) == listOf("fallback")
        )
        assertTrue(
            activeTokens(source, mapOf("OVR" to false, "BUS" to false)) == listOf("fallback")
        )
    }

    @Test
    fun `include guard skips the body when guard macro is defined`() {
        val source = """
            `ifndef PKG
            `define PKG
            body
            `endif
        """.trimIndent()

        assertEquals(listOf("body"), activeTokens(source, mapOf("PKG" to false)))
        assertEquals(emptyList(), activeTokens(source, mapOf("PKG" to true)))
    }

    @Test
    fun `merged macro conditions simplify during construction`() {
        val source = """
            `undef X
            `ifdef SYNC_RESET
            `ifdef NO_RESET
            `define X
            `endif
            `else
            `ifdef NO_RESET
            `define X
            `endif
            `endif
            `ifdef X
            token
            `endif
        """.trimIndent()

        val guard = builder.build(source).tokens().single { it.token.text == "token" }.guard
        val factory = ConditionFactory()

        assertEquals(factory.variable("NO_RESET"), guard)
    }

    @Test
    fun `reports malformed directives`() {
        assertFailsWith<IllegalStateException> { builder.build("`elsif A") }
        assertFailsWith<IllegalStateException> { builder.build("`ifdef A x") }
        assertFailsWith<IllegalStateException> {
            builder.build(
                """
                `ifdef A
                `else
                `else
                `endif
                """.trimIndent()
            )
        }
    }
}
