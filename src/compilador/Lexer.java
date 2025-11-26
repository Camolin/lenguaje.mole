package compilador;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Lexer {
    private final String input;
    private final int length;
    private int index = 0;
    private int line = 1;
    private int col = 1;

    private static final Map<String, TokenType> KEYWORDS = new HashMap<>();
    static {
        KEYWORDS.put("SI", TokenType.KW_SI);
        KEYWORDS.put("ENTONCES", TokenType.KW_ENTONCES);
        KEYWORDS.put("HAZ", TokenType.KW_HAZ);
        KEYWORDS.put("LOOP", TokenType.KW_LOOP);
        KEYWORDS.put("A", TokenType.KW_A);
        KEYWORDS.put("INT", TokenType.KW_INT);
        KEYWORDS.put("DEC", TokenType.KW_DEC);
        KEYWORDS.put("CAD", TokenType.KW_CAD);
        KEYWORDS.put("RET", TokenType.KW_RET);
        KEYWORDS.put("ETD", TokenType.KW_ETD);
        KEYWORDS.put("SLD", TokenType.KW_SLD);
    }

    public Lexer(String input) {
        this.input = input == null ? "" : input;
        this.length = this.input.length();
    }

    public List<Token> scanAll() {
        List<Token> tokens = new ArrayList<>();
        Token t;
        do {
            t = nextToken();
            tokens.add(t);
        } while (t.type != TokenType.EOF);
        return tokens;
    }

    public Token nextToken() {
        skipWhitespaceAndComments();
        if (index >= length) {
            return new Token(TokenType.EOF, "", line, col);
        }

        char c = peek();
        int startLine = line;
        int startCol = col;

        // Strings
        if (c == '"') {
            advance(); // consume opening quote
            StringBuilder sb = new StringBuilder();
            while (index < length && peek() != '"') {
                char ch = peek();
                if (ch == '\\' && index + 1 < length) { // escape
                    advance();
                    ch = peek();
                    sb.append(ch);
                    advance();
                } else {
                    sb.append(ch);
                    advance();
                }
            }
            if (index >= length) {
                return new Token(TokenType.UNKNOWN, sb.toString(), startLine, startCol);
            }
            advance(); // closing quote
            return new Token(TokenType.STRING, sb.toString(), startLine, startCol);
        }

        // Numbers (integer or decimal)
        if (Character.isDigit(c)) {
            StringBuilder sb = new StringBuilder();
            boolean hasDot = false;
            while (index < length) {
                char ch = peek();
                if (Character.isDigit(ch)) {
                    sb.append(ch);
                    advance();
                } else if (ch == '.' && !hasDot) {
                    hasDot = true;
                    sb.append(ch);
                    advance();
                } else {
                    break;
                }
            }
            return new Token(hasDot ? TokenType.DECIMAL : TokenType.INTEGER, sb.toString(), startLine, startCol);
        }

        // Identifiers / Keywords
        if (Character.isLetter(c) || c == '_') {
            StringBuilder sb = new StringBuilder();
            while (index < length) {
                char ch = peek();
                if (Character.isLetterOrDigit(ch) || ch == '_') {
                    sb.append(ch);
                    advance();
                } else {
                    break;
                }
            }
            String word = sb.toString();
            TokenType kw = KEYWORDS.get(word);
            if (kw != null) {
                return new Token(kw, word, startLine, startCol);
            }
            return new Token(TokenType.IDENT, word, startLine, startCol);
        }

        // Operators and punctuation
        switch (c) {
            case '+': advance(); return new Token(TokenType.PLUS, "+", startLine, startCol);
            case '-': advance(); return new Token(TokenType.MINUS, "-", startLine, startCol);
            case '*': advance(); return new Token(TokenType.STAR, "*", startLine, startCol);
            case '/': advance(); return new Token(TokenType.SLASH, "/", startLine, startCol);
            case '(': advance(); return new Token(TokenType.LPAREN, "(", startLine, startCol);
            case ')': advance(); return new Token(TokenType.RPAREN, ")", startLine, startCol);
            case '{': advance(); return new Token(TokenType.LBRACE, "{", startLine, startCol);
            case '}': advance(); return new Token(TokenType.RBRACE, "}", startLine, startCol);
            case ',': advance(); return new Token(TokenType.COMMA, ",", startLine, startCol);
            case ';': advance(); return new Token(TokenType.SEMICOLON, ";", startLine, startCol);
            case '<':
                advance();
                if (match('=')) return new Token(TokenType.LTE, "<=", startLine, startCol);
                return new Token(TokenType.LT, "<", startLine, startCol);
            case '>':
                advance();
                if (match('=')) return new Token(TokenType.GTE, ">=", startLine, startCol);
                return new Token(TokenType.GT, ">", startLine, startCol);
            case '!':
                advance();
                if (match('=')) return new Token(TokenType.NOT_EQUAL, "!=", startLine, startCol);
                break;
            case '=':
                advance();
                if (match('=')) return new Token(TokenType.EQUAL, "==", startLine, startCol);
                return new Token(TokenType.ASSIGN, "=", startLine, startCol);
            default:
                break;
        }

        // Desconocido
        advance();
        return new Token(TokenType.UNKNOWN, String.valueOf(c), startLine, startCol);
    }

    private void skipWhitespaceAndComments() {
        boolean progress;
        do {
            progress = false;
            while (index < length) {
                char ch = peek();
                if (ch == ' ' || ch == '\t' || ch == '\r') {
                    advance();
                    progress = true;
                } else if (ch == '\n') {
                    advance();
                    progress = true;
                } else {
                    break;
                }
            }
            // Comentarios de línea tipo //...
            if (index + 1 < length && peek() == '/' && input.charAt(index + 1) == '/') {
                while (index < length && peek() != '\n') advance();
                progress = true;
            }
        } while (progress);
    }

    private char peek() {
        return input.charAt(index);
    }

    private void advance() {
        char ch = input.charAt(index);
        index++;
        if (ch == '\n') {
            line++;
            col = 1;
        } else {
            col++;
        }
    }

    private boolean match(char expected) {
        if (index >= length) return false;
        if (input.charAt(index) != expected) return false;
        advance();
        return true;
    }
}


