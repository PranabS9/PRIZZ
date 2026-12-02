package multithreading;

import models.Bid;
import java.util.List;

public class BidConsumer extends Thread {
    private final BidBuffer buffer;
    private final List<Bid> storageSink;

    public BidConsumer(BidBuffer buffer, List<Bid> storageSink) {
        super("ConsumerThread");
        this.buffer = buffer;
        this.storageSink = storageSink;
    }

    @Override
    public void run() {
        try {
            while (!Thread.currentThread().isInterrupted()) {
                Bid bid = buffer.consumeBid();
                synchronized (storageSink) {
                    storageSink.add(bid);
                }
                Thread.sleep(60);
            }
        } catch (InterruptedException e) {
            System.out.println("Consumer thread stopped.");
            Thread.currentThread().interrupt();
        }
    }
}

