package exceptions;

public class InvalidBidException extends PrizzAppException {
    private static final long serialVersionUID = 1L;

    public InvalidBidException(String message) {
        super("BID_ERR", message, null);
    }
}
