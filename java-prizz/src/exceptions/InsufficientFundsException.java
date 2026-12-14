package exceptions;

public class InsufficientFundsException extends PrizzAppException {
    private static final long serialVersionUID = 1L;

    public InsufficientFundsException(String message) {
        super("FUNDS_ERR", message, null);
    }
}
