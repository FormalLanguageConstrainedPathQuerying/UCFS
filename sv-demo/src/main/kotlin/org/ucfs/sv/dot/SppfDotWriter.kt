package org.ucfs.sv.dot

import org.ucfs.sppf.node.EmptyType
import org.ucfs.sppf.node.EpsilonNonterminalType
import org.ucfs.sppf.node.InputEpsilonType
import org.ucfs.sppf.node.IntermediateType
import org.ucfs.sppf.node.NonterminalType
import org.ucfs.sppf.node.Range
import org.ucfs.sppf.node.RangeSppfNode
import org.ucfs.sppf.node.TerminalType
import org.ucfs.sv.graph.GuardIndex
import org.ucfs.sv.sppf.SelectedSppfNode
import org.ucfs.sv.sppf.SppfGuardAnnotator
import java.util.IdentityHashMap

class SppfDotWriter {
    fun renderFull(
        roots: Set<RangeSppfNode<Int>>,
        annotator: SppfGuardAnnotator,
        guardIndex: GuardIndex,
        title: String = "full SPPF",
        showConditions: Boolean = false,
    ): String {
        val builder = beginGraph(title)
        val ids = IdentityHashMap<RangeSppfNode<Int>, Int>()
        val seen = IdentityHashMap<RangeSppfNode<Int>, Boolean>()
        val edges = ArrayList<Pair<Int, Int>>()
        var nextId = 1

        fun id(node: RangeSppfNode<Int>): Int = ids.getOrPut(node) { nextId++ }

        val queue = ArrayDeque<RangeSppfNode<Int>>()
        roots.sortedBy { it.toString() }.forEach(queue::addLast)

        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            if (seen.put(node, true) != null) continue

            val nodeId = id(node)
            builder.appendLine("  n$nodeId [${nodeAttributes(node, annotator, guardIndex, null, showConditions)}];")
            for (child in node.children) {
                edges.add(nodeId to id(child))
                queue.addLast(child)
            }
        }

        for ((from, to) in edges) {
            builder.appendLine("  n$from -> n$to;")
        }
        builder.appendLine("}")
        return builder.toString()
    }

    fun renderSelection(
        selection: SelectedSppfNode,
        annotator: SppfGuardAnnotator,
        title: String = "extracted tree",
        showConditions: Boolean = false,
    ): String {
        val builder = beginGraph(title)
        val ids = IdentityHashMap<RangeSppfNode<Int>, Int>()
        val seen = IdentityHashMap<RangeSppfNode<Int>, Boolean>()
        val edges = ArrayList<Pair<Int, Int>>()
        var nextId = 1

        fun id(node: RangeSppfNode<Int>): Int = ids.getOrPut(node) { nextId++ }

        fun visit(node: SelectedSppfNode) {
            val nodeId = id(node.node)
            if (seen.put(node.node, true) != null) return

            builder.appendLine(
                "  n$nodeId [${nodeAttributes(node.node, annotator, null, node.tokenText, showConditions)}];"
            )
            for (child in node.children) {
                edges.add(nodeId to id(child.node))
                visit(child)
            }
        }

        visit(selection)
        for ((from, to) in edges) {
            builder.appendLine("  n$from -> n$to;")
        }
        builder.appendLine("}")
        return builder.toString()
    }

    private fun beginGraph(title: String): StringBuilder = StringBuilder().apply {
        appendLine("digraph sppf {")
        appendLine(
            "  graph [rankdir=TB, splines=polyline, nodesep=0.25, ranksep=0.35, " +
                "labelloc=t, label=\"${title.dotEscape()}\"];"
        )
        appendLine("  node [fontsize=9];")
        appendLine("  edge [arrowsize=0.7];")
    }

    private fun nodeAttributes(
        node: RangeSppfNode<Int>,
        annotator: SppfGuardAnnotator,
        guardIndex: GuardIndex?,
        tokenOverride: String?,
        showConditions: Boolean,
    ): String {
        val type = node.type
        val showGuard = showConditions && (type is TerminalType<*> || type is InputEpsilonType)
        val guardSuffix = if (showGuard) "\n[${annotator.guardOf(node).render()}]" else ""

        val label: String
        val shape: String
        when (type) {
            is TerminalType<*> -> {
                val tokenText = tokenOverride
                    ?: node.inputRange?.let { guardIndex?.tokenEdge(it.from, it.to)?.token?.text }
                    ?: type.terminal.toString()
                label = tokenText + guardSuffix
                shape = "box"
            }

            is InputEpsilonType -> {
                label = "ε" + guardSuffix
                shape = "invhouse"
            }

            is EpsilonNonterminalType -> {
                label = "ε-nt" + guardSuffix
                shape = "invhouse"
            }

            is EmptyType -> {
                label = "ε-empty"
                shape = "ellipse"
            }

            is NonterminalType -> {
                label = type.startState.nonterminal.name + guardSuffix
                shape = "invtrapezium"
            }

            is IntermediateType<*> -> {
                label = "slot ${type.grammarSlot.id}" + guardSuffix
                shape = "plaintext"
            }

            else -> {
                if (type !== Range) {
                    label = type.toString() + guardSuffix
                    shape = "ellipse"
                } else {
                    val range = node.inputRange
                    label = (if (range == null) "range" else "range [${range.from}, ${range.to}]") + guardSuffix
                    shape = "ellipse"
                }
            }
        }

        return "label=\"${label.dotEscape()}\", shape=$shape"
    }
}
