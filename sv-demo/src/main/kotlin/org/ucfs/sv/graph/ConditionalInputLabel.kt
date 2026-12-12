package org.ucfs.sv.graph

import org.ucfs.input.ILabel
import org.ucfs.rsm.symbol.ITerminal
import org.ucfs.sv.lexer.SvToken

class ConditionalInputLabel(
    override val terminal: ITerminal?,
    val token: SvToken?,
) : ILabel {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ConditionalInputLabel) return false
        return terminal == other.terminal && token == other.token
    }

    override fun hashCode(): Int {
        var result = terminal?.hashCode() ?: 0
        result = 31 * result + (token?.hashCode() ?: 0)
        return result
    }

    override fun toString(): String = when {
        token != null -> token.text
        else -> "epsilon"
    }
}
