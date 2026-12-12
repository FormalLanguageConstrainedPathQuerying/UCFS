package org.ucfs.sv.preprocess

import org.ucfs.sv.condition.Cond
import org.ucfs.sv.lexer.SvToken

sealed interface SvNode

data class TokenNode(val token: SvToken, val guard: Cond) : SvNode

data class ConditionalBlock(val branches: List<ConditionalBranch>) : SvNode

data class ConditionalBranch(val guard: Cond, val items: List<SvNode>)

data class ConditionalAst(val items: List<SvNode>) {
    fun tokens(): List<TokenNode> {
        val result = ArrayList<TokenNode>()
        fun visit(nodes: List<SvNode>) {
            for (node in nodes) {
                when (node) {
                    is TokenNode -> result.add(node)
                    is ConditionalBlock -> node.branches.forEach { visit(it.items) }
                }
            }
        }
        visit(items)
        return result
    }
}
