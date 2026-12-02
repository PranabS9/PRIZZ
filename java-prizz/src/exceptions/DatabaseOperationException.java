package exceptions;

public class DatabaseOperationException extends PrizzAppException {
    public DatabaseOperationException(String message) {
        super("PRIZZ_ERR_DB", message, null);
    }

    public DatabaseOperationException(String message, Throwable cause) {
        super("PRIZZ_ERR_DB", message, cause);
    }
}

