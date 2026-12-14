package exceptions;

public class PrizzAppException extends Exception {
    private static final long serialVersionUID = 1L;
    private final String errorCode;

    public PrizzAppException(String errorCode, String message, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
    }

    public String getErrorCode() {
        return errorCode;
    }

    @Override
    public String toString() {
        return "[" + errorCode + "] " + getMessage();
    }
}
