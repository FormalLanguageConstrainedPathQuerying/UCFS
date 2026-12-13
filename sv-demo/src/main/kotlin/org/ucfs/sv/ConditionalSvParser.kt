package org.ucfs.sv

import org.ucfs.parser.Gll
import org.ucfs.sppf.node.RangeSppfNode
import org.ucfs.sv.condition.Cond
import org.ucfs.sv.graph.ConditionalGraph
import org.ucfs.sv.graph.ConditionalGraphBuilder
import org.ucfs.sv.grammar.SystemVerilogGrammar
import org.ucfs.sv.preprocess.DirectiveAstBuilder
import org.ucfs.sv.sppf.SelectedSppfNode
import org.ucfs.sv.sppf.SppfExtractor
import org.ucfs.sv.sppf.SppfGuardAnnotator
import java.nio.file.Files
import java.nio.file.Path

data class ParsedConditionalFile(
    val conditionalGraph: ConditionalGraph,
    val parseRoots: Set<RangeSppfNode<Int>>,
    val guardAnnotator: SppfGuardAnnotator,
    val extractor: SppfExtractor,
) {
    val variables: Set<String> get() = conditionalGraph.guardIndex.variables()

    val guard: Cond get() = guardAnnotator.guardOfAll(parseRoots)

    fun extract(config: Map<String, Boolean>): List<String>? =
        parseRoots.asSequence()
            .mapNotNull { extractor.extract(it, config) }
            .firstOrNull()

    fun selectTree(config: Map<String, Boolean>): SelectedSppfNode? =
        parseRoots.asSequence()
            .mapNotNull { extractor.selectTree(it, config) }
            .firstOrNull()
}

class ConditionalSvParser(
    private val astBuilder: DirectiveAstBuilder = DirectiveAstBuilder(),
    private val graphBuilder: ConditionalGraphBuilder = ConditionalGraphBuilder(),
    private val grammar: SystemVerilogGrammar = SystemVerilogGrammar(),
) {
    fun parse(source: String): ParsedConditionalFile {
        val conditionalGraph = graphBuilder.build(astBuilder.build(source))
        val results = Gll.gll(grammar.rsm, conditionalGraph.graph).parse()
        val parseRoots = results.filter { node ->
            val range = node.inputRange
            range != null && range.from == conditionalGraph.start && range.to == conditionalGraph.final
        }.toSet()
        val annotator = SppfGuardAnnotator(conditionalGraph.guardIndex)
        annotator.annotate(parseRoots)
        return ParsedConditionalFile(
            conditionalGraph = conditionalGraph,
            parseRoots = parseRoots,
            guardAnnotator = annotator,
            extractor = SppfExtractor(annotator, conditionalGraph.guardIndex),
        )
    }

    fun parseFile(path: Path): ParsedConditionalFile = parse(Files.readString(path))
}
