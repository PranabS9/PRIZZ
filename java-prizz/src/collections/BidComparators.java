package collections;

import models.Bid;
import java.util.Comparator;

public class BidComparators {

    public static final Comparator<Bid> BY_PRICE_ASC =
            Comparator.comparingDouble(Bid::getBidAmount);

    public static final Comparator<Bid> BY_PRICE_DESC =
            (b1, b2) -> Double.compare(b2.getBidAmount(), b1.getBidAmount());

    public static final Comparator<Bid> BY_TIMESTAMP_DESC =
            Comparator.comparing(Bid::getSubmittedAt).reversed();

    public static final Comparator<Bid> BY_PROVIDER_ID =
            Comparator.comparingInt(Bid::getProviderId);
}

