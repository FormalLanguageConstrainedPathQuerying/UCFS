package org.ucfs.sv.graph

import org.ucfs.input.Edge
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
        private data class BranchJoin(
            val branchExit: Int,
            val exit: Int,
            val guard: Cond,
        )

        private val graph = InputGraph<Int, ConditionalInputLabel>()
        private val tokenEdges = LinkedHashMap<EdgeKey, TokenEdgeInfo>()
        private val epsilonEdges = LinkedHashMap<EdgeKey, Cond>()
        private val branchJoins = ArrayList<BranchJoin>()
        private var nextVertex = 0

        fun build(ast: ConditionalAst): ConditionalGraph {
            val start = freshVertex()
            val final = freshVertex()
            emitSequence(ast.items, start, final, Cond.True)
            graph.addStartVertex(start)
            compactBranchJoins()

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

        private fun compactBranchJoins() {
            for (join in branchJoins) {
                if (join.branchExit !in graph.vertices || join.exit !in graph.vertices) continue

                val suffixEdge = graph.getEdges(join.branchExit).singleOrNull() ?: continue
                if (suffixEdge.label.token != null || suffixEdge.targetVertex != join.exit) continue

                val incoming = incomingEdges(join.branchExit)
                if (incoming.isEmpty()) continue

                val replacementKeys = incoming.map { (from, _) -> EdgeKey(from, join.exit) }
                if (replacementKeys.size != replacementKeys.toSet().size) continue
                if (replacementKeys.any { it in tokenEdges || it in epsilonEdges }) continue

                for ((from, edge) in incoming) {
                    retargetEdge(from, edge, join.exit)
                }

                check(epsilonEdges.remove(EdgeKey(join.branchExit, join.exit)) == join.guard)
                graph.removeEdge(join.branchExit, suffixEdge.label, join.exit)
                graph.removeVertex(join.branchExit)
                graph.edges.remove(join.branchExit)
            }
        }

        private fun incomingEdges(
            target: Int,
        ): List<Pair<Int, Edge<Int, ConditionalInputLabel>>> {
            val result = ArrayList<Pair<Int, Edge<Int, ConditionalInputLabel>>>()
            for (from in graph.vertices) {
                for (edge in graph.getEdges(from)) {
                    if (edge.targetVertex == target) {
                        result.add(from to edge)
                    }
                }
            }
            return result
        }

        private fun retargetEdge(
            from: Int,
            edge: Edge<Int, ConditionalInputLabel>,
            to: Int,
        ) {
            val oldKey = EdgeKey(from, edge.targetVertex)
            val tokenInfo = tokenEdges.remove(oldKey)
            val epsilonGuard = if (tokenInfo == null) epsilonEdges.remove(oldKey) else null
            check(tokenInfo != null || epsilonGuard != null)

            graph.removeEdge(from, edge.label, edge.targetVertex)
            graph.addEdge(from, edge.label, to)

            if (tokenInfo != null) {
                tokenEdges[EdgeKey(from, to)] = tokenInfo
            } else {
                epsilonEdges[EdgeKey(from, to)] = epsilonGuard!!
            }
        }

        private fun emitBlock(block: ConditionalBlock, entry: Int, exit: Int) {
            for (branch in block.branches) {
                val branchExit = freshVertex()
                emitSequence(branch.items, entry, branchExit, branch.guard)
                addEpsilonEdge(branchExit, exit, branch.guard)
                branchJoins.add(BranchJoin(branchExit, exit, branch.guard))
            }
        }
    }
}
