module nested_ifndef_logic #(
    parameter int WIDTH = 32
) (
    input  logic clk,
    input  logic rst_n,
    output logic [WIDTH-1:0] data_out
);

`ifndef SYNTHESIS
    // Ветка 1: не синтез (симуляция или формальная верификация)
    `ifndef FORMAL
        // Ветка 1.1: (!SYNTHESIS && !FORMAL) -> обычная симуляция
        initial $display("Running standard simulation");
        logic [WIDTH-1:0] sim_reg;
    `elsif USE_BOUNDED_CHECK
        // Ветка 1.2: (!SYNTHESIS && FORMAL && USE_BOUNDED_CHECK)
        initial $display("Running BMC");
        logic [WIDTH-1:0] bmc_reg;
    `else
        // Ветка 1.3: (!SYNTHESIS && FORMAL && !USE_BOUNDED_CHECK)
        initial $display("Running unbounded formal");
        logic [WIDTH-1:0] formal_reg;
    `endif
`else
    // Ветка 2: SYNTHESIS определен
    `ifndef TARGET_ASIC
        // Ветка 2.1: (SYNTHESIS && !TARGET_ASIC) -> FPGA
        (* ram_style = "block" *) logic [WIDTH-1:0] mem_reg;
    `else
        // Ветка 2.2: (SYNTHESIS && TARGET_ASIC)
        logic [WIDTH-1:0] asic_reg;
    `endif
`endif

endmodule
