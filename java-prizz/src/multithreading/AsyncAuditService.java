package multithreading;

import models.Bid;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class AsyncAuditService {
    private final ExecutorService executorService;

    public AsyncAuditService(int threadPoolSize) {
        this.executorService = Executors.newFixedThreadPool(threadPoolSize);
    }

    public void submitAuditTask(String eventName, String details) {
        executorService.submit(() -> {
            String threadName = Thread.currentThread().getName();
            System.out.printf("Log [%s]: %s - %s\n",
                    threadName, eventName, details);
        });
    }

    public Future<Double> calculateTotalAsync(List<Bid> bids) {
        Callable<Double> task = () -> {
            double sum = 0.0;
            for (Bid b : bids) {
                sum += b.getBidAmount();
            }
            return sum;
        };
        return executorService.submit(task);
    }

    public void scheduleReminder(String msg, int delaySeconds) {
        ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
        scheduler.schedule(() -> {
            System.out.println("Reminder: " + msg);
            scheduler.shutdown();
        }, delaySeconds, TimeUnit.SECONDS);
    }

    public void shutdown() {
        executorService.shutdown();
        try {
            if (!executorService.awaitTermination(2, TimeUnit.SECONDS)) {
                executorService.shutdownNow();
            }
        } catch (InterruptedException e) {
            executorService.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}

