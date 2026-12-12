package org.ucfs.sv.sppf

import org.ucfs.sppf.node.EmptyType
import org.ucfs.sppf.node.EpsilonNonterminalType
import org.ucfs.sppf.node.InputEpsilonType
import org.ucfs.sppf.node.IntermediateType
import org.ucfs.sppf.node.NonterminalType
import org.ucfs.sppf.node.Range
import org.ucfs.sppf.node.RangeSppfNode
import org.ucfs.sppf.node.TerminalType
import org.ucfs.sv.condition.evaluate
import org.ucfs.sv.graph.GuardIndex

class SppfExtractor(
    private val annotator: SppfGuardAnnotator,
    private val guardIndex: GuardIndex,
) {
    fun extract(root: RangeSppfNode<Int>, config: Map<String, Boolean>): List<String>? {
        if (!annotator.guardOf(root).evaluate(config)) return null

        val result = ArrayList<String>()
        fun visit(node: RangeSppfNode<Int>): Boolean {
            return when (val type = node.type) {
                is TerminalType<*> -> {
                    val range = node.inputRange ?: return false
                    val text = guardIndex.tokenEdge(range.from, range.to)?.token?.text
                        ?: type.terminal.toString()
                    result.add(text)
                    true
                }

                is InputEpsilonType, is EpsilonNonterminalType, is EmptyType -> true

                is IntermediateType<*>, is NonterminalType -> node.children.all(::visit)

                else -> {
                    if (type !== Range) return true
                    val child = node.children.firstOrNull { annotator.guardOf(it).evaluate(config) }
                        ?: return false
                    visit(child)
                }
            }
        }

        return if (visit(root)) result else null
    }
}
