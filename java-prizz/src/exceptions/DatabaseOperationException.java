package exceptions;

public class DatabaseOperationException extends PrizzAppException {
    private static final long serialVersionUID = 1L;

    public DatabaseOperationException(String message) {
        super("DB_ERR", message, null);
    }

    public DatabaseOperationException(String message, Throwable cause) {
        super("DB_ERR", message, cause);
    }
}
