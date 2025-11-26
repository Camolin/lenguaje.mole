package compilador;

import java.util.List;
import java.util.HashMap;
import java.util.Map;

public class Parser {
    private final List<Token> tokens;
    private int pos = 0;
    private final Output out;
    private final Map<String, Object> env = new HashMap<>();

    public Parser(List<Token> tokens) {
        this(tokens, null);
    }

    public Parser(List<Token> tokens, Output out) {
        this.tokens = tokens;
        this.out = out;
    }

    public void parseProgram() {
        while (!check(TokenType.EOF)) {
            // Intenta declaración; si falla, intenta sentencia; si falla, sincroniza hasta ';'
            if (!(declaration() || statement())) {
                synchronizeToSemicolon();
            }
        }
    }

    private boolean declaration() {
        if (match(TokenType.KW_INT) || match(TokenType.KW_DEC) || match(TokenType.KW_CAD)) {
            boolean isInt = prev().type == TokenType.KW_INT;
            boolean isDec = prev().type == TokenType.KW_DEC;
            boolean isCad = prev().type == TokenType.KW_CAD;
            Token nameTok = consumeAndReturn(TokenType.IDENT, "Se esperaba un identificador tras el tipo");
            Object value = null;
            if (match(TokenType.ASSIGN)) {
                value = expression();
                // Coerción simple según tipo declarado
                if (isInt) value = toInt(value);
                else if (isDec) value = toNumber(value);
                else if (isCad) value = toStringVal(value);
            }
            env.put(nameTok.lexeme, value);
            consume(TokenType.SEMICOLON, "Se esperaba ';' al final de la declaración");
            return true;
        }
        return false;
    }

    private boolean statement() {
        if (match(TokenType.KW_SI)) {
            consume(TokenType.LPAREN, "Se esperaba '(' tras SI");
            Object condition = expression();
            consume(TokenType.RPAREN, "Se esperaba ')' tras condición");
            if (match(TokenType.KW_ENTONCES)) {
                if (isTruthy(condition)) {
                    block();
                } else {
                    // Si la condición es falsa, saltamos el bloque
                    skipBlock();
                }
                return true;
            }
            throw error(peek(), "Se esperaba ENTONCES tras SI");
        }
        if (match(TokenType.KW_SLD)) {
            consume(TokenType.LPAREN, "Se esperaba '(' tras SLD");
            Object value = expression();
            consume(TokenType.RPAREN, "Se esperaba ')' tras la expresión");
            consume(TokenType.SEMICOLON, "Se esperaba ';' tras SLD(...)");
            if (out != null) {
                out.println(String.valueOf(value));
            }
            return true;
        }
        // Asignación simple: ident = expr ;
        if (check(TokenType.IDENT) && checkNext(TokenType.ASSIGN)) {
            Token nameTok = advance(); // ident
            advance(); // =
            Object value = expression();
            env.put(nameTok.lexeme, value);
            consume(TokenType.SEMICOLON, "Se esperaba ';' tras la asignación");
            return true;
        }
        // Sentencia vacía
        if (match(TokenType.SEMICOLON)) return true;
        return false;
    }

    private void block() {
        if (match(TokenType.LBRACE)) {
            while (!check(TokenType.RBRACE) && !check(TokenType.EOF)) {
                if (!(declaration() || statement())) {
                    synchronizeToSemicolon();
                }
            }
            consume(TokenType.RBRACE, "Falta '}' para cerrar el bloque");
        } else {
            // Bloque de una sola instrucción permitido
            if (!(declaration() || statement())) {
                throw error(peek(), "Se esperaba una sentencia tras ENTONCES");
            }
        }
    }

    private void skipBlock() {
        if (match(TokenType.LBRACE)) {
            // Saltar todo el contenido del bloque hasta encontrar '}'
            int braceCount = 1;
            while (braceCount > 0 && !check(TokenType.EOF)) {
                if (match(TokenType.LBRACE)) {
                    braceCount++;
                } else if (match(TokenType.RBRACE)) {
                    braceCount--;
                } else {
                    advance();
                }
            }
        } else {
            // Bloque de una sola instrucción: saltar la siguiente sentencia
            skipStatement();
        }
    }

    private void skipStatement() {
        // Saltar una sentencia completa
        if (match(TokenType.KW_INT) || match(TokenType.KW_DEC) || match(TokenType.KW_CAD)) {
            // Declaración: tipo ident (= expr)? ;
            if (match(TokenType.IDENT)) {
                if (match(TokenType.ASSIGN)) {
                    skipExpression();
                }
                match(TokenType.SEMICOLON);
            }
        } else if (match(TokenType.KW_SLD)) {
            consume(TokenType.LPAREN, "Se esperaba '(' tras SLD");
            skipExpression();
            consume(TokenType.RPAREN, "Se esperaba ')' tras la expresión");
            match(TokenType.SEMICOLON);
        } else if (check(TokenType.IDENT) && checkNext(TokenType.ASSIGN)) {
            advance(); // ident
            advance(); // =
            skipExpression();
            match(TokenType.SEMICOLON);
        } else if (match(TokenType.KW_SI)) {
            consume(TokenType.LPAREN, "Se esperaba '(' tras SI");
            skipExpression();
            consume(TokenType.RPAREN, "Se esperaba ')' tras condición");
            if (match(TokenType.KW_ENTONCES)) {
                skipBlock();
            }
        } else if (match(TokenType.SEMICOLON)) {
            // Sentencia vacía, ya saltada
        } else {
            // Intentar saltar hasta el siguiente ';'
            synchronizeToSemicolon();
        }
    }

    private void skipExpression() {
        // Saltar una expresión completa
        skipPrimary();
        while (check(TokenType.PLUS) || check(TokenType.MINUS) || 
               check(TokenType.STAR) || check(TokenType.SLASH) ||
               check(TokenType.LT) || check(TokenType.LTE) || 
               check(TokenType.GT) || check(TokenType.GTE) ||
               check(TokenType.EQUAL) || check(TokenType.NOT_EQUAL)) {
            advance(); // operador
            skipPrimary();
        }
    }

    private void skipPrimary() {
        if (match(TokenType.INTEGER) || match(TokenType.DECIMAL) || 
            match(TokenType.STRING) || match(TokenType.IDENT)) {
            return;
        }
        if (match(TokenType.LPAREN)) {
            skipExpression();
            consume(TokenType.RPAREN, "Se esperaba ')'");
        }
    }

    private boolean isTruthy(Object value) {
        if (value == null) return false;
        if (value instanceof Boolean) return (Boolean) value;
        if (value instanceof Number) {
            double num = ((Number) value).doubleValue();
            return !Double.isNaN(num) && num != 0.0;
        }
        if (value instanceof String) {
            String str = (String) value;
            if (str.isEmpty()) return false;
            // Intentar convertir a número
            try {
                double num = Double.parseDouble(str);
                return !Double.isNaN(num) && num != 0.0;
            } catch (NumberFormatException e) {
                // Si no es número, cadena no vacía es verdadera
                return true;
            }
        }
        return true;
    }

    private Object expression() {
        return equality();
    }

    private Object equality() {
        Object left = comparison();
        while (match(TokenType.EQUAL) || match(TokenType.NOT_EQUAL)) {
            Token op = prev();
            Object right = comparison();
            left = applyEquality(left, right, op.type);
        }
        return left;
    }

    private Object comparison() {
        Object left = term();
        while (match(TokenType.LT) || match(TokenType.LTE) || match(TokenType.GT) || match(TokenType.GTE)) {
            Token op = prev();
            Object right = term();
            left = applyComparison(left, right, op.type);
        }
        return left;
    }

    private Object term() {
        Object left = factor();
        while (match(TokenType.PLUS) || match(TokenType.MINUS)) {
            Token op = prev();
            Object right = factor();
            left = applyAddSub(left, right, op.type);
        }
        return left;
    }

    private Object factor() {
        Object left = unary();
        while (match(TokenType.STAR) || match(TokenType.SLASH)) {
            Token op = prev();
            Object right = unary();
            left = applyMulDiv(left, right, op.type);
        }
        return left;
    }

    private Object unary() {
        if (match(TokenType.MINUS)) {
            Object v = unary();
            if (v instanceof Number) {
                return ((Number) v).doubleValue() * -1;
            }
            return v;
        }
        if (match(TokenType.PLUS)) {
            return unary();
        }
        return primary();
    }

    private Object primary() {
        if (match(TokenType.INTEGER)) {
            return Double.valueOf(prev().lexeme);
        }
        if (match(TokenType.DECIMAL)) {
            return Double.valueOf(prev().lexeme);
        }
        if (match(TokenType.STRING)) {
            return prev().lexeme;
        }
        if (match(TokenType.IDENT)) {
            String name = prev().lexeme;
            if (!env.containsKey(name)) {
                throw error(prev(), "Variable no definida: " + name);
            }
            return env.get(name);
        }
        if (match(TokenType.LPAREN)) { Object v = expression(); consume(TokenType.RPAREN, "Se esperaba ')' "); return v; }
        throw error(peek(), "Expresión no válida");
    }

    // Utilidades del parser
    private boolean match(TokenType type) {
        if (check(type)) { advance(); return true; }
        return false;
    }

    private boolean check(TokenType type) {
        return peek().type == type;
    }

    private boolean checkNext(TokenType type) {
        if (pos + 1 >= tokens.size()) return false;
        return tokens.get(pos + 1).type == type;
    }

    private Token advance() {
        if (!check(TokenType.EOF)) pos++;
        return prev();
    }

    private Token peek() { return tokens.get(pos); }
    private Token prev() { return tokens.get(pos - 1); }

    private void consume(TokenType type, String message) {
        if (check(type)) { advance(); return; }
        throw error(peek(), message);
    }

    private Token consumeAndReturn(TokenType type, String message) {
        if (check(type)) { return advance(); }
        throw error(peek(), message);
    }

    private SyntaxError error(Token token, String message) {
        return new SyntaxError(message + " cerca de '" + token.lexeme + "'", token.line, token.column);
    }

    private void synchronizeToSemicolon() {
        while (!check(TokenType.SEMICOLON) && !check(TokenType.EOF)) {
            advance();
        }
        match(TokenType.SEMICOLON);
    }

    // Evaluación básica
    private Object applyEquality(Object a, Object b, TokenType op) {
        if (op == TokenType.EQUAL) return toStringVal(a).equals(toStringVal(b));
        if (op == TokenType.NOT_EQUAL) return !toStringVal(a).equals(toStringVal(b));
        return false;
    }

    private Object applyComparison(Object a, Object b, TokenType op) {
        double x = toNumber(a);
        double y = toNumber(b);
        switch (op) {
            case LT: return x < y;
            case LTE: return x <= y;
            case GT: return x > y;
            case GTE: return x >= y;
            default: return false;
        }
    }

    private Object applyAddSub(Object a, Object b, TokenType op) {
        if (op == TokenType.PLUS) {
            // concatenación si alguno es String
            if (a instanceof String || b instanceof String) {
                return toStringVal(a) + toStringVal(b);
            }
            return toNumber(a) + toNumber(b);
        } else { // MINUS
            return toNumber(a) - toNumber(b);
        }
    }

    private Object applyMulDiv(Object a, Object b, TokenType op) {
        if (op == TokenType.STAR) return toNumber(a) * toNumber(b);
        return toNumber(a) / toNumber(b);
    }

    private String toStringVal(Object v) {
        if (v == null) return "null";
        if (v instanceof Double) {
            double d = (Double) v;
            if (Math.floor(d) == d) return String.valueOf((long) d);
            return String.valueOf(d);
        }
        return String.valueOf(v);
    }

    private double toNumber(Object v) {
        if (v instanceof Number) return ((Number) v).doubleValue();
        try { return Double.parseDouble(String.valueOf(v)); } catch (Exception e) { return Double.NaN; }
    }

    private long toInt(Object v) {
        if (v instanceof Number) return ((Number) v).longValue();
        try { return Long.parseLong(String.valueOf(v)); } catch (Exception e) { return 0L; }
    }
}


