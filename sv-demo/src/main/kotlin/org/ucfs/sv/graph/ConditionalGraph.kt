package org.ucfs.sv.graph

import org.ucfs.input.InputGraph

data class ConditionalGraph(
    val graph: InputGraph<Int, ConditionalInputLabel>,
    val start: Int,
    val final: Int,
    val guardIndex: GuardIndex,
)
