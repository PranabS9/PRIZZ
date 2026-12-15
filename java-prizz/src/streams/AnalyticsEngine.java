package streams;

import generics.BidFilter;
import models.Bid;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

public class AnalyticsEngine {

    private List<Bid> safeBids(List<Bid> bids) {
        if (bids == null || bids.isEmpty()) {
            return Collections.emptyList();
        }
        return bids.stream().filter(Objects::nonNull).collect(Collectors.toList());
    }

    public List<Bid> filterBidsUnderCeiling(List<Bid> bids, double maxBudget, BidFilter filter) {
        return safeBids(bids).stream()
                .filter(b -> filter.evaluate(b, maxBudget))
                .collect(Collectors.toList());
    }

    public double calculateTotalBiddedVolume(List<Bid> bids) {
        return safeBids(bids).stream()
                .map(Bid::getBidAmount)
                .reduce(0.0, Double::sum);
    }

    public Map<Integer, Double> calculateAverageBidPerRequest(List<Bid> bids) {
        return safeBids(bids).stream()
                .collect(Collectors.groupingBy(
                        Bid::getRequestId,
                        Collectors.averagingDouble(Bid::getBidAmount)
                ));
    }

    public List<String> extractUniqueProposals(List<Bid> bids) {
        return safeBids(bids).stream()
                .map(Bid::getProposalMessage)
                .filter(msg -> msg != null && !msg.trim().isEmpty())
                .distinct()
                .sorted(Comparator.naturalOrder())
                .collect(Collectors.toList());
    }

    public Optional<Bid> findLowestBid(List<Bid> bids) {
        return safeBids(bids).stream()
                .min(Comparator.comparingDouble(Bid::getBidAmount));
    }

    public Optional<Bid> findHighestBid(List<Bid> bids) {
        return safeBids(bids).stream()
                .max(Comparator.comparingDouble(Bid::getBidAmount));
    }

    public Map<Boolean, List<Bid>> partitionByBudget(List<Bid> bids, double limit) {
        return safeBids(bids).stream()
                .collect(Collectors.partitioningBy(b -> b.getBidAmount() <= limit));
    }

    public Map<Integer, Long> countBidsPerRequest(List<Bid> bids) {
        return safeBids(bids).stream()
                .collect(Collectors.groupingBy(Bid::getRequestId, Collectors.counting()));
    }

    public boolean hasBidUnder(List<Bid> bids, double limit) {
        return safeBids(bids).stream().anyMatch(b -> b.getBidAmount() <= limit);
    }

    public Optional<Bid> findFirstForRequest(List<Bid> bids, int requestId) {
        return safeBids(bids).stream()
                .filter(b -> b.getRequestId() == requestId)
                .findFirst();
    }

    public List<Bid> getBidSlice(List<Bid> bids, int skipCount, int limitCount) {
        return safeBids(bids).stream()
                .sorted(Comparator.comparingDouble(Bid::getBidAmount))
                .skip(Math.max(0, skipCount))
                .limit(Math.max(0, limitCount))
                .collect(Collectors.toList());
    }

    public String joinProposalText(List<Bid> bids) {
        return safeBids(bids).stream()
                .map(Bid::getProposalMessage)
                .filter(m -> m != null && !m.trim().isEmpty())
                .distinct()
                .collect(Collectors.joining(", "));
    }

    public String buildTimestampedSummary(List<Bid> bids) {
        String time = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm:ss"));
        List<Bid> cleanBids = safeBids(bids);
        if (cleanBids.isEmpty()) {
            return "Report at " + time + " | No bids available";
        }
        DoubleSummaryStatistics stats = cleanBids.stream()
                .collect(Collectors.summarizingDouble(Bid::getBidAmount));
        return String.format("Report at %s | Count: %d | Min: $%.2f | Max: $%.2f | Avg: $%.2f",
                time, stats.getCount(), stats.getMin(), stats.getMax(), stats.getAverage());
    }
}
