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
    fun `compacts one of two competing single-token branch joins`() {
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
        val tokenEdges = outgoing.filter { it.label.token != null }
        assertEquals(setOf("a", "b"), tokenEdges.map { it.label.token?.text }.toSet())
        assertTrue(tokenEdges.any { it.targetVertex == result.final })

        val factory = ConditionFactory()
        val a = factory.variable("A")
        val aEdge = tokenEdges.single { it.label.token?.text == "a" }
        val bEdge = tokenEdges.single { it.label.token?.text == "b" }
        assertEquals(a, result.guardIndex.tokenEdge(result.start, aEdge.targetVertex)?.guard)
        assertEquals(factory.not(a), result.guardIndex.tokenEdge(result.start, bEdge.targetVertex)?.guard)

        val retainedToken = tokenEdges.single { it.targetVertex != result.final }
        val retainedGuard = result.guardIndex.tokenEdge(result.start, retainedToken.targetVertex)?.guard
        val retainedJoin = result.guardIndex.allEpsilonEdges().entries.single()
        assertEquals(EdgeKey(retainedToken.targetVertex, result.final), retainedJoin.key)
        assertEquals(retainedGuard, retainedJoin.value)
    }

    @Test
    fun `compacts redundant joins after multi-token branches`() {
        val result = build(
            """
            `ifdef A
            a b
            `else
            c d
            `endif
            """.trimIndent()
        )

        assertTrue(result.guardIndex.allEpsilonEdges().isEmpty())
        assertEquals(
            setOf("a", "b", "c", "d"),
            result.guardIndex.allTokenEdges().values.map { it.token.text }.toSet(),
        )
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
