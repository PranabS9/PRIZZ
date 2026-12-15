package multithreading;

import models.Bid;

import java.util.LinkedList;
import java.util.Queue;

public class BidBuffer {
    private final Queue<Bid> buffer = new LinkedList<>();
    private final int capacity;

    public BidBuffer(int capacity) {
        if (capacity <= 0) {
            throw new IllegalArgumentException("Buffer capacity must be positive.");
        }
        this.capacity = capacity;
    }

    public synchronized void produceBid(Bid bid) throws InterruptedException {
        if (bid == null) {
            throw new IllegalArgumentException("Bid cannot be null.");
        }
        while (buffer.size() == capacity) {
            wait();
        }
        buffer.offer(bid);
        System.out.printf("Added Bid #%d ($%.2f), queue size: %d\n",
                bid.getBidId(), bid.getBidAmount(), buffer.size());
        notifyAll();
    }

    public synchronized Bid consumeBid() throws InterruptedException {
        while (buffer.isEmpty()) {
            wait();
        }
        Bid bid = buffer.poll();
        System.out.println("Picked Bid #" + bid.getBidId()
                + " (" + Thread.currentThread().getName() + "), left: " + buffer.size());
        notifyAll();
        return bid;
    }

    public synchronized int getQueueSize() {
        return buffer.size();
    }
}

