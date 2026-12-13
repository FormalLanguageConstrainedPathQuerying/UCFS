package org.ucfs.sv.dot

import org.ucfs.grammar.combinator.Grammar
import org.ucfs.grammar.combinator.regexp.Nt
import org.ucfs.grammar.combinator.regexp.or
import org.ucfs.parser.Gll
import org.ucfs.rsm.symbol.Term
import org.ucfs.sv.graph.ConditionalGraphBuilder
import org.ucfs.sv.preprocess.DirectiveAstBuilder
import org.ucfs.sv.sppf.SppfExtractor
import org.ucfs.sv.sppf.SppfGuardAnnotator
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertFalse

class SppfDotWriterTest {
    private class LogicWireGrammar : Grammar() {
        val S by Nt(Term("logic") or Term("wire")).asStart()
    }

    @Test
    fun `full forest keeps inactive branches and extracted tree prunes them`() {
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
        val roots = results.filter { node ->
            val range = node.inputRange
            range != null && range.from == conditionalGraph.start && range.to == conditionalGraph.final
        }.toSet()
        val annotator = SppfGuardAnnotator(conditionalGraph.guardIndex)
        annotator.annotate(roots)
        val extractor = SppfExtractor(annotator, conditionalGraph.guardIndex)
        val selection = roots.asSequence()
            .mapNotNull { extractor.selectTree(it, mapOf("A" to true)) }
            .first()

        val writer = SppfDotWriter()
        val full = writer.renderFull(roots, annotator, conditionalGraph.guardIndex, "full")
        val tree = writer.renderSelection(selection, annotator, "tree")

        assertContains(full, "logic")
        assertContains(full, "wire")
        assertContains(tree, "logic")
        assertFalse(tree.contains("wire"))
        assertFalse(full.contains("[A]"))
        assertFalse(tree.contains("[A]"))
    }

    @Test
    fun `shows condition formulas when requested`() {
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
        val roots = results.filter { node ->
            val range = node.inputRange
            range != null && range.from == conditionalGraph.start && range.to == conditionalGraph.final
        }.toSet()
        val annotator = SppfGuardAnnotator(conditionalGraph.guardIndex)
        annotator.annotate(roots)
        val extractor = SppfExtractor(annotator, conditionalGraph.guardIndex)
        val selection = roots.asSequence()
            .mapNotNull { extractor.selectTree(it, mapOf("A" to true)) }
            .first()

        val writer = SppfDotWriter()
        val full = writer.renderFull(
            roots,
            annotator,
            conditionalGraph.guardIndex,
            "full",
            showConditions = true,
        )
        val tree = writer.renderSelection(selection, annotator, "tree", showConditions = true)

        assertContains(full, "[A]")
        assertContains(full, "[!A]")
        assertContains(tree, "[A]")
    }
}
