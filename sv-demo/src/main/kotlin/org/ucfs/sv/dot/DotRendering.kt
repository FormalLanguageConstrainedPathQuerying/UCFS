package org.ucfs.sv.dot

import org.ucfs.sv.condition.Cond

fun String.dotEscape(): String = buildString(length) {
    for (character in this@dotEscape) {
        when (character) {
            '\\' -> append("\\\\")
            '"' -> append("\\\"")
            '\n' -> append("\\n")
            '\r' -> Unit
            '\t' -> append("\\t")
            else -> append(character)
        }
    }
}

fun Cond.render(): String = when (this) {
    Cond.True -> "1"
    Cond.False -> "0"
    is Cond.Var -> name
    is Cond.Not -> "!${operand.render()}"
    is Cond.And -> "(${left.render()} & ${right.render()})"
    is Cond.Or -> "(${left.render()} | ${right.render()})"
}
