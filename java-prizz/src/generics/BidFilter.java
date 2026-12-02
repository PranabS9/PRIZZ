package generics;

import models.Bid;

@FunctionalInterface
public interface BidFilter {

    boolean evaluate(Bid bid, double maxBudget);
}

