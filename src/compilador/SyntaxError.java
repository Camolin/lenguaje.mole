package compilador;

public class SyntaxError extends RuntimeException {
    public final int line;
    public final int column;

    public SyntaxError(String message, int line, int column) {
        super(message);
        this.line = line;
        this.column = column;
    }
}


