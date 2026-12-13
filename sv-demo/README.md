# UCFS conditional SystemVerilog demo

This module demonstrates condition-preserving parsing of SystemVerilog files
with `` `ifdef`` / `` `ifndef`` / `` `elsif`` / `` `else`` / `` `endif``
conditional compilation.

The pipeline is:

```text
SystemVerilog source
  -> ANTLR lexer
  -> directive AST + symbolic macro environment
  -> guarded token graph (terminal + epsilon edges)
  -> UCFS GLL over one shared SPPF
  -> SPPF guard annotation
  -> configuration-specific token extraction
```

Conditional branches are lowered to an edge-labelled graph. A branch rejoins the
shared continuation directly when that cannot create duplicate graph edges;
otherwise it keeps a unique exit vertex and rejoins through an epsilon edge.
Guards are formulas over the initial macro-definedness variables; `` `define``
and `` `undef`` effects are folded into the symbolic environment while building
the directive AST.

## Build and test

Java 11 is required for this repository.

```bash
JAVA_HOME=/usr/lib/jvm/java-11-openjdk-amd64 bash ./gradlew :sv-demo:test
```

## Run the curated demo

From the repository root:

```bash
JAVA_HOME=/usr/lib/jvm/java-11-openjdk-amd64 bash ./gradlew :sv-demo:run
```

The no-argument mode parses every `sv_examples/example_*.sv` file, enumerates
the macro configurations referenced by the file, and prints extracted token
summaries.

## Parse one file

```bash
JAVA_HOME=/usr/lib/jvm/java-11-openjdk-amd64 bash ./gradlew :sv-demo:run \
  --args="--file sv_examples/example_2.sv \
  --config NO_RESET=0,SYNC_RESET=1,UNARY_MODE=0,NO_CARRY_IN=0"
```

Options:

- `--file <path>`: input SystemVerilog file.
- `--config A=1,B=0`: macro configuration; values may be `0/1` or
  `false/true`. May be repeated.
- `--artifacts-dir <dir>`: write lexer, input-graph, full-SPPF, and extracted
  tree DOT files plus a manifest and README.
- `--show-conditions`: include guard formulas in input-graph and SPPF/tree
  labels. Requires `--artifacts-dir`; formulas are hidden by default.
- `--all-configs`: enumerate every configuration over the macros referenced by
  the file (requires `--file`; cannot be combined with `--artifacts-dir`).
- `--emit-dot`: write the shared SPPF to `gen/sppf/`.
- `--help`: print usage.

Directories containing `sv_examples` are found automatically, so paths may be
given relative to the repository root even when Gradle runs the app from the
subproject directory.

## Walkthrough: a minimal conditional file

`sv_examples/minimal_conditional.sv` is deliberately tiny:

```systemverilog
module m;
`ifdef A
logic a;
`else
logic b;
`endif
endmodule
```

Generate the artifacts with formulas enabled:

```bash
JAVA_HOME=/usr/lib/jvm/java-11-openjdk-amd64 bash ./gradlew :sv-demo:run \
  --args="--file sv_examples/minimal_conditional.sv \
  --artifacts-dir /tmp/ucfs-minimal-conditional \
  --config A=0 --config A=1 --show-conditions"
```

The SVG images below are rendered from the generated DOT files. The token image
uses `dot -Tsvg -Grankdir=TB` for readability; the other images use
`dot -Tsvg`.

### 1. Lexer tokens

The lexer keeps the directives as tokens; they are highlighted in pink. The
ordinary SystemVerilog tokens are `module m ; logic a ; logic b ; endmodule`.

<img src="../docs/docs/figures/sv-demo/minimal_tokens.dot.svg" alt="Lexer tokens for the minimal conditional file" width="260">

### 2. Guarded input graph

The directive AST builder removes the directives and lowers the two branches
into one guarded graph. Edges in the `` `ifdef`` branch are labelled with `[A]`;
edges in the `` `else`` branch are labelled with `[!A]`. The common `endmodule`
continuation is guarded by `[1]`.

<img src="../docs/docs/figures/sv-demo/minimal_input_graph.dot.svg" alt="Guarded input graph with condition formulas" width="720">

| Configuration | Extracted tokens |
| --- | --- |
| `A=0` | `module m ; logic b ; endmodule` |
| `A=1` | `module m ; logic a ; endmodule` |

### 3. Shared SPPF

GLL parses the guarded graph once. The resulting SPPF contains both branches,
and `--show-conditions` annotates terminal nodes with the formulas under which
they are reachable. Nonterminal and range nodes intentionally omit synthesized
formulas.

<img src="../docs/docs/figures/sv-demo/minimal_sppf.dot.svg" alt="Shared SPPF with condition formulas" width="360">

### 4. Extracted trees

Selecting a configuration prunes the shared SPPF to the branch whose formula is
satisfied. The two trees differ only in the selected declaration.

| `A=0` tree | `A=1` tree |
| :---: | :---: |
| <img src="../docs/docs/figures/sv-demo/minimal_tree_a0.dot.svg" alt="Extracted tree for A=0" width="300"> | <img src="../docs/docs/figures/sv-demo/minimal_tree_a1.dot.svg" alt="Extracted tree for A=1" width="300"> |

The full generated artifacts are `lexer_tokens.dot`, `input_graph.dot`,
`sppf_full.dot`, and `extracted_A_{0,1}.dot` in the artifact directory.

## Generate DOT/PDF artifacts for one file

```bash
JAVA_HOME=/usr/lib/jvm/java-11-openjdk-amd64 bash ./gradlew :sv-demo:run \
  --args="--file sv_examples/example_2.sv \
  --artifacts-dir sv_examples/example_2_artifacts \
  --config NO_RESET=0,SYNC_RESET=0,UNARY_MODE=0,NO_CARRY_IN=0 \
  --config NO_RESET=1,SYNC_RESET=1,UNARY_MODE=1,NO_CARRY_IN=1"

for f in sv_examples/example_2_artifacts/*.dot; do
  dot -Tpdf "$f" -o "${f%.dot}.pdf"
done
```

The artifact directory contains raw lexer tokens, the guarded conditional input
graph, the complete shared SPPF, and one extracted SPPF tree per configuration.
Condition formulas are hidden by default. Add `--show-conditions` to include
them in input-graph edge labels and terminal/input-epsilon SPPF labels. SPPF
subtree formulas are not synthesized on nonterminal/range nodes because they can
exceed Graphviz label limits.

## Limitations

- No macro value/text expansion; only macro definedness is tracked.
- `` `include`` is not resolved.
- Function-like macros and line continuations are unsupported.
- The grammar covers the constructs used by the five examples, not all of
  SystemVerilog.
- Configuration enumeration is exponential in the number of referenced macros
  and is bounded in the demo.
