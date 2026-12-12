package org.ucfs.sv

import org.ucfs.sv.lexer.DirectiveKind
import org.ucfs.sv.lexer.SvLexer
import org.ucfs.sv.lexer.SvToken
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class EndToEndConditionalParsingTest {
    private val parser = ConditionalSvParser()
    private val lexer = SvLexer()

    private fun examplesDirectory(): Path {
        var directory = Path.of(System.getProperty("user.dir")).toAbsolutePath()
        while (!Files.exists(directory.resolve("sv_examples"))) {
            directory = directory.parent ?: error("Could not find sv_examples directory")
        }
        return directory.resolve("sv_examples")
    }

    private fun allConfigurations(variables: Set<String>): List<Map<String, Boolean>> {
        val names = variables.sorted()
        if (names.isEmpty()) return listOf(emptyMap())
        return (0 until (1 shl names.size)).map { mask ->
            names.withIndex().associate { (index, name) -> name to ((mask shr index) and 1 == 1) }
        }
    }

    private fun referenceTokens(source: String, initialConfig: Map<String, Boolean>): List<String> {
        class Frame(val parentActive: Boolean) {
            var branchTaken = false
            var elseSeen = false
        }

        val macros = initialConfig.toMutableMap()
        val stack = ArrayDeque<Frame>()
        val result = ArrayList<String>()
        var active = true

        fun enabled(name: String?): Boolean {
            requireNotNull(name) { "Missing macro name" }
            return macros[name] ?: false
        }

        val tokens: List<SvToken> = lexer.lex(source)
        var index = 0
        while (index < tokens.size) {
            val token = tokens[index]
            when (token.kind.directive) {
                DirectiveKind.IFDEF, DirectiveKind.IFNDEF -> {
                    val name = tokens.getOrNull(++index)?.text
                    val defined = enabled(name)
                    val condition = if (token.kind.directive == DirectiveKind.IFDEF) defined else !defined
                    val frame = Frame(active)
                    frame.branchTaken = active && condition
                    stack.addLast(frame)
                    active = active && condition
                }

                DirectiveKind.ELSIF -> {
                    val name = tokens.getOrNull(++index)?.text
                    val frame = stack.lastOrNull() ?: error("`elsif without `ifdef")
                    check(!frame.elseSeen) { "`elsif after `else" }
                    val take = frame.parentActive && !frame.branchTaken && enabled(name)
                    if (take) frame.branchTaken = true
                    active = take
                }

                DirectiveKind.ELSE -> {
                    val frame = stack.lastOrNull() ?: error("`else without `ifdef")
                    check(!frame.elseSeen) { "duplicate `else" }
                    frame.elseSeen = true
                    val take = frame.parentActive && !frame.branchTaken
                    frame.branchTaken = true
                    active = take
                }

                DirectiveKind.ENDIF -> {
                    val frame = stack.removeLastOrNull() ?: error("`endif without `ifdef")
                    active = frame.parentActive
                }

                DirectiveKind.DEFINE -> {
                    val name = token.macroName ?: error("Malformed `define")
                    if (active) macros[name] = true
                }

                DirectiveKind.UNDEF -> {
                    val name = token.macroName ?: error("Malformed `undef")
                    if (active) macros[name] = false
                }

                DirectiveKind.INCLUDE,
                DirectiveKind.TIMESCALE,
                DirectiveKind.DEFAULT_NETTYPE -> Unit

                null -> if (active) result.add(token.text)
            }
            index++
        }
        check(stack.isEmpty()) { "Unclosed `ifdef" }
        return result
    }

    @Test
    fun `extraction matches an independent reference preprocessor for every configuration`() {
        for (example in 1..5) {
            val file = examplesDirectory().resolve("example_$example.sv")
            val source = Files.readString(file)
            val parsed = parser.parse(source)
            val configurations = allConfigurations(parsed.variables)
            assertTrue(configurations.size > 1, "Expected conditional variables in $file")

            for (config in configurations) {
                val expected = referenceTokens(source, config)
                val actual = parsed.extract(config)
                assertNotNull(actual, "No parse for ${file.fileName} with $config")
                assertEquals(expected, actual, "Mismatch for ${file.fileName} with $config")
            }
        }
    }

    @Test
    fun `all configurations reuse one shared parse forest`() {
        val source = Files.readString(examplesDirectory().resolve("example_1.sv"))
        val parsed = parser.parse(source)
        val rootsBefore = parsed.parseRoots.toList()

        for (config in allConfigurations(parsed.variables)) {
            assertNotNull(parsed.extract(config))
        }

        assertEquals(rootsBefore, parsed.parseRoots.toList())
    }
}
