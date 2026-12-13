package org.ucfs.sv

import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ArtifactWriterTest {
    private val source = """
        module m;
        `ifdef A
        logic x;
        `else
        wire x;
        `endif
        endmodule
    """.trimIndent()

    private fun writeArtifacts(showConditions: Boolean): Pair<Path, List<Path>> {
        val parsed = ConditionalSvParser().parse(source)
        val directory = Files.createTempDirectory("sv-artifacts")
        val written = ArtifactWriter().write(
            parsed = parsed,
            source = source,
            sourceName = "test.sv",
            configs = listOf(mapOf("A" to true), mapOf("A" to false)),
            directory = directory,
            showConditions = showConditions,
        )
        return directory to written
    }

    @Test
    fun `writes conditional graph forest and extracted tree artifacts`() {
        val (directory, written) = writeArtifacts(showConditions = false)

        val names = written.map { it.fileName.toString() }.toSet()
        assertEquals(
            setOf(
                "lexer_tokens.dot",
                "input_graph.dot",
                "sppf_full.dot",
                "extracted_A_1.dot",
                "extracted_A_0.dot",
                "manifest.txt",
                "README.md",
            ),
            names,
        )
        assertTrue(written.all { Files.size(it) > 0 })
        assertFalse(Files.readString(directory.resolve("input_graph.dot")).contains("[A]"))
        assertFalse(Files.readString(directory.resolve("extracted_A_1.dot")).contains("[A]"))
        assertContains(Files.readString(directory.resolve("manifest.txt")), "show_conditions: false")
    }

    @Test
    fun `propagates the show conditions option to dot files`() {
        val (directory, _) = writeArtifacts(showConditions = true)

        assertContains(Files.readString(directory.resolve("input_graph.dot")), "[A]")
        assertContains(Files.readString(directory.resolve("extracted_A_1.dot")), "[A]")
        assertContains(Files.readString(directory.resolve("manifest.txt")), "show_conditions: true")
    }
}
