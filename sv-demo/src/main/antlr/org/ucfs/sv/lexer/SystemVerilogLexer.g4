lexer grammar SystemVerilogLexer;

@header {
package org.ucfs.sv.lexer;
}

// Compiler directives. Whole-line directives consume their payload so it never
// becomes part of the SystemVerilog token graph.
DIRECTIVE_IFDEF             : '`ifdef';
DIRECTIVE_IFNDEF            : '`ifndef';
DIRECTIVE_ELSIF             : '`elsif';
DIRECTIVE_ELSE              : '`else';
DIRECTIVE_ENDIF             : '`endif';
DIRECTIVE_DEFINE            : '`define' ~[\r\n]*;
DIRECTIVE_UNDEF             : '`undef' ~[\r\n]*;
DIRECTIVE_INCLUDE           : '`include' ~[\r\n]*;
DIRECTIVE_TIMESCALE         : '`timescale' ~[\r\n]*;
DIRECTIVE_DEFAULT_NETTYPE   : '`default_nettype' ~[\r\n]*;

// Macro reference or an unknown compiler directive.
MACRO_IDENT : '`' [a-zA-Z_] [a-zA-Z0-9_$]*;

// Keywords.
KW_MODULE          : 'module';
KW_ENDMODULE       : 'endmodule';
KW_PACKAGE         : 'package';
KW_ENDPACKAGE      : 'endpackage';
KW_PARAMETER       : 'parameter';
KW_LOCALPARAM      : 'localparam';
KW_TYPEDEF         : 'typedef';
KW_LOGIC           : 'logic';
KW_WIRE            : 'wire';
KW_REG             : 'reg';
KW_BIT             : 'bit';
KW_INT             : 'int';
KW_INPUT           : 'input';
KW_OUTPUT          : 'output';
KW_INOUT           : 'inout';
KW_ASSIGN          : 'assign';
KW_ALWAYS          : 'always';
KW_ALWAYS_FF       : 'always_ff';
KW_ALWAYS_COMB     : 'always_comb';
KW_INITIAL         : 'initial';
KW_GENERATE        : 'generate';
KW_ENDGENERATE     : 'endgenerate';
KW_BEGIN           : 'begin';
KW_END             : 'end';
KW_IF              : 'if';
KW_ELSE            : 'else';
KW_CASE            : 'case';
KW_CASEZ           : 'casez';
KW_CASEX           : 'casex';
KW_ENDCASE         : 'endcase';
KW_DEFAULT         : 'default';
KW_UNIQUE          : 'unique';
KW_POSEDGE         : 'posedge';
KW_NEGEDGE         : 'negedge';
KW_OR              : 'or';
KW_SIGNED          : 'signed';
KW_UNSIGNED        : 'unsigned';

// Literals.
NUMBER
    : [0-9][0-9_]* '\'' [sS]? [bBoOdDhH] [0-9a-fA-FxXzZ_?]+
    | '\'' [sS]? [bBoOdDhH] [0-9a-fA-FxXzZ_?]+
    | '\'' [01xXzZ]
    | [0-9][0-9_]* '.' [0-9][0-9_]*
    | '.' [0-9][0-9_]*
    | [0-9][0-9_]*
    ;

STRING : '"' (~["\\\r\n] | '\\' .)* '"';

SYSTEM_IDENT : '$' [a-zA-Z_] [a-zA-Z0-9_$]*;
IDENT        : [a-zA-Z_] [a-zA-Z0-9_$]*;

// Multi-character operators must precede single-character ones.
LTEQ    : '<=';
GTEQ    : '>=';
EQEQ    : '==';
NEQ     : '!=';
ANDAND  : '&&';
OROR    : '||';
LSHIFT  : '<<';
RSHIFT  : '>>';

PLUS    : '+';
MINUS   : '-';
STAR    : '*';
SLASH   : '/';
PERCENT : '%';
AMP     : '&';
PIPE    : '|';
CARET   : '^';
TILDE   : '~';
BANG    : '!';
LT      : '<';
GT      : '>';
EQ      : '=';
QUESTION: '?';
COLON   : ':';
SEMI    : ';';
COMMA   : ',';
DOT     : '.';
HASH    : '#';
AT      : '@';
LPAREN  : '(';
RPAREN  : ')';
LBRACK  : '[';
RBRACK  : ']';
LBRACE  : '{';
RBRACE  : '}';

LINE_COMMENT    : '//' ~[\r\n]* -> skip;
BLOCK_COMMENT   : '/*' .*? '*/' -> skip;
ATTRIBUTE       : '(*' .*? '*)' -> skip;
WS              : [ \t\r\n]+ -> skip;
