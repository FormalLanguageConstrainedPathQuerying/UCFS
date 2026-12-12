package org.ucfs.sv.condition

sealed interface Cond {
    data object True : Cond
    data object False : Cond
    data class Var(val name: String) : Cond
    data class Not(val operand: Cond) : Cond
    data class And(val left: Cond, val right: Cond) : Cond
    data class Or(val left: Cond, val right: Cond) : Cond
}

fun Cond.vars(): Set<String> = when (this) {
    Cond.True, Cond.False -> emptySet()
    is Cond.Var -> setOf(name)
    is Cond.Not -> operand.vars()
    is Cond.And -> left.vars() + right.vars()
    is Cond.Or -> left.vars() + right.vars()
}

fun Cond.evaluate(config: Map<String, Boolean>): Boolean = when (this) {
    Cond.True -> true
    Cond.False -> false
    is Cond.Var -> config[name] ?: false
    is Cond.Not -> !operand.evaluate(config)
    is Cond.And -> left.evaluate(config) && right.evaluate(config)
    is Cond.Or -> left.evaluate(config) || right.evaluate(config)
}

fun Cond.evaluatePartial(config: Map<String, Boolean>): Boolean? = when (this) {
    Cond.True -> true
    Cond.False -> false
    is Cond.Var -> config[name]
    is Cond.Not -> operand.evaluatePartial(config)?.not()
    is Cond.And -> {
        val leftValue = left.evaluatePartial(config)
        val rightValue = right.evaluatePartial(config)
        when {
            leftValue == false || rightValue == false -> false
            leftValue == true && rightValue == true -> true
            else -> null
        }
    }
    is Cond.Or -> {
        val leftValue = left.evaluatePartial(config)
        val rightValue = right.evaluatePartial(config)
        when {
            leftValue == true || rightValue == true -> true
            leftValue == false && rightValue == false -> false
            else -> null
        }
    }
}

fun Cond.isSatisfiable(): Boolean {
    val variables = vars().sorted()
    val assignment = HashMap<String, Boolean>()

    fun search(index: Int): Boolean {
        when (evaluatePartial(assignment)) {
            false -> return false
            true -> return true
            null -> Unit
        }
        if (index == variables.size) return false
        val variable = variables[index]

        assignment[variable] = true
        if (search(index + 1)) return true
        assignment[variable] = false
        if (search(index + 1)) return true
        assignment.remove(variable)
        return false
    }

    return search(0)
}

fun Cond.isContradiction(): Boolean = !isSatisfiable()

fun Cond.toDot(): String {
    val sb = StringBuilder()
    sb.appendLine("digraph cond {")
    val visited = HashSet<Cond>()
    var nextId = 0
    val ids = HashMap<Cond, Int>()

    fun id(cond: Cond): Int = ids.getOrPut(cond) { nextId++ }

    fun visit(cond: Cond) {
        if (!visited.add(cond)) return
        val current = id(cond)
        when (cond) {
            Cond.True, Cond.False -> sb.appendLine("n$current [label=\"${cond}\", shape=ellipse];")
            is Cond.Var -> sb.appendLine("n$current [label=\"${cond.name}\", shape=box];")
            is Cond.Not -> {
                sb.appendLine("n$current [label=\"not\", shape=circle];")
                sb.appendLine("n$current -> n${id(cond.operand)};")
                visit(cond.operand)
            }
            is Cond.And -> {
                sb.appendLine("n$current [label=\"and\", shape=circle];")
                sb.appendLine("n$current -> n${id(cond.left)};")
                sb.appendLine("n$current -> n${id(cond.right)};")
                visit(cond.left)
                visit(cond.right)
            }
            is Cond.Or -> {
                sb.appendLine("n$current [label=\"or\", shape=circle];")
                sb.appendLine("n$current -> n${id(cond.left)};")
                sb.appendLine("n$current -> n${id(cond.right)};")
                visit(cond.left)
                visit(cond.right)
            }
        }
    }

    visit(this)
    sb.appendLine("}")
    return sb.toString()
}
