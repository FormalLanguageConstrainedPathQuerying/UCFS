package org.ucfs.parser

import org.ucfs.input.ILabel
import org.ucfs.parser.context.Context
import org.ucfs.rsm.RsmEdge
import org.ucfs.rsm.RsmState
import org.ucfs.rsm.symbol.ITerminal
import org.ucfs.rsm.symbol.Nonterminal
import org.ucfs.rsm.symbol.Symbol
import org.ucfs.sppf.node.InputRange
import org.ucfs.sppf.node.LeafSppfNode
import org.ucfs.sppf.node.Range
import org.ucfs.sppf.node.RangeSppfNode
import org.ucfs.sppf.node.RsmRange
import java.util.ArrayDeque
import java.util.IdentityHashMap

/** Evaluates GLL reachability using call continuations and endpoint pairs. */
internal class CompactReachabilityParser<V, L : ILabel>(private val context: Context<V, L>) {
    private class Call<V>(val start: RsmState, val origin: V) {
        val callers = HashSet<Continuation<V>>()
        val ends = HashSet<V>()
    }

    private data class Continuation<V>(val caller: Call<V>, val returnState: RsmState)
    private data class Descriptor<V>(val position: V, val call: Call<V>, val state: RsmState)

    private val input = context.input
    private val calls = HashMap<RsmState, MutableMap<V, Call<V>>>()
    private val scheduled = HashSet<Descriptor<V>>()
    private val queue = ArrayDeque<Descriptor<V>>()
    private val results = HashSet<Pair<V, V>>()
    private val terminalTransitions = IdentityHashMap<RsmState, Map<Symbol, RsmEdge>>()
    private val returnLookahead = IdentityHashMap<RsmState, MutableMap<V, Boolean>>()

    fun parse(): Set<RangeSppfNode<V>> {
        for (start in input.getInputStartVertices()) call(context.fictiveStartState, start)
        while (queue.isNotEmpty()) {
            val descriptor = queue.removeLast()
            if (descriptor.state.isFinal) complete(descriptor)
            followEdges(descriptor)
        }
        return ReachableRanges(results, RsmRange(context.fictiveStartState, context.fictiveFinalState))
    }

    private fun enqueue(position: V, call: Call<V>, state: RsmState) {
        val descriptor = Descriptor(position, call, state)
        if (scheduled.add(descriptor)) queue.addLast(descriptor)
    }

    private fun call(start: RsmState, origin: V): Call<V> {
        val byOrigin = calls.getOrPut(start) { HashMap() }
        return byOrigin.getOrPut(origin) {
            Call(start, origin).also { enqueue(origin, it, start) }
        }
    }

    private fun complete(descriptor: Descriptor<V>) {
        val end = descriptor.position
        val call = descriptor.call
        if (call.start == context.fictiveStartState && descriptor.state == context.fictiveFinalState &&
            call.origin in input.getInputStartVertices()
        ) {
            results.add(call.origin to end)
        }
        if (call.ends.add(end)) {
            for ((caller, returnState) in call.callers) resume(end, caller, returnState)
        }
    }

    private fun resume(end: V, caller: Call<V>, returnState: RsmState) {
        if (canContinue(returnState, end)) enqueue(end, caller, returnState)
    }

    private fun canContinue(state: RsmState, position: V): Boolean {
        if (state.isFinal || state.nonterminalEdgesStorage.isNotEmpty()) return true
        if (state.terminalEdgesStorage.isEmpty()) return false

        return returnLookahead.getOrPut(state) { HashMap() }.getOrPut(position) {
            input.getEdges(position).any { matchTerminal(state, it.label.terminal) != null }
        }
    }

    private fun matchTerminal(state: RsmState, terminal: ITerminal?): RsmEdge? {
        if (terminal == null) return null
        val transitions = terminalTransitions.getOrPut(state) {
            val index = HashMap<Symbol, RsmEdge>(state.terminalEdgesStorage.size * 2)
            for (edge in state.terminalEdgesStorage) index.putIfAbsent(edge.symbol, edge)
            index
        }
        return transitions[terminal]
    }

    private fun followEdges(descriptor: Descriptor<V>) {
        if (descriptor.state.terminalEdgesStorage.isNotEmpty()) {
            for (inputEdge in input.getEdges(descriptor.position)) {
                val transition = matchTerminal(descriptor.state, inputEdge.label.terminal)
                if (transition != null) {
                    enqueue(inputEdge.targetVertex, descriptor.call, transition.destinationState)
                }
            }
        }
        for (edge in descriptor.state.nonterminalEdgesStorage) {
            val callee = call((edge.symbol as Nonterminal).startState, descriptor.position)
            val continuation = Continuation(descriptor.call, edge.destinationState)
            if (callee.callers.add(continuation)) {
                for (end in callee.ends) resume(end, continuation.caller, continuation.returnState)
            }
        }
    }

    private class ReachableRanges<V>(
        private val pairs: Set<Pair<V, V>>,
        private val rsmRange: RsmRange
    ) : AbstractSet<RangeSppfNode<V>>() {
        override val size: Int get() = pairs.size

        override fun iterator(): Iterator<RangeSppfNode<V>> {
            val pairsIterator = pairs.iterator()
            return object : Iterator<RangeSppfNode<V>> {
                override fun hasNext(): Boolean = pairsIterator.hasNext()

                override fun next(): RangeSppfNode<V> {
                    val (from, to) = pairsIterator.next()
                    return LeafSppfNode(InputRange(from, to), rsmRange, Range)
                }
            }
        }

        override fun contains(element: RangeSppfNode<V>): Boolean {
            if (element !is LeafSppfNode || element.type != Range || element.rsmRange != rsmRange) return false
            val range = element.inputRange ?: return false
            return (range.from to range.to) in pairs
        }
    }
}
