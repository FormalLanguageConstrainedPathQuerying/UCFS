package org.ucfs.sv.dot

import org.ucfs.sv.condition.ConditionFactory
import kotlin.test.Test
import kotlin.test.assertEquals

class DotRenderingTest {
    @Test
    fun `renders conditions as readable guard formulas`() {
        val factory = ConditionFactory()
        val condition = factory.and(
            factory.variable("A"),
            factory.not(factory.variable("B")),
        )

        assertEquals("(A & !B)", condition.render())
    }

    @Test
    fun `escapes quotes backslashes and newlines for dot labels`() {
        assertEquals("a\\\"b", "a\"b".dotEscape())
        assertEquals("a\\\\b", "a\\b".dotEscape())
        assertEquals("a\\nb", "a\nb".dotEscape())
    }
}
