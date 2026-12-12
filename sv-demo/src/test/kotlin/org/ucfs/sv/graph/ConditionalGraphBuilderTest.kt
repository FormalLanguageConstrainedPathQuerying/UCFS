package org.ucfs.sv.graph

import org.ucfs.sv.condition.Cond
import org.ucfs.sv.condition.ConditionFactory
import org.ucfs.sv.preprocess.DirectiveAstBuilder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ConditionalGraphBuilderTest {
    private val astBuilder = DirectiveAstBuilder()
    private val graphBuilder = ConditionalGraphBuilder()

    private fun build(source: String) = graphBuilder.build(astBuilder.build(source))

    @Test
    fun `lowers a plain token sequence into a linear graph`() {
        val result = build("alpha beta")

        assertEquals(setOf(result.start), result.graph.startVertices)
        assertTrue(result.graph.getEdges(result.final).isEmpty())
        assertEquals(1, result.graph.getEdges(result.start).size)

        val first = result.graph.getEdges(result.start).single()
        val second = result.graph.getEdges(first.targetVertex).single()
        assertEquals("alpha", first.label.token?.text)
        assertEquals("beta", second.label.token?.text)
        assertEquals(result.final, second.targetVertex)
        assertEquals(Cond.True, result.guardIndex.tokenEdge(result.start, first.targetVertex)?.guard)
        assertEquals(Cond.True, result.guardIndex.tokenEdge(first.targetVertex, result.final)?.guard)
    }

    @Test
    fun `gives each conditional branch a guard and unique exit`() {
        val result = build(
            """
            `ifdef A
            a
            `else
            b
            `endif
            """.trimIndent()
        )

        val outgoing = result.graph.getEdges(result.start)
        assertEquals(2, outgoing.size)
        val byText = outgoing.associateBy { it.label.token?.text }
        val aTarget = byText.getValue("a").targetVertex
        val bTarget = byText.getValue("b").targetVertex
        assertTrue(aTarget != bTarget)

        val factory = ConditionFactory()
        val a = factory.variable("A")
        assertEquals(a, result.guardIndex.tokenEdge(result.start, aTarget)?.guard)
        assertEquals(factory.not(a), result.guardIndex.tokenEdge(result.start, bTarget)?.guard)
        assertEquals(a, result.guardIndex.epsilonGuard(aTarget, result.final))
        assertEquals(factory.not(a), result.guardIndex.epsilonGuard(bTarget, result.final))
    }

    @Test
    fun `empty implicit branch is represented by guarded epsilon edges`() {
        val result = build(
            """
            `ifdef A
            a
            `endif
            """.trimIndent()
        )

        val outgoing = result.graph.getEdges(result.start)
        val tokenEdge = outgoing.single { it.label.token != null }
        val epsilonEdge = outgoing.single { it.label.token == null }
        assertEquals("a", tokenEdge.label.token?.text)

        val factory = ConditionFactory()
        val a = factory.variable("A")
        assertEquals(factory.not(a), result.guardIndex.epsilonGuard(result.start, epsilonEdge.targetVertex))
        assertEquals(
            factory.not(a),
            result.guardIndex.epsilonGuard(epsilonEdge.targetVertex, result.final),
        )
    }

    @Test
    fun `nested conditionals do not create duplicate graph edges`() {
        val result = build(
            """
            before
            `ifndef A
            `ifdef B
            ab
            `else
            a_only
            `endif
            `else
            not_a
            `endif
            after
            """.trimIndent()
        )

        val keys = mutableSetOf<Pair<Int, Int>>()
        for (from in result.graph.vertices) {
            for (edge in result.graph.getEdges(from)) {
                assertTrue(keys.add(from to edge.targetVertex), "duplicate edge $from -> ${edge.targetVertex}")
            }
        }
    }
}
