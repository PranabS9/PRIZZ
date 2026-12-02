package exceptions;

public class InvalidBidException extends PrizzAppException {
    public InvalidBidException(String message) {
        super("PRIZZ_ERR_INVALID_BID", message, null);
    }
}

