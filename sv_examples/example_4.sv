module gen_and_ifndef #(
    parameter bit PIPELINED = 1
) (
    input  logic clk,
    input  logic d,
    output logic q
);

    generate
        if (PIPELINED) begin : gen_pipe
            `ifndef BYPASS_STAGE_1
                logic stage1;
                always_ff @(posedge clk) stage1 <= d;
            `else
                wire stage1 = d;
            `endif

            `ifndef BYPASS_STAGE_2
                always_ff @(posedge clk) q <= stage1;
            `else
                assign q = stage1;
            `endif
        end else begin : gen_comb
            assign q = d;
        end
    endgenerate

endmodule
