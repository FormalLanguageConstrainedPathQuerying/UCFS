package org.ucfs.sv.condition

class ConditionFactory {
    private val interned = HashMap<Cond, Cond>()

    private fun intern(cond: Cond): Cond = interned.getOrPut(cond) { cond }

    fun variable(name: String): Cond = intern(Cond.Var(name))

    fun not(cond: Cond): Cond = when (cond) {
        Cond.True -> Cond.False
        Cond.False -> Cond.True
        is Cond.Not -> cond.operand
        else -> intern(Cond.Not(cond))
    }

    fun and(left: Cond, right: Cond): Cond {
        return when {
            left == Cond.False || right == Cond.False -> Cond.False
            left == Cond.True -> right
            right == Cond.True -> left
            left == right -> left
            left is Cond.Not && left.operand == right -> Cond.False
            right is Cond.Not && right.operand == left -> Cond.False
            else -> {
                val (first, second) = ordered(left, right)
                intern(Cond.And(first, second))
            }
        }
    }

    fun or(left: Cond, right: Cond): Cond {
        return when {
            left == Cond.True || right == Cond.True -> Cond.True
            left == Cond.False -> right
            right == Cond.False -> left
            left == right -> left
            left is Cond.Not && left.operand == right -> Cond.True
            right is Cond.Not && right.operand == left -> Cond.True
            else -> {
                val (first, second) = ordered(left, right)
                intern(Cond.Or(first, second))
            }
        }
    }

    fun andAll(conditions: Iterable<Cond>): Cond =
        conditions.fold<Cond, Cond>(Cond.True) { acc, condition -> and(acc, condition) }

    fun orAll(conditions: Iterable<Cond>): Cond =
        conditions.fold<Cond, Cond>(Cond.False) { acc, condition -> or(acc, condition) }

    private fun ordered(left: Cond, right: Cond): Pair<Cond, Cond> =
        if (stableKey(left) <= stableKey(right)) left to right else right to left

    private fun stableKey(cond: Cond): String = when (cond) {
        Cond.True -> "0"
        Cond.False -> "1"
        is Cond.Var -> "2:${cond.name}"
        is Cond.Not -> "3:${stableKey(cond.operand)}"
        is Cond.And -> "4:${stableKey(cond.left)}:${stableKey(cond.right)}"
        is Cond.Or -> "5:${stableKey(cond.left)}:${stableKey(cond.right)}"
    }
}
