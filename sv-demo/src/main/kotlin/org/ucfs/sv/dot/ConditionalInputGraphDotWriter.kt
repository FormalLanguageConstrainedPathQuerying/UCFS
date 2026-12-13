package org.ucfs.sv.dot

import org.ucfs.sv.graph.ConditionalGraph

class ConditionalInputGraphDotWriter {
    fun render(
        graph: ConditionalGraph,
        title: String = "conditional input graph",
        showConditions: Boolean = false,
    ): String {
        val builder = StringBuilder()
        builder.appendLine("digraph input_graph {")
        builder.appendLine("  graph [rankdir=LR, labelloc=t, label=\"${title.dotEscape()}\"];")
        builder.appendLine("  node [shape=circle, fontsize=10];")
        builder.appendLine("  edge [fontsize=9];")

        for (vertex in graph.graph.vertices.sorted()) {
            val attributes = when (vertex) {
                graph.start -> "shape=circle, style=filled, fillcolor=lightgreen, label=\"${"start\n$vertex".dotEscape()}\""
                graph.final -> "shape=doublecircle, style=filled, fillcolor=lightyellow, label=\"${"final\n$vertex".dotEscape()}\""
                else -> "label=\"$vertex\""
            }
            builder.appendLine("  v$vertex [$attributes];")
        }

        val edges = graph.graph.edges.toSortedMap().flatMap { (from, outgoing) ->
            outgoing.map { from to it }
        }.sortedWith(compareBy({ it.first }, { it.second.targetVertex }, { it.second.label.toString() }))

        for ((from, edge) in edges) {
            val to = edge.targetVertex
            val token = edge.label.token
            val label = if (showConditions) {
                val guard = if (token != null) {
                    graph.guardIndex.tokenEdge(from, to)?.guard
                } else {
                    graph.guardIndex.epsilonGuard(from, to)
                }
                "${token?.text ?: "ε"}\n[${guard?.render() ?: "?"}]"
            } else {
                token?.text ?: "ε"
            }
            val style = if (token == null) "style=dashed, color=gray45" else "color=black"
            builder.appendLine("  v$from -> v$to [label=\"${label.dotEscape()}\", $style];")
        }

        builder.appendLine("}")
        return builder.toString()
    }
}
