package org.ucfs.sv.graph

import org.ucfs.sv.condition.Cond
import org.ucfs.sv.condition.vars
import org.ucfs.sv.lexer.SvToken

data class EdgeKey(val from: Int, val to: Int)

data class TokenEdgeInfo(
    val guard: Cond,
    val token: SvToken,
)

class GuardIndex(
    private val tokenEdges: Map<EdgeKey, TokenEdgeInfo>,
    private val epsilonEdges: Map<EdgeKey, Cond>,
) {
    fun tokenEdge(from: Int, to: Int): TokenEdgeInfo? = tokenEdges[EdgeKey(from, to)]

    fun epsilonGuard(from: Int, to: Int): Cond? = epsilonEdges[EdgeKey(from, to)]

    fun allTokenEdges(): Map<EdgeKey, TokenEdgeInfo> = tokenEdges

    fun allEpsilonEdges(): Map<EdgeKey, Cond> = epsilonEdges

    fun variables(): Set<String> =
        tokenEdges.values.flatMap { it.guard.vars() }.toSet() +
            epsilonEdges.values.flatMap { it.vars() }.toSet()
}
