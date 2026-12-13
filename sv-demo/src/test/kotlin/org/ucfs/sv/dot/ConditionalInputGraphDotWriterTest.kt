package org.ucfs.sv.dot

import org.ucfs.sv.graph.ConditionalGraphBuilder
import org.ucfs.sv.preprocess.DirectiveAstBuilder
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertFalse

class ConditionalInputGraphDotWriterTest {
    private fun graph() = ConditionalGraphBuilder().build(
        DirectiveAstBuilder().build(
            """
            `ifdef A
            logic
            `else
            wire
            `endif
            """.trimIndent()
        )
    )

    @Test
    fun `hides condition formulas by default`() {
        val dot = ConditionalInputGraphDotWriter().render(graph(), "test graph")

        assertContains(dot, "logic")
        assertContains(dot, "wire")
        assertContains(dot, "ε")
        assertContains(dot, "start")
        assertContains(dot, "final")
        assertFalse(dot.contains("[A]"))
        assertFalse(dot.contains("[!A]"))
    }

    @Test
    fun `shows condition formulas when requested`() {
        val dot = ConditionalInputGraphDotWriter().render(graph(), "test graph", showConditions = true)

        assertContains(dot, "[A]")
        assertContains(dot, "[!A]")
    }
}
