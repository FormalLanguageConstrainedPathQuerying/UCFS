package org.ucfs.sv

import org.ucfs.sppf.writeSppfToDot
import java.nio.file.Files
import java.nio.file.Path
import kotlin.system.exitProcess

private data class CliOptions(
    val file: Path?,
    val configs: List<Map<String, Boolean>>,
    val allConfigs: Boolean,
    val emitDot: Boolean,
    val artifactsDir: Path?,
    val showConditions: Boolean,
)

fun main(args: Array<String>) {
    val options = parseOptions(args)
    if (options.file == null) {
        runDemo(options)
    } else {
        runFile(options)
    }
}

private fun runFile(options: CliOptions) {
    val file = resolveInputFile(options.file!!)
    val parsed = ConditionalSvParser().parseFile(file)
    println("file: $file")
    println("guard: ${parsed.guard}")
    println("variables: ${parsed.variables.sorted().joinToString(", ")}")

    if (options.emitDot) {
        val dotName = "${file.fileName}.sppf.dot"
        writeSppfToDot(parsed.parseRoots, dotName, "conditional SPPF for ${file.fileName}")
        println("SPPF DOT: gen/sppf/$dotName")
    }

    if (options.artifactsDir != null) {
        val outputDirectory = resolveOutputDirectory(options.artifactsDir)
        val written = ArtifactWriter().write(
            parsed = parsed,
            source = Files.readString(file),
            sourceName = file.fileName.toString(),
            configs = options.configs,
            directory = outputDirectory,
            showConditions = options.showConditions,
        )
        println("artifacts: $outputDirectory")
        written.forEach { println("  ${it.fileName}") }
        return
    }

    if (options.allConfigs) {
        printAllConfigs(parsed)
    } else {
        for (config in options.configs) {
            val tokens = parsed.extract(config)
            if (tokens == null) {
                println("no parse for configuration ${formatConfig(config)}")
                exitProcess(1)
            }
            if (options.configs.size > 1) {
                println("config: ${formatConfig(config)}")
            }
            println("active tokens (${tokens.size}): ${tokens.joinToString(" ")}")
        }
    }
}

private fun runDemo(options: CliOptions) {
    val directory = findExamplesDirectory()
    for (index in 1..5) {
        val file = directory.resolve("example_$index.sv")
        val parsed = ConditionalSvParser().parseFile(file)
        println()
        println("=== ${file.fileName} ===")
        println("guard: ${parsed.guard}")
        println("variables: ${parsed.variables.sorted().joinToString(", ")}")

        if (options.emitDot) {
            val dotName = "${file.fileName}.sppf.dot"
            writeSppfToDot(parsed.parseRoots, dotName, "conditional SPPF for ${file.fileName}")
            println("SPPF DOT: gen/sppf/$dotName")
        }

        val configurations = allConfigurations(parsed.variables)
        val extracted = configurations.mapNotNull { config ->
            parsed.extract(config)?.let { config to it }
        }
        extracted.forEach { (config, tokens) ->
            println("${formatConfig(config)} -> ${summarize(tokens)}")
        }
        println("${extracted.size}/${configurations.size} configurations parsed, " +
            "${extracted.map { it.second }.distinct().size} distinct token streams")
    }
}

private fun printAllConfigs(parsed: ParsedConditionalFile) {
    val configurations = allConfigurations(parsed.variables)
    val extracted = configurations.mapNotNull { config ->
        parsed.extract(config)?.let { config to it }
    }
    extracted.forEach { (config, tokens) ->
        println("${formatConfig(config)} -> ${tokens.joinToString(" ")}")
    }
    println("${extracted.size}/${configurations.size} configurations parsed, " +
        "${extracted.map { it.second }.distinct().size} distinct token streams")
}

private fun summarize(tokens: List<String>, limit: Int = 24): String {
    val prefix = tokens.take(limit).joinToString(" ")
    return if (tokens.size <= limit) prefix else "$prefix ... (${tokens.size} tokens)"
}

private fun allConfigurations(variables: Set<String>): List<Map<String, Boolean>> {
    val names = variables.sorted()
    if (names.size > 16) {
        error("Refusing to enumerate ${names.size} variables; pass --config explicitly")
    }
    if (names.isEmpty()) return listOf(emptyMap())
    val count = 1 shl names.size
    return (0 until count).map { mask ->
        names.withIndex().associate { (index, name) -> name to ((mask shr index) and 1 == 1) }
    }
}

private fun formatConfig(config: Map<String, Boolean>): String {
    if (config.isEmpty()) return "<empty>"
    return config.toSortedMap().entries.joinToString(",") { (name, value) ->
        "$name=${if (value) "1" else "0"}"
    }
}

private fun parseOptions(args: Array<String>): CliOptions {
    var file: Path? = null
    val configs = ArrayList<Map<String, Boolean>>()
    var allConfigs = false
    var emitDot = false
    var artifactsDir: Path? = null
    var showConditions = false
    var index = 0
    while (index < args.size) {
        when (val arg = args[index]) {
            "--file" -> {
                file = Path.of(requireValue(args, ++index, "--file"))
            }

            "--config" -> {
                configs.add(parseConfig(requireValue(args, ++index, "--config")))
            }

            "--artifacts-dir" -> {
                artifactsDir = Path.of(requireValue(args, ++index, "--artifacts-dir"))
            }

            "--all-configs" -> allConfigs = true
            "--emit-dot" -> emitDot = true
            "--show-conditions" -> showConditions = true
            "--help", "-h" -> {
                printUsage()
                exitProcess(0)
            }

            else -> error("Unknown argument: $arg")
        }
        index++
    }
    if (allConfigs && file == null) {
        error("--all-configs requires --file")
    }
    if (artifactsDir != null && file == null) {
        error("--artifacts-dir requires --file")
    }
    if (allConfigs && artifactsDir != null) {
        error("--all-configs cannot be combined with --artifacts-dir")
    }
    if (showConditions && artifactsDir == null) {
        error("--show-conditions requires --artifacts-dir")
    }
    if (configs.isEmpty()) {
        configs.add(emptyMap())
    }
    return CliOptions(file, configs, allConfigs, emitDot, artifactsDir, showConditions)
}

private fun requireValue(args: Array<String>, index: Int, option: String): String =
    args.getOrNull(index) ?: error("$option requires a value")

private fun parseConfig(value: String): Map<String, Boolean> {
    if (value.isBlank()) return emptyMap()
    return value.split(",").associate { entry ->
        val pieces = entry.split("=", limit = 2)
        if (pieces.size != 2) error("Invalid config entry '$entry'; expected NAME=0 or NAME=1")
        val name = pieces[0].trim()
        val enabled = when (pieces[1].trim().lowercase()) {
            "1", "true", "yes", "on" -> true
            "0", "false", "no", "off" -> false
            else -> error("Invalid value in config entry '$entry'")
        }
        name to enabled
    }
}

private fun resolveInputFile(file: Path): Path {
    if (Files.exists(file)) return file
    val root = findProjectRoot()
    val fromRoot = root.resolve(file)
    return if (Files.exists(fromRoot)) fromRoot else file
}

private fun resolveOutputDirectory(directory: Path): Path =
    if (directory.isAbsolute) directory else findProjectRoot().resolve(directory)

private fun findProjectRoot(): Path {
    var directory = Path.of(System.getProperty("user.dir")).toAbsolutePath()
    while (!Files.exists(directory.resolve("sv_examples"))) {
        directory = directory.parent ?: error("Could not find project root")
    }
    return directory
}

private fun findExamplesDirectory(): Path = findProjectRoot().resolve("sv_examples")

private fun printUsage() {
    println(
        """
        Usage:
          sv-demo [--emit-dot]
          sv-demo --file <path> [--config A=1,B=0] [--all-configs] [--emit-dot]
          sv-demo --file <path> --artifacts-dir <dir> [--config A=1,B=0 ...] [--show-conditions]
        """.trimIndent()
    )
}
