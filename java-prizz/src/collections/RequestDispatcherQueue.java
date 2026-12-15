package collections;

import models.ServiceRequest;

import java.util.ArrayDeque;
import java.util.Deque;

public class RequestDispatcherQueue {
    private final Deque<ServiceRequest> dispatchQueue;

    public RequestDispatcherQueue() {
        this.dispatchQueue = new ArrayDeque<>();
    }

    public synchronized void enqueueStandardRequest(ServiceRequest request) {
        if (request != null) {
            dispatchQueue.addLast(request);
        }
    }

    public synchronized void enqueueEmergencyRequest(ServiceRequest request) {
        if (request != null) {
            dispatchQueue.addFirst(request);
        }
    }

    public synchronized ServiceRequest dispatchNext() {
        return dispatchQueue.pollFirst();
    }

    public synchronized boolean containsRequestId(int requestId) {
        for (ServiceRequest req : dispatchQueue) {
            if (req.getRequestId() != null && req.getRequestId() == requestId) {
                return true;
            }
        }
        return false;
    }

    public synchronized int pendingCount() {
        return dispatchQueue.size();
    }

    public synchronized boolean hasPending() {
        return !dispatchQueue.isEmpty();
    }
}

