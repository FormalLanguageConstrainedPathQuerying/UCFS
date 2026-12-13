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

    fun and(left: Cond, right: Cond): Cond = andAll(listOf(left, right))

    fun or(left: Cond, right: Cond): Cond = orAll(listOf(left, right))

    fun andAll(conditions: Iterable<Cond>): Cond {
        val terms = LinkedHashSet<Cond>()
        for (condition in conditions) collectAndTerms(condition, terms)
        return simplifyAnd(terms)
    }

    fun orAll(conditions: Iterable<Cond>): Cond {
        val terms = LinkedHashSet<Cond>()
        for (condition in conditions) collectOrTerms(condition, terms)
        return simplifyOr(terms)
    }

    fun ite(condition: Cond, whenTrue: Cond, whenFalse: Cond): Cond = when {
        whenTrue == whenFalse -> whenTrue
        condition == Cond.True -> whenTrue
        condition == Cond.False -> whenFalse
        whenTrue == Cond.True && whenFalse == Cond.False -> condition
        whenTrue == Cond.False && whenFalse == Cond.True -> not(condition)
        else -> or(and(condition, whenTrue), and(not(condition), whenFalse))
    }

    private fun collectAndTerms(cond: Cond, out: MutableSet<Cond>) {
        when (cond) {
            is Cond.And -> {
                collectAndTerms(cond.left, out)
                collectAndTerms(cond.right, out)
            }

            else -> out.add(cond)
        }
    }

    private fun collectOrTerms(cond: Cond, out: MutableSet<Cond>) {
        when (cond) {
            is Cond.Or -> {
                collectOrTerms(cond.left, out)
                collectOrTerms(cond.right, out)
            }

            else -> out.add(cond)
        }
    }

    private fun simplifyAnd(input: Collection<Cond>): Cond {
        val terms = LinkedHashSet(input)
        if (Cond.False in terms) return Cond.False
        terms.remove(Cond.True)
        if (terms.isEmpty()) return Cond.True
        if (hasComplements(terms)) return Cond.False

        val absorbed = terms.filter { term ->
            terms.any { other -> other != term && hasDisjunct(term, other) }
        }
        if (absorbed.isNotEmpty()) {
            terms.removeAll(absorbed.toSet())
            return simplifyAnd(terms)
        }

        for (term in terms) {
            if (term !is Cond.Or) continue
            val removed = orOperands(term).filter { disjunct -> not(disjunct) in terms }
            if (removed.isNotEmpty()) {
                val next = LinkedHashSet(terms)
                next.remove(term)
                next.add(removeDisjuncts(term, removed.toSet()))
                return simplifyAnd(next)
            }
        }

        val factor = chooseFactor(commonDisjunctFactors(terms))
        if (factor != null) {
            val containing = terms.filter { hasDisjunct(it, factor) }
            val rest = terms.filterNot { hasDisjunct(it, factor) }
            val remainders = containing.map { withoutDisjunct(it, factor) }
            val next = LinkedHashSet(rest)
            next.add(or(factor, andAll(remainders)))
            return simplifyAnd(next)
        }

        return buildAnd(terms)
    }

    private fun simplifyOr(input: Collection<Cond>): Cond {
        val terms = LinkedHashSet(input)
        if (Cond.True in terms) return Cond.True
        terms.remove(Cond.False)
        if (terms.isEmpty()) return Cond.False
        if (hasComplements(terms)) return Cond.True

        val absorbed = terms.filter { term ->
            terms.any { other -> other != term && hasConjunct(term, other) }
        }
        if (absorbed.isNotEmpty()) {
            terms.removeAll(absorbed.toSet())
            return simplifyOr(terms)
        }

        for (term in terms) {
            if (term !is Cond.And) continue
            val removed = andOperands(term).filter { conjunct -> not(conjunct) in terms }
            if (removed.isNotEmpty()) {
                val next = LinkedHashSet(terms)
                next.remove(term)
                next.add(removeConjuncts(term, removed.toSet()))
                return simplifyOr(next)
            }
        }

        val factor = chooseFactor(commonConjunctFactors(terms))
        if (factor != null) {
            val containing = terms.filter { hasConjunct(it, factor) }
            val rest = terms.filterNot { hasConjunct(it, factor) }
            val remainders = containing.map { withoutConjunct(it, factor) }
            val next = LinkedHashSet(rest)
            next.add(and(factor, orAll(remainders)))
            return simplifyOr(next)
        }

        return buildOr(terms)
    }

    private fun hasComplements(terms: Set<Cond>): Boolean =
        terms.any { term -> term is Cond.Not && term.operand in terms }

    private fun hasDisjunct(cond: Cond, target: Cond): Boolean = when (cond) {
        is Cond.Or -> cond.left == target ||
            cond.right == target ||
            hasDisjunct(cond.left, target) ||
            hasDisjunct(cond.right, target)

        else -> false
    }

    private fun hasConjunct(cond: Cond, target: Cond): Boolean = when (cond) {
        is Cond.And -> cond.left == target ||
            cond.right == target ||
            hasConjunct(cond.left, target) ||
            hasConjunct(cond.right, target)

        else -> false
    }

    private fun orOperands(cond: Cond): Set<Cond> {
        val result = LinkedHashSet<Cond>()

        fun visit(current: Cond) {
            if (current !is Cond.Or) return
            result.add(current.left)
            result.add(current.right)
            visit(current.left)
            visit(current.right)
        }

        visit(cond)
        return result
    }

    private fun andOperands(cond: Cond): Set<Cond> {
        val result = LinkedHashSet<Cond>()

        fun visit(current: Cond) {
            if (current !is Cond.And) return
            result.add(current.left)
            result.add(current.right)
            visit(current.left)
            visit(current.right)
        }

        visit(cond)
        return result
    }

    private fun removeDisjuncts(cond: Cond, targets: Set<Cond>): Cond {
        if (cond in targets) return Cond.False
        return when (cond) {
            is Cond.Or -> or(removeDisjuncts(cond.left, targets), removeDisjuncts(cond.right, targets))
            else -> cond
        }
    }

    private fun removeConjuncts(cond: Cond, targets: Set<Cond>): Cond {
        if (cond in targets) return Cond.True
        return when (cond) {
            is Cond.And -> and(removeConjuncts(cond.left, targets), removeConjuncts(cond.right, targets))
            else -> cond
        }
    }

    private fun withoutDisjunct(cond: Cond, target: Cond): Cond =
        removeDisjuncts(cond, setOf(target))

    private fun withoutConjunct(cond: Cond, target: Cond): Cond =
        removeConjuncts(cond, setOf(target))

    private fun commonDisjunctFactors(terms: Collection<Cond>): Map<Cond, Int> {
        val counts = HashMap<Cond, Int>()
        for (term in terms) {
            for (factor in orOperands(term)) {
                counts.merge(factor, 1, Int::plus)
            }
        }
        return counts
    }

    private fun commonConjunctFactors(terms: Collection<Cond>): Map<Cond, Int> {
        val counts = HashMap<Cond, Int>()
        for (term in terms) {
            for (factor in andOperands(term)) {
                counts.merge(factor, 1, Int::plus)
            }
        }
        return counts
    }

    private fun chooseFactor(counts: Map<Cond, Int>): Cond? =
        counts.entries
            .asSequence()
            .filter { it.value >= 2 }
            .sortedWith(
                compareByDescending<Map.Entry<Cond, Int>> { it.value }
                    .thenBy { stableKey(it.key) }
            )
            .map { it.key }
            .firstOrNull()

    private fun buildAnd(terms: Collection<Cond>): Cond {
        if (terms.isEmpty()) return Cond.True
        val sorted = terms.sortedBy(::stableKey)
        var result = sorted.first()
        for (index in 1 until sorted.size) {
            val (first, second) = ordered(result, sorted[index])
            result = intern(Cond.And(first, second))
        }
        return result
    }

    private fun buildOr(terms: Collection<Cond>): Cond {
        if (terms.isEmpty()) return Cond.False
        val sorted = terms.sortedBy(::stableKey)
        var result = sorted.first()
        for (index in 1 until sorted.size) {
            val (first, second) = ordered(result, sorted[index])
            result = intern(Cond.Or(first, second))
        }
        return result
    }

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
