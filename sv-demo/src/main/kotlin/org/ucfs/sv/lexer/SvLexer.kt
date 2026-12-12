package org.ucfs.sv.lexer

import org.antlr.v4.runtime.BaseErrorListener
import org.antlr.v4.runtime.CharStreams
import org.antlr.v4.runtime.RecognitionException
import org.antlr.v4.runtime.Recognizer
import org.antlr.v4.runtime.Token

class SvLexer {
    private val defineName = Regex("""^`(?:define|undef)\s+([A-Za-z_][A-Za-z0-9_$]*)""")

    fun lex(source: String): List<SvToken> {
        val antlrLexer = SystemVerilogLexer(CharStreams.fromString(source))
        antlrLexer.removeErrorListeners()
        antlrLexer.addErrorListener(object : BaseErrorListener() {
            override fun syntaxError(
                recognizer: Recognizer<*, *>?,
                offendingSymbol: Any?,
                line: Int,
                charPositionInLine: Int,
                msg: String?,
                e: RecognitionException?,
            ) {
                throw IllegalArgumentException("Lexer error at $line:$charPositionInLine: $msg")
            }
        })
        return antlrLexer.allTokens.map(::toSvToken)
    }

    private fun toSvToken(token: Token): SvToken {
        val kind = when (token.type) {
            SystemVerilogLexer.IDENT -> SvTokenKind.IDENT
            SystemVerilogLexer.NUMBER -> SvTokenKind.NUMBER
            SystemVerilogLexer.STRING -> SvTokenKind.STRING_LITERAL
            SystemVerilogLexer.SYSTEM_IDENT -> SvTokenKind.SYSTEM_IDENT
            SystemVerilogLexer.MACRO_IDENT -> SvTokenKind.MACRO_IDENT
            SystemVerilogLexer.DIRECTIVE_IFDEF -> SvTokenKind.DIRECTIVE_IFDEF
            SystemVerilogLexer.DIRECTIVE_IFNDEF -> SvTokenKind.DIRECTIVE_IFNDEF
            SystemVerilogLexer.DIRECTIVE_ELSIF -> SvTokenKind.DIRECTIVE_ELSIF
            SystemVerilogLexer.DIRECTIVE_ELSE -> SvTokenKind.DIRECTIVE_ELSE
            SystemVerilogLexer.DIRECTIVE_ENDIF -> SvTokenKind.DIRECTIVE_ENDIF
            SystemVerilogLexer.DIRECTIVE_DEFINE -> SvTokenKind.DIRECTIVE_DEFINE
            SystemVerilogLexer.DIRECTIVE_UNDEF -> SvTokenKind.DIRECTIVE_UNDEF
            SystemVerilogLexer.DIRECTIVE_INCLUDE -> SvTokenKind.DIRECTIVE_INCLUDE
            SystemVerilogLexer.DIRECTIVE_TIMESCALE -> SvTokenKind.DIRECTIVE_TIMESCALE
            SystemVerilogLexer.DIRECTIVE_DEFAULT_NETTYPE -> SvTokenKind.DIRECTIVE_DEFAULT_NETTYPE
            SystemVerilogLexer.KW_MODULE -> SvTokenKind.KW_MODULE
            SystemVerilogLexer.KW_ENDMODULE -> SvTokenKind.KW_ENDMODULE
            SystemVerilogLexer.KW_PACKAGE -> SvTokenKind.KW_PACKAGE
            SystemVerilogLexer.KW_ENDPACKAGE -> SvTokenKind.KW_ENDPACKAGE
            SystemVerilogLexer.KW_PARAMETER -> SvTokenKind.KW_PARAMETER
            SystemVerilogLexer.KW_LOCALPARAM -> SvTokenKind.KW_LOCALPARAM
            SystemVerilogLexer.KW_TYPEDEF -> SvTokenKind.KW_TYPEDEF
            SystemVerilogLexer.KW_LOGIC -> SvTokenKind.KW_LOGIC
            SystemVerilogLexer.KW_WIRE -> SvTokenKind.KW_WIRE
            SystemVerilogLexer.KW_REG -> SvTokenKind.KW_REG
            SystemVerilogLexer.KW_BIT -> SvTokenKind.KW_BIT
            SystemVerilogLexer.KW_INT -> SvTokenKind.KW_INT
            SystemVerilogLexer.KW_INPUT -> SvTokenKind.KW_INPUT
            SystemVerilogLexer.KW_OUTPUT -> SvTokenKind.KW_OUTPUT
            SystemVerilogLexer.KW_INOUT -> SvTokenKind.KW_INOUT
            SystemVerilogLexer.KW_ASSIGN -> SvTokenKind.KW_ASSIGN
            SystemVerilogLexer.KW_ALWAYS -> SvTokenKind.KW_ALWAYS
            SystemVerilogLexer.KW_ALWAYS_FF -> SvTokenKind.KW_ALWAYS_FF
            SystemVerilogLexer.KW_ALWAYS_COMB -> SvTokenKind.KW_ALWAYS_COMB
            SystemVerilogLexer.KW_INITIAL -> SvTokenKind.KW_INITIAL
            SystemVerilogLexer.KW_GENERATE -> SvTokenKind.KW_GENERATE
            SystemVerilogLexer.KW_ENDGENERATE -> SvTokenKind.KW_ENDGENERATE
            SystemVerilogLexer.KW_BEGIN -> SvTokenKind.KW_BEGIN
            SystemVerilogLexer.KW_END -> SvTokenKind.KW_END
            SystemVerilogLexer.KW_IF -> SvTokenKind.KW_IF
            SystemVerilogLexer.KW_ELSE -> SvTokenKind.KW_ELSE
            SystemVerilogLexer.KW_CASE -> SvTokenKind.KW_CASE
            SystemVerilogLexer.KW_CASEZ -> SvTokenKind.KW_CASEZ
            SystemVerilogLexer.KW_CASEX -> SvTokenKind.KW_CASEX
            SystemVerilogLexer.KW_ENDCASE -> SvTokenKind.KW_ENDCASE
            SystemVerilogLexer.KW_DEFAULT -> SvTokenKind.KW_DEFAULT
            SystemVerilogLexer.KW_UNIQUE -> SvTokenKind.KW_UNIQUE
            SystemVerilogLexer.KW_POSEDGE -> SvTokenKind.KW_POSEDGE
            SystemVerilogLexer.KW_NEGEDGE -> SvTokenKind.KW_NEGEDGE
            SystemVerilogLexer.KW_OR -> SvTokenKind.KW_OR
            SystemVerilogLexer.KW_SIGNED -> SvTokenKind.KW_SIGNED
            SystemVerilogLexer.KW_UNSIGNED -> SvTokenKind.KW_UNSIGNED
            SystemVerilogLexer.LTEQ -> SvTokenKind.LTEQ
            SystemVerilogLexer.GTEQ -> SvTokenKind.GTEQ
            SystemVerilogLexer.EQEQ -> SvTokenKind.EQEQ
            SystemVerilogLexer.NEQ -> SvTokenKind.NEQ
            SystemVerilogLexer.ANDAND -> SvTokenKind.ANDAND
            SystemVerilogLexer.OROR -> SvTokenKind.OROR
            SystemVerilogLexer.LSHIFT -> SvTokenKind.LSHIFT
            SystemVerilogLexer.RSHIFT -> SvTokenKind.RSHIFT
            SystemVerilogLexer.PLUS -> SvTokenKind.PLUS
            SystemVerilogLexer.MINUS -> SvTokenKind.MINUS
            SystemVerilogLexer.STAR -> SvTokenKind.STAR
            SystemVerilogLexer.SLASH -> SvTokenKind.SLASH
            SystemVerilogLexer.PERCENT -> SvTokenKind.PERCENT
            SystemVerilogLexer.AMP -> SvTokenKind.AMP
            SystemVerilogLexer.PIPE -> SvTokenKind.PIPE
            SystemVerilogLexer.CARET -> SvTokenKind.CARET
            SystemVerilogLexer.TILDE -> SvTokenKind.TILDE
            SystemVerilogLexer.BANG -> SvTokenKind.BANG
            SystemVerilogLexer.LT -> SvTokenKind.LT
            SystemVerilogLexer.GT -> SvTokenKind.GT
            SystemVerilogLexer.EQ -> SvTokenKind.EQ
            SystemVerilogLexer.QUESTION -> SvTokenKind.QUESTION
            SystemVerilogLexer.COLON -> SvTokenKind.COLON
            SystemVerilogLexer.SEMI -> SvTokenKind.SEMI
            SystemVerilogLexer.COMMA -> SvTokenKind.COMMA
            SystemVerilogLexer.DOT -> SvTokenKind.DOT
            SystemVerilogLexer.HASH -> SvTokenKind.HASH
            SystemVerilogLexer.AT -> SvTokenKind.AT
            SystemVerilogLexer.LPAREN -> SvTokenKind.LPAREN
            SystemVerilogLexer.RPAREN -> SvTokenKind.RPAREN
            SystemVerilogLexer.LBRACK -> SvTokenKind.LBRACK
            SystemVerilogLexer.RBRACK -> SvTokenKind.RBRACK
            SystemVerilogLexer.LBRACE -> SvTokenKind.LBRACE
            SystemVerilogLexer.RBRACE -> SvTokenKind.RBRACE
            else -> error("Unsupported lexer token type ${token.type} (${token.text}) at ${token.line}:${token.charPositionInLine}")
        }
        val macroName = if (kind.directive == DirectiveKind.DEFINE || kind.directive == DirectiveKind.UNDEF) {
            defineName.find(token.text)?.groupValues?.get(1)
        } else {
            null
        }
        return SvToken(kind, token.text, token.line, token.charPositionInLine, macroName)
    }
}
