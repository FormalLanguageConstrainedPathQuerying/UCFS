module fractured_syntax (
    input logic clk,
`ifndef NO_RESET
    input logic rst_n,
`endif
    input logic [7:0] a,
`ifndef UNARY_MODE
    input logic [7:0] b,
`endif
    output logic [8:0] y
);

    always_ff @(posedge clk `ifndef SYNC_RESET or negedge rst_n `endif) begin
        if (`ifndef NO_RESET !rst_n `else 1'b0 `endif) begin
            y <= '0;
        end else begin
            y <= a
            `ifndef UNARY_MODE
                + b
                `ifndef NO_CARRY_IN
                    + 9'd1
                `endif
            `endif
            ; // Точка с запятой завершает выражение вне блоков препроцессора
        end
    end

endmodule
