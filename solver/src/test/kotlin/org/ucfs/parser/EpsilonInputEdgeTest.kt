package org.ucfs.parser

import org.junit.jupiter.api.Test
import org.ucfs.grammar.combinator.Grammar
import org.ucfs.grammar.combinator.extension.StringExtension.times
import org.ucfs.grammar.combinator.regexp.Nt
import org.ucfs.input.ILabel
import org.ucfs.input.InputGraph
import org.ucfs.rsm.symbol.ITerminal
import org.ucfs.rsm.symbol.Term
import org.ucfs.sppf.node.InputEpsilonType
import org.ucfs.sppf.node.RangeSppfNode
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class EpsilonInputEdgeTest {
    private class ABGrammar : Grammar() {
        val S by Nt("a" * "b").asStart()
    }

    private data class TestLabel(override val terminal: ITerminal?) : ILabel

    private fun graph(edges: List<Triple<Int, String?, Int>>): InputGraph<Int, TestLabel> {
        val graph = InputGraph<Int, TestLabel>()
        val vertices = edges.flatMap { listOf(it.first, it.third) }.toSet()
        vertices.forEach { graph.addVertex(it) }
        graph.addStartVertex(0)
        edges.forEach { (from, terminal, to) ->
            graph.addEdge(from, TestLabel(terminal?.let(::Term)), to)
        }
        return graph
    }

    private fun collect(node: RangeSppfNode<Int>): List<RangeSppfNode<Int>> =
        listOf(node) + node.children.flatMap(::collect)

    @Test
    fun `still parses a plain terminal graph`() {
        val result = Gll.gll(ABGrammar().rsm, graph(listOf(Triple(0, "a", 1), Triple(1, "b", 2)))).parse()

        assertTrue(result.isNotEmpty())
        assertTrue(result.all { node ->
            val range = node.inputRange
            range != null && range.from == 0 && range.to == 2
        })
    }

    @Test
    fun `parses across an epsilon input edge`() {
        val result = Gll.gll(
            ABGrammar().rsm,
            graph(listOf(Triple(0, "a", 1), Triple(1, null, 2), Triple(2, "b", 3))),
        ).parse()

        assertTrue(result.isNotEmpty())
        assertTrue(result.all { node ->
            val range = node.inputRange
            range != null && range.from == 0 && range.to == 3
        })
        assertTrue(result.flatMap(::collect).any { it.type is InputEpsilonType })
    }

    @Test
    fun `epsilon input edges preserve the rsm state`() {
        val result = Gll.gll(
            ABGrammar().rsm,
            graph(listOf(Triple(0, "a", 1), Triple(1, null, 2), Triple(2, "b", 3))),
        ).parse()

        val epsilon = result.flatMap(::collect).single { it.type is InputEpsilonType }
        assertEquals(epsilon.rsmRange?.from, epsilon.rsmRange?.to)
    }
}
