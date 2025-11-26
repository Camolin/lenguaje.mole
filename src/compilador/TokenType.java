package compilador;

public enum TokenType {
    // End of input
    EOF,

    // Literales
    INTEGER,
    DECIMAL,
    STRING,

    // Identificadores y palabras clave
    IDENT,
    KW_SI,          // SI
    KW_ENTONCES,    // ENTONCES
    KW_HAZ,         // HAZ
    KW_LOOP,        // LOOP
    KW_A,           // A
    KW_INT,         // INT
    KW_DEC,         // DEC
    KW_CAD,         // CAD
    KW_RET,         // RET
    KW_ETD,         // ETD
    KW_SLD,         // SLD

    // Símbolos
    PLUS, MINUS, STAR, SLASH,
    ASSIGN, EQUAL, NOT_EQUAL,
    LT, LTE, GT, GTE,
    LPAREN, RPAREN, LBRACE, RBRACE,
    COMMA, SEMICOLON,

    // Misceláneo
    UNKNOWN
}


