package org.ucfs.sv.sppf

import org.ucfs.sppf.node.RangeSppfNode

data class SelectedSppfNode(
    val node: RangeSppfNode<Int>,
    val children: List<SelectedSppfNode>,
    val tokenText: String? = null,
)
