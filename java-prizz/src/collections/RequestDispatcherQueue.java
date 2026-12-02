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
        dispatchQueue.addLast(request);
    }

    public synchronized void enqueueEmergencyRequest(ServiceRequest request) {
        dispatchQueue.addFirst(request);
    }

    public synchronized ServiceRequest dispatchNext() {
        return dispatchQueue.pollFirst();
    }

    public synchronized int pendingCount() {
        return dispatchQueue.size();
    }

    public synchronized boolean hasPending() {
        return !dispatchQueue.isEmpty();
    }
}

