package app;

import arrays.PricingMatrix;
import collections.BidComparators;
import collections.BidPriorityQueue;
import collections.RequestDispatcherQueue;
import database.BookingDAO;
import database.DatabaseHelper;
import database.RequestDAO;
import database.TransactionManager;
import database.UserDAO;
import enums.RequestStatus;
import exceptions.DatabaseOperationException;
import exceptions.InsufficientFundsException;
import exceptions.InvalidBidException;
import fileio.CsvFileHandler;
import fileio.ReportFormatter;
import generics.Result;
import models.Bid;
import models.Booking;
import models.Customer;
import models.ServiceRequest;
import models.User;
import multithreading.AsyncAuditService;
import multithreading.BidBuffer;
import multithreading.BidConsumer;
import multithreading.BidProducer;
import streams.AnalyticsEngine;

import java.io.IOException;
import java.util.*;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;

public class PrizzConsoleApp {

    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);

        PricingMatrix pricingMatrix = new PricingMatrix();
        AnalyticsEngine analyticsEngine = new AnalyticsEngine();
        BidPriorityQueue bidPriorityQueue = new BidPriorityQueue();
        RequestDispatcherQueue dispatcherQueue = new RequestDispatcherQueue();
        AsyncAuditService auditService = new AsyncAuditService(2);

        DatabaseHelper dbHelper = new DatabaseHelper();
        UserDAO userDao = new UserDAO();
        RequestDAO requestDao = new RequestDAO();
        BookingDAO bookingDao = new BookingDAO();
        TransactionManager txManager = new TransactionManager();

        List<Bid> liveBids = new ArrayList<>();
        Set<String> uniqueCategories = new HashSet<>();
        Map<Integer, Customer> customerRegistry = new HashMap<>();

        Customer c1 = new Customer(101, "Alice Walker", "alice@prizz.io", 1500.0, 250);
        Customer c2 = new Customer(102, "Bob Vance", "bob@vance.com", 850.0, 110);
        customerRegistry.put(c1.getUserId(), c1);
        customerRegistry.put(c2.getUserId(), c2);

        uniqueCategories.add("Logistics & Transport");
        uniqueCategories.add("Heavy Equipment Rigging");
        uniqueCategories.add("Emergency Warehousing");

        ServiceRequest req1 = new ServiceRequest(501, 101, "Warehouse Pallet Transport",
                "Move 150 pallets from Dock A to Central Warehouse", 600.0);
        dispatcherQueue.enqueueStandardRequest(req1);

        try {
            dbHelper.initTables();
            dbHelper.seedSampleData(userDao, requestDao);
        } catch (DatabaseOperationException e) {
            System.err.println("Database setup warning: " + e.getMessage());
        }

        System.out.println("PRIZZ Logistics Marketplace");

        boolean running = true;

        while (running) {
            System.out.println("\nPRIZZ Menu:");
            System.out.println("  1. View Users and Rate Card");
            System.out.println("  2. Dispatch Next Job Request");
            System.out.println("  3. Run Live Bidding Simulation");
            System.out.println("  4. Check Winning and Sorted Bids");
            System.out.println("  5. View Bid Summary and Stats");
            System.out.println("  6. Export Bids and Save Report");
            System.out.println("  7. Test Invalid Bid and Balance Check");
            System.out.println("  8. Manage Requests in Database");
            System.out.println("  9. Make Booking and Pay Provider");
            System.out.println(" 10. Exit");
            System.out.print("Enter choice (1-10): ");

            String input = scanner.nextLine().trim();

            try {
                int choice = Integer.parseInt(input);

                switch (choice) {
                    case 1:
                        System.out.println("\nUsers and Rate Card");
                        for (Map.Entry<Integer, Customer> entry : customerRegistry.entrySet()) {
                            System.out.println("  " + entry.getValue().getProfileSummary());
                        }
                        pricingMatrix.displayMatrix();
                        double base = 500.0;
                        double adjusted = pricingMatrix.calculateAdjustedBudget(base, 2, 0);
                        System.out.printf("  Sample: Base $%.2f -> Emergency in Metro: $%.2f\n", base, adjusted);
                        auditService.submitAuditTask("PRICING_CALCULATION", "Base: " + base + ", Adjusted: " + adjusted);
                        break;

                    case 2:
                        System.out.println("\nJob Request Dispatch");
                        ServiceRequest emergencyReq = new ServiceRequest(999, 102, "Urgent Medical Supply Delivery",
                                "Same day van needed", 3500.0);
                        dispatcherQueue.enqueueEmergencyRequest(emergencyReq);
                        System.out.println("  Added urgent request at front. Pending: " + dispatcherQueue.pendingCount());
                        ServiceRequest dispatched = dispatcherQueue.dispatchNext();
                        System.out.println("  Dispatched next: " + dispatched);
                        break;

                    case 3:
                        System.out.println("\nLive Bidding Simulation");
                        BidBuffer buffer = new BidBuffer(3);
                        BidProducer producer = new BidProducer(buffer, 501, 4);
                        BidConsumer consumer = new BidConsumer(buffer, liveBids);

                        Thread producerThread = new Thread(producer, "ProducerThread");
                        consumer.start();
                        producerThread.start();

                        producerThread.join();
                        Thread.sleep(400);
                        consumer.interrupt();
                        consumer.join();

                        System.out.println("  Total bids received: " + liveBids.size());
                        Future<Double> totalFuture = auditService.calculateTotalAsync(liveBids);
                        System.out.printf("  Total quoted amount: $%.2f\n", totalFuture.get());
                        auditService.scheduleReminder("Check new bids for Request #501", 1);
                        auditService.submitAuditTask("CONCURRENT_BIDDING", "Total bids captured: " + liveBids.size());
                        break;

                    case 4:
                        System.out.println("\nWinning and Sorted Bids");
                        seedBidsIfEmpty(liveBids);

                        for (Bid b : liveBids) {
                            bidPriorityQueue.addBid(b);
                        }
                        System.out.println("  Current bids:");
                        bidPriorityQueue.printAllRankedBids();

                        Bid winningBid = bidPriorityQueue.pollWinningBid();
                        System.out.println("  Lowest bid: " + winningBid);

                        System.out.println("  Bids from highest to lowest:");
                        liveBids.sort(BidComparators.BY_PRICE_DESC);
                        for (Bid b : liveBids) {
                            System.out.println("    " + b);
                        }
                        break;

                    case 5:
                        System.out.println("\nBid Summary and Stats");
                        seedBidsIfEmpty(liveBids);

                        double budgetCeiling = 300.0;
                        List<Bid> affordable = analyticsEngine.filterBidsUnderCeiling(
                                liveBids, budgetCeiling, (b, limit) -> b.getBidAmount() <= limit);
                        System.out.println("  Bids under $" + budgetCeiling + ": " + affordable);

                        double totalVol = analyticsEngine.calculateTotalBiddedVolume(liveBids);
                        System.out.printf("  Total bid value: $%.2f\n", totalVol);

                        Map<Integer, Double> avgByReq = analyticsEngine.calculateAverageBidPerRequest(liveBids);
                        System.out.println("  Average per request: " + avgByReq);

                        Map<Integer, Long> countByReq = analyticsEngine.countBidsPerRequest(liveBids);
                        System.out.println("  Bids per request: " + countByReq);

                        Map<Boolean, List<Bid>> parts = analyticsEngine.partitionByBudget(liveBids, budgetCeiling);
                        System.out.println("  Within budget ($" + budgetCeiling + "): " + parts.get(true).size()
                                + " | Above budget: " + parts.get(false).size());

                        Optional<Bid> minBid = analyticsEngine.findLowestBid(liveBids);
                        minBid.ifPresent(b -> System.out.println("  Cheapest bid: " + b));

                        System.out.println("  Any bid under $200: " + analyticsEngine.hasBidUnder(liveBids, 200.0));
                        System.out.println("  All proposals: " + analyticsEngine.joinProposalText(liveBids));
                        System.out.println("  Top slice (2nd and 3rd): " + analyticsEngine.getBidSlice(liveBids, 1, 2));
                        System.out.println("  " + analyticsEngine.buildTimestampedSummary(liveBids));
                        break;

                    case 6:
                        System.out.println("\nExport Bids and Report");
                        seedBidsIfEmpty(liveBids);
                        String csvFile = "prizz_bids_export.csv";
                        CsvFileHandler.exportBidsToCsv(csvFile, liveBids);
                        System.out.println("  Saved " + liveBids.size() + " bids to " + csvFile);

                        List<Bid> loaded = CsvFileHandler.importBidsFromCsv(csvFile);
                        System.out.println("  Loaded " + loaded.size() + " bids back from " + csvFile);

                        String card = ReportFormatter.buildRequestCard(req1);
                        String table = ReportFormatter.buildBidSummaryTable(loaded);
                        String fullReport = card + "\n" + table + "\n" + analyticsEngine.buildTimestampedSummary(loaded) + "\n";

                        String reportFile = "prizz_report.txt";
                        CsvFileHandler.saveTextReport(reportFile, fullReport);
                        System.out.println("  Saved report to " + reportFile);
                        System.out.println(table);
                        break;

                    case 7:
                        System.out.println("\nValidation Checks");
                        try {
                            validateAndProcessBid(new Bid(99, 501, 999, -50.0, "Negative price test", new Date()));
                        } catch (InvalidBidException ex) {
                            System.err.println("  Rejected invalid bid: " + ex);
                        }

                        try {
                            simulateWalletDeduction(c2, 5000.0);
                        } catch (InsufficientFundsException ex) {
                            System.err.println("  Rejected payment: " + ex);
                        }
                        break;

                    case 8:
                        runDatabaseMenu(scanner, dbHelper, userDao, requestDao);
                        break;

                    case 9:
                        runBookingTransaction(scanner, userDao, requestDao, bookingDao, txManager);
                        break;

                    case 10:
                        System.out.println("Closing PRIZZ...");
                        auditService.shutdown();
                        running = false;
                        break;

                    default:
                        System.out.println("Enter a number between 1 and 10.");
                }
            } catch (NumberFormatException e) {
                System.err.println("Please enter a valid number.");
            } catch (InterruptedException e) {
                System.err.println("Thread interrupted: " + e.getMessage());
                Thread.currentThread().interrupt();
            } catch (ExecutionException e) {
                System.err.println("Callable task failed: " + e.getMessage());
            } catch (IOException e) {
                System.err.println("File error: " + e.getMessage());
            } catch (Exception e) {
                System.err.println("Error: " + e.getMessage());
            }
        }
        scanner.close();
    }

    private static void seedBidsIfEmpty(List<Bid> bids) {
        if (bids.isEmpty()) {
            bids.add(new Bid(1, 501, 201, 420.0, "Standard freight van", new Date()));
            bids.add(new Bid(2, 501, 202, 290.0, "Refrigerated lift-gate truck", new Date()));
            bids.add(new Bid(3, 502, 203, 185.0, "Courier van express", new Date()));
            bids.add(new Bid(4, 501, 204, 375.0, "Heavy-duty trailer", new Date()));
        }
    }

    private static void runDatabaseMenu(Scanner scanner, DatabaseHelper dbHelper, UserDAO userDao, RequestDAO requestDao) {
        System.out.println("\nDatabase Requests");
        System.out.println("  1. View all users");
        System.out.println("  2. View all requests");
        System.out.println("  3. Add new request");
        System.out.println("  4. Find request by ID");
        System.out.println("  5. Change request status");
        System.out.println("  6. Remove request by ID");
        System.out.println("  7. Check database info");
        System.out.print("Pick an option (1-7): ");

        int sub = readInt(scanner);
        try {
            switch (sub) {
                case 1:
                    List<User> users = userDao.findAll();
                    for (User u : users) {
                        System.out.println("  " + u.getProfileSummary());
                    }
                    break;
                case 2:
                    List<ServiceRequest> list = requestDao.findAll();
                    for (ServiceRequest r : list) {
                        System.out.println("  " + r);
                    }
                    break;
                case 3:
                    System.out.print("Request ID: ");
                    int reqId = readInt(scanner);
                    System.out.print("Customer ID (e.g. 101): ");
                    int custId = readInt(scanner);
                    System.out.print("Title: ");
                    String title = scanner.nextLine().trim();
                    System.out.print("Description: ");
                    String desc = scanner.nextLine().trim();
                    System.out.print("Budget: ");
                    double budget = readDouble(scanner);
                    if (reqId <= 0 || custId <= 0 || title.isEmpty() || budget <= 0) {
                        System.out.println("Invalid ID, title, or budget.");
                        break;
                    }
                    if (requestDao.findById(reqId) != null) {
                        System.out.println(Result.failure("Request ID #" + reqId + " already exists"));
                        break;
                    }
                    ServiceRequest newReq = new ServiceRequest(reqId, custId, title, desc, budget);
                    requestDao.create(newReq);
                    System.out.println(Result.success("Saved request to database", newReq));
                    break;
                case 4:
                    System.out.print("Enter Request ID: ");
                    int findId = readInt(scanner);
                    ServiceRequest found = requestDao.findById(findId);
                    if (found != null) {
                        System.out.println(Result.success("Request found", found));
                    } else {
                        System.out.println(Result.failure("Request #" + findId + " not found"));
                    }
                    break;
                case 5:
                    System.out.print("Enter Request ID to update: ");
                    int updId = readInt(scanner);
                    ServiceRequest existing = requestDao.findById(updId);
                    if (existing == null) {
                        System.out.println("Request not found.");
                        break;
                    }
                    System.out.print("New status (OPEN, ACCEPTED, IN_PROGRESS, COMPLETED, CANCELLED): ");
                    String statusText = scanner.nextLine().trim().toUpperCase();
                    existing.setStatus(RequestStatus.valueOf(statusText));
                    requestDao.update(existing);
                    System.out.println("Updated: " + existing);
                    break;
                case 6:
                    System.out.print("Enter Request ID to delete: ");
                    int delId = readInt(scanner);
                    requestDao.delete(delId);
                    System.out.println("Deleted request #" + delId + " if it existed.");
                    break;
                case 7:
                    dbHelper.printMetadata();
                    break;
                default:
                    System.out.println("Invalid DB action.");
            }
        } catch (DatabaseOperationException e) {
            System.err.println("DB error [" + e.getErrorCode() + "]: " + e.getMessage());
        } catch (IllegalArgumentException e) {
            System.err.println("Invalid status value.");
        }
    }

    private static void runBookingTransaction(Scanner scanner, UserDAO userDao, RequestDAO requestDao,
                                              BookingDAO bookingDao, TransactionManager txManager) {
        System.out.println("\nBooking and Payment");
        try {
            System.out.println("Current users in DB:");
            for (User u : userDao.findAll()) {
                System.out.println("  " + u);
            }

            System.out.print("Booking ID (e.g. 1001): ");
            int bookingId = readInt(scanner);
            System.out.print("Request ID (e.g. 501): ");
            int requestId = readInt(scanner);
            System.out.print("Customer ID (e.g. 101): ");
            int customerId = readInt(scanner);
            System.out.print("Provider ID (e.g. 201): ");
            int providerId = readInt(scanner);
            System.out.print("Payment Amount: ");
            double amount = readDouble(scanner);

            if (amount <= 0) {
                System.out.println(Result.failure("Amount must be positive."));
                return;
            }
            if (userDao.findById(providerId) == null) {
                System.out.println(Result.failure("Provider #" + providerId + " does not exist."));
                return;
            }

            Booking existingBooking = bookingDao.findById(bookingId);
            if (existingBooking != null && Boolean.TRUE.equals(existingBooking.getPaymentCompleted())) {
                System.out.println(Result.failure("Booking #" + bookingId + " is already paid."));
                return;
            }
            if (existingBooking == null) {
                Booking b = new Booking(bookingId, requestId, customerId, providerId, amount);
                bookingDao.create(b);
            }

            boolean paid = txManager.executeBookingPayment(bookingId, customerId, providerId, amount);
            if (paid) {
                ServiceRequest sr = requestDao.findById(requestId);
                if (sr != null) {
                    sr.setStatus(RequestStatus.ACCEPTED);
                    requestDao.update(sr);
                }
                Booking updated = bookingDao.findById(bookingId);
                System.out.println(Result.success("Escrow payment committed", updated));
            }

            System.out.println("Bookings in DB:");
            for (Booking b : bookingDao.findAll()) {
                System.out.println("  " + b);
            }
        } catch (InsufficientFundsException e) {
            System.err.println("Transaction stopped: " + e.getMessage());
        } catch (DatabaseOperationException e) {
            System.err.println("Transaction failed: " + e.getMessage());
        }
    }

    private static int readInt(Scanner scanner) {
        while (true) {
            String text = scanner.nextLine().trim();
            try {
                return Integer.parseInt(text);
            } catch (NumberFormatException e) {
                System.out.print("Enter a valid integer: ");
            }
        }
    }

    private static double readDouble(Scanner scanner) {
        while (true) {
            String text = scanner.nextLine().trim();
            try {
                return Double.parseDouble(text);
            } catch (NumberFormatException e) {
                System.out.print("Enter a valid decimal number: ");
            }
        }
    }

    private static void validateAndProcessBid(Bid bid) throws InvalidBidException {
        if (bid.getBidAmount() <= 0) {
            throw new InvalidBidException("Bid amount must be positive. Provided: $" + bid.getBidAmount());
        }
    }

    private static void simulateWalletDeduction(Customer customer, double amount) throws InsufficientFundsException {
        if (customer.getWalletBalance() < amount) {
            throw new InsufficientFundsException(String.format(
                    "Customer #%d wallet balance ($%.2f) cannot cover payout ($%.2f).",
                    customer.getUserId(), customer.getWalletBalance(), amount));
        }
    }
}
