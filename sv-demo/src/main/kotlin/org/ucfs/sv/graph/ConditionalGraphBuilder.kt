package org.ucfs.sv.graph

import org.ucfs.input.InputGraph
import org.ucfs.rsm.symbol.Term
import org.ucfs.sv.condition.Cond
import org.ucfs.sv.preprocess.ConditionalAst
import org.ucfs.sv.preprocess.ConditionalBlock
import org.ucfs.sv.preprocess.SvNode
import org.ucfs.sv.preprocess.TokenNode

class ConditionalGraphBuilder {
    fun build(ast: ConditionalAst): ConditionalGraph = Lowerer().build(ast)

    private class Lowerer {
        private val graph = InputGraph<Int, ConditionalInputLabel>()
        private val tokenEdges = LinkedHashMap<EdgeKey, TokenEdgeInfo>()
        private val epsilonEdges = LinkedHashMap<EdgeKey, Cond>()
        private var nextVertex = 0

        fun build(ast: ConditionalAst): ConditionalGraph {
            val start = freshVertex()
            val final = freshVertex()
            emitSequence(ast.items, start, final, Cond.True)
            graph.addStartVertex(start)

            return ConditionalGraph(
                graph = graph,
                start = start,
                final = final,
                guardIndex = GuardIndex(tokenEdges, epsilonEdges),
            )
        }

        private fun freshVertex(): Int {
            val vertex = nextVertex++
            graph.addVertex(vertex)
            return vertex
        }

        private fun addTokenEdge(from: Int, to: Int, node: TokenNode) {
            val key = EdgeKey(from, to)
            check(key !in tokenEdges && key !in epsilonEdges) {
                "Duplicate edge $from -> $to while lowering conditional graph"
            }
            graph.addVertex(from)
            graph.addVertex(to)
            val label = ConditionalInputLabel(Term(node.token.terminal), node.token)
            graph.addEdge(from, label, to)
            tokenEdges[key] = TokenEdgeInfo(node.guard, node.token)
        }

        private fun addEpsilonEdge(from: Int, to: Int, guard: Cond) {
            val key = EdgeKey(from, to)
            check(key !in tokenEdges && key !in epsilonEdges) {
                "Duplicate edge $from -> $to while lowering conditional graph"
            }
            graph.addVertex(from)
            graph.addVertex(to)
            graph.addEdge(from, ConditionalInputLabel(null, null), to)
            epsilonEdges[key] = guard
        }

        private fun emitSequence(items: List<SvNode>, entry: Int, exit: Int, emptyGuard: Cond) {
            if (items.isEmpty()) {
                addEpsilonEdge(entry, exit, emptyGuard)
                return
            }
            var current = entry
            items.forEachIndexed { index, item ->
                val last = index == items.lastIndex
                when (item) {
                    is TokenNode -> {
                        val target = if (last) exit else freshVertex()
                        addTokenEdge(current, target, item)
                        current = target
                    }

                    is ConditionalBlock -> {
                        val blockExit = if (last) exit else freshVertex()
                        emitBlock(item, current, blockExit)
                        current = blockExit
                    }
                }
            }
        }

        private fun emitBlock(block: ConditionalBlock, entry: Int, exit: Int) {
            for (branch in block.branches) {
                val branchExit = freshVertex()
                emitSequence(branch.items, entry, branchExit, branch.guard)
                addEpsilonEdge(branchExit, exit, branch.guard)
            }
        }
    }
}
