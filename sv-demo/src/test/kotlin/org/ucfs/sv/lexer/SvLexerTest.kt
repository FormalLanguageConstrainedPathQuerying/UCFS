package org.ucfs.sv.lexer

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class SvLexerTest {
    private val lexer = SvLexer()

    @Test
    fun `lexes conditional directives and macro names`() {
        val tokens = lexer.lex(
            """
            `ifdef USE_MUX
            `elsif DEEP_ADD
            `else
            `endif
            """.trimIndent()
        )

        assertEquals(
            listOf(
                SvTokenKind.DIRECTIVE_IFDEF,
                SvTokenKind.IDENT,
                SvTokenKind.DIRECTIVE_ELSIF,
                SvTokenKind.IDENT,
                SvTokenKind.DIRECTIVE_ELSE,
                SvTokenKind.DIRECTIVE_ENDIF,
            ),
            tokens.map { it.kind },
        )
        assertEquals("USE_MUX", tokens[1].text)
        assertEquals("DEEP_ADD", tokens[3].text)
    }

    @Test
    fun `whole-line define and undef payloads are not tokenized`() {
        val tokens = lexer.lex(
            """
            `define BUS_WIDTH 64
            `undef BUS_WIDTH
            `ifdef BUS_WIDTH
            """.trimIndent()
        )

        assertEquals(
            listOf(
                SvTokenKind.DIRECTIVE_DEFINE,
                SvTokenKind.DIRECTIVE_UNDEF,
                SvTokenKind.DIRECTIVE_IFDEF,
                SvTokenKind.IDENT,
            ),
            tokens.map { it.kind },
        )
        assertEquals("BUS_WIDTH", tokens[0].macroName)
        assertEquals("BUS_WIDTH", tokens[1].macroName)
    }

    @Test
    fun `macro references are distinct from directives`() {
        val tokens = lexer.lex("localparam int W = `BUS_WIDTH;")
        assertEquals("localparam", tokens[0].terminal)
        assertEquals(SvTokenKind.MACRO_IDENT, tokens[4].kind)
        assertEquals("`BUS_WIDTH", tokens[4].text)
    }

    @Test
    fun `lexes sized and unsized literals`() {
        val tokens = lexer.lex("8'h00 9'd1 1'b1 '0 32 3.14")
        assertTrue(tokens.all { it.kind == SvTokenKind.NUMBER })
        assertEquals("8'h00", tokens[0].text)
        assertEquals("9'd1", tokens[1].text)
        assertEquals("1'b1", tokens[2].text)
        assertEquals("'0", tokens[3].text)
    }

    @Test
    fun `comments and attributes are skipped`() {
        val tokens = lexer.lex(
            """
            // line comment with `ifdef IGNORED
            (* ram_style = "block" *) logic mem;
            /* block comment
               spanning lines */
            """.trimIndent()
        )

        assertEquals(
            listOf(
                SvTokenKind.KW_LOGIC,
                SvTokenKind.IDENT,
                SvTokenKind.SEMI,
            ),
            tokens.map { it.kind },
        )
    }

    @Test
    fun `lexes operators and system identifiers`() {
        val tokens = lexer.lex("a <= b + 1; \$display(\"x\"); c && d; e >> 2;")
        val terminals = tokens.map { it.terminal }

        assertTrue(terminals.contains("<="))
        assertTrue(terminals.contains("&&"))
        assertTrue(terminals.contains(">>"))
        assertTrue(terminals.contains("SYSTEM_IDENT"))
        assertTrue(terminals.contains("STRING"))
    }

    @Test
    fun `reports lexer errors with position`() {
        val error = assertFailsWith<IllegalArgumentException> {
            lexer.lex("module x; $")
        }
        assertTrue(error.message!!.contains("Lexer error"))
    }
}
