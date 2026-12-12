This plan targets UCFS (FormalLanguageConstrainedPathQuerying/UCFS)—the Kotlin GLL-based context-free solver that accepts an EBNF-friendly Grammar DSL and an edge-labeled directed graph (such as DOT) and outputs an SPPF (Shared Packed Parse Forest).

Because UCFS already solves context-free reachability/parsing over edge-labeled directed graphs and builds an SPPF, the core architectural move is to lower conditional `ifdef / `elsif / `else / `endif blocks into a conditional token graph backed by a propositional Condition DAG, run UCFS's GLL engine to construct the SPPF, and extract configuration-specific parse trees from that SPPF.

1. How Conditional Parsing Maps onto UCFS
Standard macro expansion commits to one boolean assignment before parsing, which breaks when `ifdef splits expressions, brackets, parameter lists, port lists, or sensitivity lists (as in expr_split and list_split). Using UCFS gives two complementary mechanisms:

    Structural Variation in the Input Graph: Conditional directives create branching paths in the directed graph $G = (V, E)$ that reconverge after `endif. Non-local syntactic pairs—such as { matching } across different branches in expr_split—are resolved naturally by the grammar during graph traversal.

    Condition DAG + Condition-Preserving SPPF Extraction: A flat edge-labeled graph alone does not track which boolean combination of macros (USE_MUX, DEEP_ADD, SWAP_HALVES, PAD_ZERO, etc.) permits a given edge or derivation, nor does it prune contradictory combinations (such as a macro being both enabled and disabled along one path). Pairing each graph edge with a node in a Condition DAG lets you:

        Propagate and conjoin path conditions along derivations when building/annotating the SPPF.

        Drop unsatisfiable derivations ($\Phi \equiv \bot$).

        Evaluate the DAG under a target configuration $\sigma : \text{Vars} \to \{\text{True}, \text{False}\}$ and extract a concrete parse tree for that configuration.

2. Architecture & Components
A. Directive-Aware Lexer & Condition DAG Builder

    Propositional Condition DAG: Represent macro atoms as boolean variables and formulas as immutable, hash-consed DAG nodes (True, False, Var(name), Not(a), And(a, b), Or(a, b)). Deduplicating nodes by structural key prevents exponential formula blowup and allows fast constant-folding / contradiction checks.

    Directive Stack: Maintain a stack of active conditional frames as the lexer scans `ifdef, `elsif, `else, and `endif:

        `ifdef M under parent condition $C$: branch gets $C \land M$; remaining fallthrough gets $C \land \neg M$.

        `elsif M2 after prior branch conditions $P_1, \dots, P_k$: branch gets $C \land \neg P_1 \land \dots \land \neg P_k \land M_2$; fallthrough updates negated prefix.

        `else after $P_1, \dots, P_k$: branch gets $C \land \neg P_1 \land \dots \land \neg P_k$.

        `endif: pops the frame back to $C$.

B. Conditional Token Graph & UCFS Graph Input

    Graph Construction: Convert sequential tokens (module, expr_split, (, input, etc.) into linear edges, and lower each conditional construct into a diamond/multi-branch subgraph from an entry vertex to an exit vertex.

        In expr_split, sel1 ? (a + branches into b + c (USE_MUX && DEEP_ADD), b (USE_MUX && !DEEP_ADD), or bypasses into (a & d) (!USE_MUX), followed by optional ^ (sel2 ? b : c) (EXTRA_XOR). Likewise, { branches into a, b (SWAP_HALVES), b, 8'h00 (!SWAP_HALVES && PAD_ZERO), or b, a (!SWAP_HALVES && !PAD_ZERO) before }.

    Edge Labels & Metadata: Label graph edges with lexer token kinds/terminals (matching UCFS's Grammar DSL tokens) and attach the corresponding Condition DAG node ID to each edge in an accompanying sidecar map/JSON/DOT attribute so UCFS can parse the graph while the condition layer tracks exact presence formulas.

C. Minimal SystemVerilog Grammar from ANTLR grammars-v4

    Extract a minimal SystemVerilog subset from antlr/grammars-v4 (verilog/systemverilog/SystemVerilogLexer.g4 and SystemVerilogParser.g4) and express it in UCFS's Kotlin Grammar DSL.

    Strip unused top-level constructs (package, interface, program, specify, UDPs) and ANTLR-specific target actions/predicates, keeping only what expr_split and list_split require:

        Module header & ports: module ... endmodule, optional #( parameter int W = 8 ... ), input logic [7:0] a, b, c, d, input logic sel1, sel2, output logic [7:0] y, input logic clk.

        Declarations & assignments: logic [15:0] wide;, logic q;, continuous assign lhs = rhs;, non-blocking q <= 1'b0;.

        Expressions: identifiers, sized literals (8'h00, 1'b1, 1'b0), binary operators (+, &, ^), ternary conditional expr ? expr : expr, concatenation { expr, ... }, parenthesized ( expr ).

        Instantiation & sensitivity list: sub_mod u_sub ( .clk (clk), ... ); and always_ff @( posedge clk ... ) begin ... end.

D. SPPF Condition Attachment & Tree Extractor

    Condition-Preserving SPPF: Using UCFS's GLL output (SPPF over the graph) together with each edge's Condition DAG formula:

        Associate packed derivation nodes with the conjunction of child/edge conditions along that derivation, and symbol nodes with the disjunction of valid packed derivations.

        Prune unsatisfiable derivations during traversal or SPPF construction.

    Specific-Condition Tree Extraction: Given a configuration $\sigma$ (e.g., USE_MUX=1, DEEP_ADD=0, EXTRA_XOR=1, SWAP_HALVES=0, PAD_ZERO=1):

        Evaluate every Condition DAG node to True or False under $\sigma$ (defaulting unspecified macros to False or reporting them explicitly).

        Filter SPPF packed nodes to those whose guard condition evaluates to True.

        Walk from the root nonterminal node to emit a concrete parse tree (e.g., S-expression / indented tree / DOT) for $\sigma$, or report a syntax error if $\sigma$ produces no valid tree.

3. Phased Implementation Plan
Phase 1: UCFS Setup & Baseline Graph Parsing 

    Clone FormalLanguageConstrainedPathQuerying/UCFS and verify local build/tests using ./gradlew (JDK 11+).

    Create a dedicated demo module/package (or app alongside cfpq-paths-app / test-shared) that loads a DOT graph, runs UCFS's Grammar DSL parser, and prints SPPF / path results.

Phase 2: Minimal Grammar in UCFS Grammar DSL 

    Extract tokens and rules from antlr/grammars-v4's SystemVerilog grammar for expr_split and list_split.

    Encode the grammar in UCFS's Kotlin Grammar DSL and test it first on macro-free variants of expr_split and list_split encoded as linear token graphs.

Phase 3: Condition DAG & Conditional Token Graph Builder 

    Implement the Condition DAG and `ifdef / `elsif / `else / `endif graph builder.

    Generate DOT graphs for expr_split and list_split and inspect branch splits and merges visually to confirm that split brackets, parameter lists, port connections, and sensitivity lists connect cleanly.

Phase 4: Condition-Preserving SPPF & Configuration Tree Extractor 

    Attach Condition DAG formulas to SPPF derivations and filter out unsatisfiable paths.

    Implement the configuration evaluator and tree extractor (--config ...) to produce concrete parse trees for individual macro assignments.

Phase 5: Test Matrix & Demo CLI 

    Run automated tests across key macro combinations for both modules:

        expr_split: USE_MUX × DEEP_ADD, EXTRA_XOR, and concatenation variants (SWAP_HALVES, !SWAP_HALVES && PAD_ZERO, !SWAP_HALVES && !PAD_ZERO).

        list_split: HAS_PARAMS × EXTRA_PARAM, PORT_A / PORT_B, port list variants (CONN_A, CONN_A + CONN_A_VALID, CONN_B, neither), and ASYNC_RST × ASYNC_SET.

    Verify that each valid configuration extracts the expected parse tree while the underlying SPPF shares common subtrees across configurations.