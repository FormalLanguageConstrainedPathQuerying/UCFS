package org.ucfs.sv.grammar

import org.ucfs.parser.Gll
import org.ucfs.sppf.node.RangeSppfNode
import org.ucfs.sv.graph.ConditionalGraph
import org.ucfs.sv.graph.ConditionalGraphBuilder
import org.ucfs.sv.preprocess.DirectiveAstBuilder
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertTrue

class SystemVerilogGrammarTest {
    private val astBuilder = DirectiveAstBuilder()
    private val graphBuilder = ConditionalGraphBuilder()

    private fun examplesDirectory(): Path {
        var directory = Path.of(System.getProperty("user.dir")).toAbsolutePath()
        while (!Files.exists(directory.resolve("sv_examples"))) {
            directory = directory.parent ?: error("Could not find sv_examples directory")
        }
        return directory.resolve("sv_examples")
    }

    private fun parseExample(fileName: String): Pair<ConditionalGraph, Set<RangeSppfNode<Int>>> {
        val source = Files.readString(examplesDirectory().resolve(fileName))
        val conditionalGraph = graphBuilder.build(astBuilder.build(source))
        val results = Gll.gll(SystemVerilogGrammar().rsm, conditionalGraph.graph).parse()
        val accepted = results.filter { node ->
            val range = node.inputRange
            range != null && range.from == conditionalGraph.start && range.to == conditionalGraph.final
        }.toSet()
        return conditionalGraph to accepted
    }

    @Test
    fun `grammar accepts all example files`() {
        for (fileName in (1..5).map { "example_$it.sv" }) {
            val (_, accepted) = parseExample(fileName)
            assertTrue(accepted.isNotEmpty(), "Expected at least one parse for $fileName")
        }
    }
}
