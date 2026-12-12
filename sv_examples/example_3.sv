`ifndef PKG_CONFIG_SVH
`define PKG_CONFIG_SVH

package config_pkg;

    `ifndef OVERRIDE_BUS_WIDTH
        `define BUS_WIDTH 64
    `else
        `ifndef BUS_WIDTH
            `define BUS_WIDTH 128
        `endif
    `endif

    localparam int DATA_W = `BUS_WIDTH;

    // Сброс и перепроверка внутри одной области видимости
    `undef BUS_WIDTH

    `ifndef BUS_WIDTH
        typedef logic [31:0] fallback_word_t;
    `else
        typedef logic [`BUS_WIDTH-1:0] fallback_word_t;
    `endif

endpackage

`endif // PKG_CONFIG_SVH
