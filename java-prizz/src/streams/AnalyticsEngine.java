package streams;

import generics.BidFilter;
import models.Bid;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

public class AnalyticsEngine {

    public List<Bid> filterBidsUnderCeiling(List<Bid> bids, double maxBudget, BidFilter filter) {
        return bids.stream()
                .filter(b -> filter.evaluate(b, maxBudget))
                .collect(Collectors.toList());
    }

    public double calculateTotalBiddedVolume(List<Bid> bids) {
        return bids.stream()
                .map(Bid::getBidAmount)
                .reduce(0.0, Double::sum);
    }

    public Map<Integer, Double> calculateAverageBidPerRequest(List<Bid> bids) {
        return bids.stream()
                .collect(Collectors.groupingBy(
                        Bid::getRequestId,
                        Collectors.averagingDouble(Bid::getBidAmount)
                ));
    }

    public DoubleSummaryStatistics getBidStatistics(List<Bid> bids) {
        return bids.stream()
                .mapToDouble(Bid::getBidAmount)
                .summaryStatistics();
    }

    public List<String> extractUniqueProposals(List<Bid> bids) {
        return bids.stream()
                .map(Bid::getProposalMessage)
                .filter(msg -> msg != null && !msg.trim().isEmpty())
                .distinct()
                .sorted(Comparator.naturalOrder())
                .collect(Collectors.toList());
    }

    public Optional<Bid> findLowestBid(List<Bid> bids) {
        return bids.stream()
                .min(Comparator.comparingDouble(Bid::getBidAmount));
    }

    public Optional<Bid> findHighestBid(List<Bid> bids) {
        return bids.stream()
                .max(Comparator.comparingDouble(Bid::getBidAmount));
    }

    public Map<Boolean, List<Bid>> partitionByBudget(List<Bid> bids, double limit) {
        return bids.stream()
                .collect(Collectors.partitioningBy(b -> b.getBidAmount() <= limit));
    }

    public Map<Integer, Long> countBidsPerRequest(List<Bid> bids) {
        return bids.stream()
                .collect(Collectors.groupingBy(Bid::getRequestId, Collectors.counting()));
    }

    public boolean hasBidUnder(List<Bid> bids, double limit) {
        return bids.stream().anyMatch(b -> b.getBidAmount() <= limit);
    }

    public Optional<Bid> findFirstForRequest(List<Bid> bids, int requestId) {
        return bids.stream()
                .filter(b -> b.getRequestId() == requestId)
                .findFirst();
    }

    public List<Bid> getBidSlice(List<Bid> bids, int skipCount, int limitCount) {
        return bids.stream()
                .sorted(Comparator.comparingDouble(Bid::getBidAmount))
                .skip(skipCount)
                .limit(limitCount)
                .collect(Collectors.toList());
    }

    public String joinProposalText(List<Bid> bids) {
        return bids.stream()
                .map(Bid::getProposalMessage)
                .filter(m -> m != null && !m.trim().isEmpty())
                .distinct()
                .collect(Collectors.joining(", "));
    }

    public String buildTimestampedSummary(List<Bid> bids) {
        DoubleSummaryStatistics stats = bids.stream()
                .collect(Collectors.summarizingDouble(Bid::getBidAmount));
        String time = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm:ss"));
        return String.format("Report at %s | Count: %d | Min: $%.2f | Max: $%.2f | Avg: $%.2f",
                time, stats.getCount(), stats.getMin(), stats.getMax(), stats.getAverage());
    }
}

