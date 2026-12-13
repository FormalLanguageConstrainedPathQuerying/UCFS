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
        val selection = selectTree(root, config) ?: return null
        val result = ArrayList<String>()

        fun visit(node: SelectedSppfNode) {
            node.tokenText?.let(result::add)
            node.children.forEach(::visit)
        }

        visit(selection)
        return result
    }

    fun selectTree(root: RangeSppfNode<Int>, config: Map<String, Boolean>): SelectedSppfNode? {
        if (!annotator.guardOf(root).evaluate(config)) return null

        return when (val type = root.type) {
            is TerminalType<*> -> {
                val range = root.inputRange ?: return null
                val text = guardIndex.tokenEdge(range.from, range.to)?.token?.text
                    ?: type.terminal.toString()
                SelectedSppfNode(root, emptyList(), text)
            }

            is InputEpsilonType, is EpsilonNonterminalType, is EmptyType ->
                SelectedSppfNode(root, emptyList())

            is IntermediateType<*>, is NonterminalType -> {
                val children = ArrayList<SelectedSppfNode>(root.children.size)
                for (child in root.children) {
                    children.add(selectTree(child, config) ?: return null)
                }
                SelectedSppfNode(root, children)
            }

            else -> {
                if (type !== Range) return SelectedSppfNode(root, emptyList())
                val child = root.children.asSequence()
                    .mapNotNull { selectTree(it, config) }
                    .firstOrNull()
                    ?: return null
                SelectedSppfNode(root, listOf(child))
            }
        }
    }
}
