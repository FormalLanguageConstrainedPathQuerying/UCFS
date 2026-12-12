package org.ucfs.sv

fun main(args: Array<String>) {
    println("UCFS conditional SystemVerilog demo")
    if (args.isNotEmpty()) {
        println("args: ${args.joinToString(" ")}")
    }
}
