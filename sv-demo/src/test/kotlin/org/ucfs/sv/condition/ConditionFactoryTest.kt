package org.ucfs.sv.condition

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ConditionFactoryTest {
    private val factory = ConditionFactory()
    private val a = factory.variable("A")
    private val b = factory.variable("B")

    @Test
    fun `constant folding and identities`() {
        assertEquals(Cond.False, factory.and(a, Cond.False))
        assertEquals(Cond.True, factory.or(a, Cond.True))
        assertEquals(a, factory.and(a, Cond.True))
        assertEquals(a, factory.or(a, Cond.False))
        assertEquals(a, factory.and(a, a))
        assertEquals(a, factory.or(a, a))
        assertEquals(a, factory.not(factory.not(a)))
    }

    @Test
    fun `contradictory conjunctions fold to false`() {
        val notA = factory.not(a)
        assertEquals(Cond.False, factory.and(a, notA))
        assertEquals(Cond.True, factory.or(a, notA))
    }

    @Test
    fun `commutative operands are canonicalized`() {
        assertEquals(factory.and(a, b), factory.and(b, a))
        assertEquals(factory.or(a, b), factory.or(b, a))
    }

    @Test
    fun `evaluates under configuration`() {
        val expression = factory.or(factory.and(a, factory.not(b)), factory.not(a))
        assertTrue(expression.evaluate(mapOf("A" to true, "B" to false)))
        assertFalse(expression.evaluate(mapOf("A" to true, "B" to true)))
        assertTrue(expression.evaluate(mapOf("A" to false, "B" to false)))
    }

    @Test
    fun `missing variables default to false`() {
        assertFalse(a.evaluate(emptyMap()))
        assertTrue(factory.not(a).evaluate(emptyMap()))
    }

    @Test
    fun `collects variables`() {
        val expression = factory.and(a, factory.or(b, factory.not(factory.variable("C"))))
        assertEquals(setOf("A", "B", "C"), expression.vars())
    }

    @Test
    fun `satisfiability detects simple contradictions`() {
        assertFalse(factory.and(a, factory.not(a)).isSatisfiable())
        assertTrue(factory.or(a, factory.not(a)).isSatisfiable())
        assertTrue(factory.and(a, b).isSatisfiable())
        assertFalse(factory.and(a, factory.and(b, factory.and(factory.not(a), factory.not(b)))).isSatisfiable())
    }

    @Test
    fun `renders condition dot`() {
        val dot = factory.and(a, factory.not(b)).toDot()
        assertTrue(dot.contains("A"))
        assertTrue(dot.contains("B"))
        assertTrue(dot.contains("and"))
        assertTrue(dot.contains("not"))
    }
}
