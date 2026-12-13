package org.ucfs.sv.preprocess

import org.ucfs.sv.condition.Cond
import org.ucfs.sv.condition.ConditionFactory
import org.ucfs.sv.condition.vars
import org.ucfs.sv.lexer.DirectiveKind
import org.ucfs.sv.lexer.SvLexer
import org.ucfs.sv.lexer.SvToken
import org.ucfs.sv.lexer.SvTokenKind

class DirectiveAstBuilder(
    private val factory: ConditionFactory = ConditionFactory(),
) {
    private data class BranchDraft(
        val guard: Cond,
        val env: Map<String, Cond>,
        val items: List<SvNode>,
    )

    private class Frame(
        val parentCond: Cond,
        val parentEnv: Map<String, Cond>,
        var currentGuard: Cond,
        var currentEnv: Map<String, Cond>,
        var currentItems: MutableList<SvNode>,
        val selectors: MutableList<Cond>,
        val branchDrafts: MutableList<BranchDraft>,
        var elseSeen: Boolean,
    )

    fun build(source: String): ConditionalAst = build(SvLexer().lex(source))

    fun build(tokens: List<SvToken>): ConditionalAst {
        val stack = ArrayDeque<Frame>()
        val rootItems = ArrayList<SvNode>()
        var rootEnv = emptyMap<String, Cond>()
        var rootCond: Cond = Cond.True

        fun currentItems(): MutableList<SvNode> =
            if (stack.isEmpty()) rootItems else stack.last().currentItems

        fun currentEnv(): Map<String, Cond> =
            if (stack.isEmpty()) rootEnv else stack.last().currentEnv

        fun currentCond(): Cond =
            if (stack.isEmpty()) rootCond else stack.last().currentGuard

        fun lookup(env: Map<String, Cond>, parentEnv: Map<String, Cond>, name: String): Cond =
            env[name] ?: parentEnv[name] ?: factory.variable(name)

        fun completeBranch(frame: Frame) {
            frame.branchDrafts.add(
                BranchDraft(
                    guard = frame.currentGuard,
                    env = frame.currentEnv,
                    items = frame.currentItems,
                )
            )
        }

        fun startBranch(
            frame: Frame,
            guard: Cond,
            selector: Cond? = null,
        ) {
            frame.currentGuard = guard
            frame.currentEnv = frame.parentEnv.toMap()
            frame.currentItems = ArrayList()
            if (selector != null) frame.selectors.add(selector)
        }

        fun negatedSelectors(frame: Frame): Cond =
            factory.andAll(frame.selectors.map { factory.not(it) })

        fun mergedValue(frame: Frame, branchValues: List<Cond>): Cond {
            require(branchValues.size == frame.selectors.size + 1)
            var result = branchValues.last()
            for (index in frame.selectors.indices.reversed()) {
                result = factory.ite(frame.selectors[index], branchValues[index], result)
            }
            return result
        }

        fun finishFrame(frame: Frame): ConditionalBlock {
            completeBranch(frame)
            if (!frame.elseSeen) {
                frame.branchDrafts.add(
                    BranchDraft(
                        guard = factory.and(frame.parentCond, negatedSelectors(frame)),
                        env = frame.parentEnv,
                        items = emptyList(),
                    )
                )
            }

            val allNames = buildSet {
                addAll(frame.parentEnv.keys)
                frame.branchDrafts.forEach { addAll(it.env.keys) }
                frame.selectors.forEach { addAll(it.vars()) }
            }
            val mergedEnv = allNames.associateWith { name ->
                val branchValues = frame.branchDrafts.map { draft ->
                    lookup(draft.env, frame.parentEnv, name)
                }
                factory.and(frame.parentCond, mergedValue(frame, branchValues))
            }

            val block = ConditionalBlock(
                frame.branchDrafts.map { ConditionalBranch(it.guard, it.items) }
            )

            if (stack.isNotEmpty()) {
                stack.last().currentEnv = mergedEnv
                stack.last().currentItems.add(block)
            } else {
                rootEnv = mergedEnv
                rootItems.add(block)
            }
            return block
        }

        var index = 0
        while (index < tokens.size) {
            val token = tokens[index]
            when (token.kind.directive) {
                DirectiveKind.IFDEF, DirectiveKind.IFNDEF -> {
                    val macroToken = tokens.getOrNull(++index)
                        ?: error("Missing macro name after ${token.text} at line ${token.line}")
                    val macroName = macroToken.text
                    val parentCond = currentCond()
                    val parentEnv = currentEnv()
                    val macro = lookup(parentEnv, emptyMap(), macroName)
                    val selector = if (token.kind.directive == DirectiveKind.IFDEF) {
                        macro
                    } else {
                        factory.not(macro)
                    }
                    val frame = Frame(
                        parentCond = parentCond,
                        parentEnv = parentEnv,
                        currentGuard = factory.and(parentCond, selector),
                        currentEnv = parentEnv.toMap(),
                        currentItems = ArrayList(),
                        selectors = mutableListOf(selector),
                        branchDrafts = ArrayList(),
                        elseSeen = false,
                    )
                    stack.addLast(frame)
                }

                DirectiveKind.ELSIF -> {
                    val frame = stack.lastOrNull()
                        ?: error("`elsif without matching `ifdef at line ${token.line}")
                    if (frame.elseSeen) {
                        error("`elsif after `else at line ${token.line}")
                    }
                    val macroToken = tokens.getOrNull(++index)
                        ?: error("Missing macro name after `elsif at line ${token.line}")
                    completeBranch(frame)
                    val macro = lookup(frame.parentEnv, emptyMap(), macroToken.text)
                    val guard = factory.and(
                        frame.parentCond,
                        factory.and(negatedSelectors(frame), macro),
                    )
                    startBranch(frame, guard, selector = macro)
                }

                DirectiveKind.ELSE -> {
                    val frame = stack.lastOrNull()
                        ?: error("`else without matching `ifdef at line ${token.line}")
                    if (frame.elseSeen) {
                        error("duplicate `else at line ${token.line}")
                    }
                    completeBranch(frame)
                    val guard = factory.and(frame.parentCond, negatedSelectors(frame))
                    frame.elseSeen = true
                    startBranch(frame, guard)
                }

                DirectiveKind.ENDIF -> {
                    val frame = stack.removeLastOrNull()
                        ?: error("`endif without matching `ifdef at line ${token.line}")
                    finishFrame(frame)
                }

                DirectiveKind.DEFINE -> {
                    val name = token.macroName
                        ?: error("Malformed `define at line ${token.line}: ${token.text}")
                    val newEnv = currentEnv().toMutableMap()
                    newEnv[name] = Cond.True
                    if (stack.isEmpty()) rootEnv = newEnv else stack.last().currentEnv = newEnv
                }

                DirectiveKind.UNDEF -> {
                    val name = token.macroName
                        ?: error("Malformed `undef at line ${token.line}: ${token.text}")
                    val newEnv = currentEnv().toMutableMap()
                    newEnv[name] = Cond.False
                    if (stack.isEmpty()) rootEnv = newEnv else stack.last().currentEnv = newEnv
                }

                DirectiveKind.INCLUDE,
                DirectiveKind.TIMESCALE,
                DirectiveKind.DEFAULT_NETTYPE -> Unit

                null -> {
                    currentItems().add(TokenNode(token, currentCond()))
                }
            }
            index++
        }

        if (stack.isNotEmpty()) {
            error("Unclosed `ifdef/`ifndef at line ${stack.last().selectors.firstOrNull()}")
        }

        return ConditionalAst(rootItems)
    }
}
