package org.ucfs.sv.dot

import org.ucfs.sv.lexer.SvToken

class LexerTokenDotWriter {
    fun render(tokens: List<SvToken>, title: String = "lexer tokens"): String {
        val builder = StringBuilder()
        builder.appendLine("digraph lexer_tokens {")
        builder.appendLine("  graph [rankdir=LR, labelloc=t, label=\"${title.dotEscape()}\"];")
        builder.appendLine("  node [shape=box, fontsize=9];")

        for ((index, token) in tokens.withIndex()) {
            val label = "$index: ${token.text}\n${token.kind}\n${token.line}:${token.column}"
            val style = if (token.isDirective) {
                "style=filled, fillcolor=lightpink"
            } else {
                "style=filled, fillcolor=white"
            }
            builder.appendLine("  t$index [label=\"${label.dotEscape()}\", $style];")
            if (index > 0) {
                builder.appendLine("  t${index - 1} -> t$index;")
            }
        }

        builder.appendLine("}")
        return builder.toString()
    }
}
