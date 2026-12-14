package collections;

import models.Bid;

import java.util.Iterator;
import java.util.PriorityQueue;

public class BidPriorityQueue {
    private final PriorityQueue<Bid> priorityQueue;

    public BidPriorityQueue() {
        this.priorityQueue = new PriorityQueue<>(BidComparators.BY_PRICE_ASC);
    }

    public void addBid(Bid bid) {
        if (bid != null) {
            priorityQueue.offer(bid);
        }
    }

    public Bid pollWinningBid() {
        return priorityQueue.poll();
    }

    public Bid peekWinningBid() {
        return priorityQueue.peek();
    }

    public int size() {
        return priorityQueue.size();
    }

    public boolean isEmpty() {
        return priorityQueue.isEmpty();
    }

    public void clear() {
        priorityQueue.clear();
    }

    public void printAllRankedBids() {
        Iterator<Bid> iterator = priorityQueue.iterator();
        int rank = 1;
        while (iterator.hasNext()) {
            Bid b = iterator.next();
            System.out.println("  #" + (rank++) + " " + b);
        }
    }
}

