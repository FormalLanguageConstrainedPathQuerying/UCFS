package org.ucfs.sv.sppf

import org.ucfs.sppf.node.EmptyType
import org.ucfs.sppf.node.EpsilonNonterminalType
import org.ucfs.sppf.node.InputEpsilonType
import org.ucfs.sppf.node.IntermediateType
import org.ucfs.sppf.node.NonterminalType
import org.ucfs.sppf.node.Range
import org.ucfs.sppf.node.RangeSppfNode
import org.ucfs.sppf.node.TerminalType
import org.ucfs.sv.condition.Cond
import org.ucfs.sv.condition.ConditionFactory
import org.ucfs.sv.graph.GuardIndex
import java.util.IdentityHashMap

class SppfGuardAnnotator(
    private val guardIndex: GuardIndex,
    private val factory: ConditionFactory = ConditionFactory(),
) {
    private val guards = IdentityHashMap<RangeSppfNode<Int>, Cond>()

    fun annotate(roots: Iterable<RangeSppfNode<Int>>) {
        roots.forEach(::guardOf)
    }

    fun guardOf(node: RangeSppfNode<Int>): Cond {
        guards[node]?.let { return it }
        val guard = when (val type = node.type) {
            is TerminalType<*> -> {
                val range = node.inputRange
                if (range == null) Cond.True else guardIndex.tokenEdge(range.from, range.to)?.guard ?: Cond.True
            }

            is InputEpsilonType -> {
                val range = node.inputRange
                if (range == null) Cond.True else guardIndex.epsilonGuard(range.from, range.to) ?: Cond.True
            }

            is IntermediateType<*>, is NonterminalType -> factory.andAll(node.children.map(::guardOf))
            is EpsilonNonterminalType, is EmptyType -> Cond.True
            else -> if (type === Range) factory.orAll(node.children.map(::guardOf)) else Cond.True
        }
        guards[node] = guard
        return guard
    }

    fun guardOfAll(roots: Iterable<RangeSppfNode<Int>>): Cond =
        factory.orAll(roots.map(::guardOf))
}
