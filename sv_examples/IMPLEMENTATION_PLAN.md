# Conditional SystemVerilog Parsing Demo — Implementation Plan

## Goal

Demonstrate parsing of SystemVerilog files containing `ifdef / `ifndef / `elsif /
`else / `endif conditional compilation directives with UCFS. Conditional
branches are lowered into an edge-labelled directed graph; one shared SPPF is
built; each concrete macro configuration is extracted from that SPPF.

Demo inputs live in `sv_examples/*.sv`.

## Locked decisions

- **Lexer**: ANTLR4 minimal SystemVerilog lexer (`sv-demo/src/main/antlr/...`).
- **Conditions**: Shared SPPF; guards are tracked by an identity-keyed side
  table over SPPF nodes (no changes to SPPF node equality).
- **Macros**: Sequential symbolic `define`/`undef` handling per configuration.
- **Scope**: All five examples.
- **UCFS extension**: Small, backward-compatible support for epsilon-labelled
  input edges (needed for empty conditional branches).

## Pipeline

```
SV file
  -> ANTLR4 lexer (SV tokens + compiler-directive tokens)
  -> directive AST builder (symbolic macro environment + Cond guards)
  -> conditional token graph (terminal/epsilon edges + guard side table)
  -> UCFS GLL (one shared SPPF)
  -> SPPF guard annotator (AND over sequences, OR over alternatives)
  -> configuration evaluator + concrete tree extractor
```

## Phases (each phase is committed separately, with tests)

1. **Plan + module scaffold**
   - Add this plan and the example sources.
   - Add `sv-demo` to `settings.gradle.kts`.
   - Create `sv-demo/build.gradle.kts` with Kotlin/ANTLR/JUnit and `:solver`
     dependency.

2. **ANTLR4 lexer**
   - `SystemVerilogLexer.g4` for the subset used by the examples.
   - Kotlin `SvLexer` wrapper normalizing tokens to UCFS terminal kinds while
     preserving text, line and column.
   - Tests: directives, macro references, literals, comments, attributes.

3. **Condition DAG**
   - Hash-consed immutable nodes: `True`, `False`, `Var`, `Not`, `And`, `Or`.
   - Constant folding, evaluation under a configuration, variable collection,
     satisfiability check, DOT output.
   - Tests for folding, evaluation and contradictions.

4. **Directive AST + symbolic environment**
   - Tokens become `TokenNode` / `ConditionalBlock` / `Branch`.
   - `` `ifdef``, `` `ifndef``, `` `elsif``, `` `else``, `` `endif`` semantics.
   - Symbolic `env: Map<String, Cond>` for macro definedness; branch
     environments are merged at `` `endif``.
   - Implicit empty fallthrough branch for conditionals without `` `else``.
   - Tests for nesting, `elsif`, `else`, empty branches and `define`/`undef`.

5. **Conditional graph builder**
   - Lower the AST to `InputGraph<Int, ConditionalInputLabel>`.
   - Unique terminal-edge endpoints; branch-specific exits + epsilon rejoins.
   - `GuardIndex` side table: edge endpoints -> guard + original token text.
   - Tests for reconvergence, empty branches and edge uniqueness.

6. **Solver epsilon input edges**
   - `IntersectionEngine` handles labels with `terminal == null`.
   - Add `handleEpsilonEdge`, `InputEpsilonType`, SPPF storage helper and DOT
     rendering.
   - Regression tests for existing behaviour plus an epsilon-edge test.

7. **SystemVerilog grammar in UCFS DSL**
   - Modules, packages, parameters, ports, declarations, assigns, initial,
     always blocks, generate, if/else, case, expressions, ranges, macro refs.
   - Parse all examples and filter parse results ending at the graph's final
     vertex.

8. **Shared SPPF annotation + extraction + CLI**
   - Annotate SPPF nodes with guards from the `GuardIndex`.
   - Extract a concrete tree for a configuration.
   - CLI: `--file`, `--config`, `--all-configs`, `--emit-dot`.
   - No-argument mode runs the curated demo across all examples.

9. **End-to-end tests + demo verification**
   - Per-example configuration matrix.
   - Compare extracted token streams with an independent reference
     preprocessor.
   - Verify multiple configurations share one SPPF.
   - Add `sv-demo/README.md`, ignore generated artifacts, run all tests.

## Key invariants

- Every conditional branch has a unique exit vertex; branches rejoin with an
  epsilon edge. This guarantees a unique graph edge for every terminal SPPF
  node, making the guard side table unambiguous.
- Guards are formulas over the *initial* macro-definedness variables; effects
  of `define`/`undef` are folded into those formulas during AST construction.
- A parse is accepted only if it ends at the graph's final vertex, so prefix
  parses are rejected.

## Verification

```bash
JAVA_HOME=/usr/lib/jvm/java-11-openjdk-amd64 bash ./gradlew \
  :solver:test :sv-demo:test :cfpq-paths-app:test
JAVA_HOME=/usr/lib/jvm/java-11-openjdk-amd64 bash ./gradlew :sv-demo:run
JAVA_HOME=/usr/lib/jvm/java-11-openjdk-amd64 bash ./gradlew :sv-demo:run \
  --args="--file sv_examples/example_2.sv \
  --config NO_RESET=0,SYNC_RESET=1,UNARY_MODE=0,NO_CARRY_IN=0"
```

## Known limitations

- No macro value/text expansion; only macro definedness is symbolic.
- `` `include`` is not resolved.
- Function-like macros and line continuations are unsupported.
- The grammar targets the constructs used by the five examples, not all of
  SystemVerilog.
- Configuration enumeration is exponential in the number of referenced macros
  and is bounded in the demo.
