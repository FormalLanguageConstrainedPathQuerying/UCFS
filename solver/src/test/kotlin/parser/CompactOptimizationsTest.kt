package parser

import org.junit.jupiter.api.Test
import org.ucfs.input.Edge
import org.ucfs.input.InputGraph
import org.ucfs.input.TerminalInputLabel
import org.ucfs.parser.Gll
import org.ucfs.rsm.RsmState
import org.ucfs.rsm.symbol.ITerminal
import org.ucfs.rsm.symbol.Nonterminal
import org.ucfs.rsm.symbol.Term
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CompactOptimizationsTest {
    @Test
    fun statesWithoutTerminalTransitionsDoNotReadGraphEdges() {
        val epsilon = start("epsilon", isFinal = true)
        val graph = CountingGraph()
        graph.addStartVertex(0)

        assertEquals(setOf(0 to 0), parse(epsilon, graph))
        assertEquals(0, graph.reads.values.sum())
    }

    @Test
    fun deadReturnLookaheadIsSharedByFreshAndLateCallers() {
        val a = Term("a")
        val b = Term("b")
        val callee = start("A", isFinal = true)
        val caller = start("S")
        val afterInput = RsmState(caller.nonterminal)
        val afterCall = RsmState(caller.nonterminal)
        caller.addEdge(a, afterInput)
        afterInput.addEdge(callee.nonterminal, afterCall)
        afterCall.addEdge(b, RsmState(caller.nonterminal, isFinal = true))

        val graph = CountingGraph()
        for (root in 0..1) {
            graph.addStartVertex(root)
            graph.addEdge(root, TerminalInputLabel(a), 2)
        }

        assertEquals(emptySet(), parse(caller, graph))
        assertEquals(1, graph.reads[2], "both callers share the failed lookahead at the same endpoint")
        graph.addEdge(2, TerminalInputLabel(b), 3)
        assertEquals(setOf(0 to 3, 1 to 3), parse(caller, graph))
    }

    @Test
    fun terminalLookupDoesNotCompareAgainstUnrelatedLabels() {
        val comparisons = Comparisons()
        val entry = start("S")
        val accepted = RsmState(entry.nonterminal, isFinal = true)
        val duplicate = RsmState(entry.nonterminal)
        repeat(64) { entry.addEdge(CountedTerminal(it, comparisons), accepted) }
        entry.addEdge(CountedTerminal(63, comparisons), duplicate)
        val graph = CountingGraph()
        graph.addStartVertex(0)
        graph.addEdge(0, TerminalInputLabel(CountedTerminal(63, comparisons)), 1)

        assertEquals(setOf(0 to 1), parse(entry, graph))
        assertTrue(comparisons.count <= 2, "terminal lookup made ${comparisons.count} equality comparisons")
    }

    private fun start(name: String, isFinal: Boolean = false): RsmState {
        val nt = Nonterminal(name)
        return RsmState(nt, isStart = true, isFinal = isFinal).also { nt.startState = it }
    }

    private fun parse(entry: RsmState, graph: CountingGraph): Set<Pair<Int, Int>> {
        val root = start("root")
        root.addEdge(entry.nonterminal, RsmState(root.nonterminal, isFinal = true))
        return Gll.gll(root, graph, reachabilityOnly = true).parse()
            .map { it.inputRange!!.from to it.inputRange!!.to }.toSet()
    }

    private class CountingGraph : InputGraph<Int, TerminalInputLabel>() {
        val reads = mutableMapOf<Int, Int>()
        override fun getEdges(from: Int): MutableList<Edge<Int, TerminalInputLabel>> {
            reads[from] = (reads[from] ?: 0) + 1
            return super.getEdges(from)
        }
    }

    private class Comparisons(var count: Int = 0)

    private class CountedTerminal(val id: Int, val comparisons: Comparisons) : ITerminal {
        override fun getComparator(): Comparator<ITerminal> = compareBy { (it as CountedTerminal).id }
        override fun hashCode(): Int = id
        override fun equals(other: Any?): Boolean {
            comparisons.count++
            return other is CountedTerminal && id == other.id
        }
    }
}
