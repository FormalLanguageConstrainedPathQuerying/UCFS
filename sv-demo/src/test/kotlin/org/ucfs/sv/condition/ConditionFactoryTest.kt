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
    fun `factors common operands`() {
        val c = factory.variable("C")

        assertEquals(
            factory.and(a, factory.or(b, c)),
            factory.or(factory.and(a, b), factory.and(a, c)),
        )
        assertEquals(
            b,
            factory.or(factory.and(a, b), factory.and(factory.not(a), b)),
        )
        assertEquals(
            factory.or(a, factory.and(b, c)),
            factory.and(factory.or(a, b), factory.or(a, c)),
        )
    }

    @Test
    fun `absorbs redundant operands`() {
        assertEquals(a, factory.or(a, factory.and(a, b)))
        assertEquals(a, factory.and(a, factory.or(a, b)))
        assertEquals(
            factory.or(a, b),
            factory.or(a, factory.and(factory.not(a), b)),
        )
        assertEquals(
            factory.and(a, b),
            factory.and(a, factory.or(factory.not(a), b)),
        )
    }

    @Test
    fun `simplifies ite expressions`() {
        assertEquals(a, factory.ite(Cond.True, a, b))
        assertEquals(b, factory.ite(Cond.False, a, b))
        assertEquals(a, factory.ite(b, a, a))
        assertEquals(b, factory.ite(b, Cond.True, Cond.False))
        assertEquals(factory.not(b), factory.ite(b, Cond.False, Cond.True))
        assertEquals(a, factory.ite(b, a, factory.and(factory.not(b), a)))
    }

    @Test
    fun `reduces repeated branch guard formulas`() {
        val sync = factory.variable("SYNC_RESET")
        val noReset = factory.variable("NO_RESET")
        val unary = factory.variable("UNARY_MODE")

        val branchValue = factory.or(
            factory.and(noReset, unary),
            factory.and(noReset, factory.not(unary)),
        )
        val resetGuard = factory.or(
            factory.and(sync, branchValue),
            factory.and(factory.not(sync), branchValue),
        )
        assertEquals(noReset, resetGuard)

        val unaryGuard = factory.or(
            factory.and(sync, unary),
            factory.and(unary, factory.not(sync)),
        )
        assertEquals(unary, unaryGuard)

        val combined = factory.or(
            factory.and(factory.not(resetGuard), unaryGuard),
            factory.and(unaryGuard, resetGuard),
        )
        assertEquals(unary, combined)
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
