package org.ucfs.sv.sppf

import org.ucfs.grammar.combinator.Grammar
import org.ucfs.grammar.combinator.regexp.Nt
import org.ucfs.grammar.combinator.regexp.or
import org.ucfs.grammar.combinator.regexp.times
import org.ucfs.parser.Gll
import org.ucfs.rsm.symbol.Term
import org.ucfs.sv.condition.Cond
import org.ucfs.sv.condition.evaluate
import org.ucfs.sv.graph.ConditionalGraphBuilder
import org.ucfs.sv.preprocess.DirectiveAstBuilder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SppfExtractorTest {
    private class LogicWireGrammar : Grammar() {
        val S by Nt(Term("logic") or Term("wire")).asStart()
    }

    private class LogicWireSequenceGrammar : Grammar() {
        val S by Nt((Term("logic") * Term("wire")) or (Term("wire") * Term("logic"))).asStart()
    }

    @Test
    fun `annotates and extracts conditional branches`() {
        val ast = DirectiveAstBuilder().build(
            """
            `ifdef A
            logic
            `else
            wire
            `endif
            """.trimIndent()
        )
        val conditionalGraph = ConditionalGraphBuilder().build(ast)
        val results = Gll.gll(LogicWireGrammar().rsm, conditionalGraph.graph).parse()
        val accepted = results.filter { node ->
            val range = node.inputRange
            range != null && range.from == conditionalGraph.start && range.to == conditionalGraph.final
        }.toSet()

        assertTrue(accepted.isNotEmpty())
        val annotator = SppfGuardAnnotator(conditionalGraph.guardIndex)
        annotator.annotate(accepted)
        val extractor = SppfExtractor(annotator, conditionalGraph.guardIndex)

        assertEquals(Cond.True, annotator.guardOfAll(accepted))
        assertEquals(
            listOf(listOf("logic")),
            accepted.mapNotNull { extractor.extract(it, mapOf("A" to true)) }.distinct(),
        )
        assertEquals(
            listOf(listOf("wire")),
            accepted.mapNotNull { extractor.extract(it, mapOf("A" to false)) }.distinct(),
        )
    }

    @Test
    fun `extracts multi-token branches after join compaction`() {
        val ast = DirectiveAstBuilder().build(
            """
            `ifdef A
            logic wire
            `else
            wire logic
            `endif
            """.trimIndent()
        )
        val conditionalGraph = ConditionalGraphBuilder().build(ast)
        assertTrue(conditionalGraph.guardIndex.allEpsilonEdges().isEmpty())

        val results = Gll.gll(LogicWireSequenceGrammar().rsm, conditionalGraph.graph).parse()
        val accepted = results.filter { node ->
            val range = node.inputRange
            range != null && range.from == conditionalGraph.start && range.to == conditionalGraph.final
        }.toSet()

        assertTrue(accepted.isNotEmpty())
        val annotator = SppfGuardAnnotator(conditionalGraph.guardIndex)
        annotator.annotate(accepted)
        val extractor = SppfExtractor(annotator, conditionalGraph.guardIndex)

        assertEquals(Cond.True, annotator.guardOfAll(accepted))
        assertEquals(
            listOf(listOf("logic", "wire")),
            accepted.mapNotNull { extractor.extract(it, mapOf("A" to true)) }.distinct(),
        )
        assertEquals(
            listOf(listOf("wire", "logic")),
            accepted.mapNotNull { extractor.extract(it, mapOf("A" to false)) }.distinct(),
        )
    }
}
