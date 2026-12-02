package exceptions;

public class InsufficientFundsException extends PrizzAppException {
    public InsufficientFundsException(String message) {
        super("PRIZZ_ERR_INSUFFICIENT_FUNDS", message, null);
    }
}

