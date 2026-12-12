module brace_mismatch_test (
    input  logic sel,
    input  logic [3:0] in1, in2,
    output logic [3:0] out
);

    always_comb begin
        `ifndef USE_CASE_STMT
            if (sel) begin
                out = in1;
            end else begin
                out = in2;
        `else
            unique case (sel)
                1'b1: begin
                    out = in1;
                end
                default: begin
                    out = in2;
        `endif
            end // Общий end закрывает либо ветку else от if, либо default от case
        `ifdef USE_CASE_STMT
            endcase
        `endif
    end

endmodule
