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
import models.ServiceProvider;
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
        Customer c2 = new Customer(102, "Bob Vance", "bob@vance.com", 200.0, 110);
        customerRegistry.put(c1.getUserId(), c1);
        customerRegistry.put(c2.getUserId(), c2);

        ServiceProvider sampleProvider = new ServiceProvider(201, "FastFreight Co", "dispatch@fastfreight.io", 400.0, 4.8);
        sampleProvider.addSkill("Cold Chain");
        sampleProvider.addSkill("Heavy Freight");

        uniqueCategories.add("Logistics");
        uniqueCategories.add("Heavy Freight");
        uniqueCategories.add("Warehousing");

        ServiceRequest defaultReq = new ServiceRequest(501, 101, "Warehouse Pallet Transport",
                "Move 150 pallets from Dock A to Central Warehouse", 600.0);
        dispatcherQueue.enqueueStandardRequest(defaultReq);

        try {
            dbHelper.initTables();
            dbHelper.seedSampleData(userDao, requestDao);
        } catch (DatabaseOperationException e) {
            System.err.println("Database warning: " + e.getMessage());
        }

        System.out.println("PRIZZ Logistics Marketplace");
        boolean running = true;

        while (running) {
            printMainMenu();
            if (!scanner.hasNextLine()) {
                auditService.shutdown();
                break;
            }
            String input = scanner.nextLine().trim();

            try {
                int choice = Integer.parseInt(input);
                switch (choice) {
                    case 1:
                        viewUsersAndRates(userDao, customerRegistry, sampleProvider, uniqueCategories, pricingMatrix, auditService);
                        break;
                    case 2:
                        dispatchNextRequest(requestDao, dispatcherQueue);
                        break;
                    case 3:
                        runLiveBidding(liveBids, auditService);
                        break;
                    case 4:
                        rankAndSortBids(liveBids, bidPriorityQueue);
                        break;
                    case 5:
                        showBidAnalytics(liveBids, analyticsEngine);
                        break;
                    case 6:
                        exportAndSaveReport(liveBids, defaultReq, analyticsEngine);
                        break;
                    case 7:
                        runValidationChecks(customerRegistry.getOrDefault(102, c2));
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
                System.err.println("Background task failed: " + e.getMessage());
            } catch (IOException e) {
                System.err.println("File error: " + e.getMessage());
            } catch (Exception e) {
                System.err.println("Error: " + e.getMessage());
            }
        }
        scanner.close();
    }

    private static void printMainMenu() {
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
    }

    private static void viewUsersAndRates(UserDAO userDao, Map<Integer, Customer> customerRegistry,
                                          ServiceProvider sampleProvider, Set<String> uniqueCategories,
                                          PricingMatrix pricingMatrix, AsyncAuditService auditService) {
        System.out.println("\nUsers and Rate Card");
        List<User> displayUsers = new ArrayList<>();
        try {
            List<User> dbUsers = userDao.findAll();
            for (User u : dbUsers) {
                if (u instanceof Customer) {
                    customerRegistry.put(u.getUserId(), (Customer) u);
                } else if (u instanceof ServiceProvider) {
                    ServiceProvider sp = (ServiceProvider) u;
                    for (String skill : sampleProvider.getSkillSet()) {
                        sp.addSkill(skill);
                    }
                }
            }
            displayUsers.addAll(dbUsers);
        } catch (DatabaseOperationException e) {
            displayUsers.addAll(customerRegistry.values());
            displayUsers.add(sampleProvider);
        }

        System.out.print(ReportFormatter.formatUserSummaries(displayUsers));
        System.out.println("  Categories: " + uniqueCategories);
        pricingMatrix.displayMatrix();
        double base = 500.0;
        double adjusted = pricingMatrix.calculateAdjustedBudget(base, 2, 0);
        System.out.printf("  Sample: Base $%.2f -> Emergency in Metro: $%.2f\n", base, adjusted);
        auditService.submitAuditTask("RATE_CHECK", "Base: " + base + ", Adjusted: " + adjusted);
    }

    private static void dispatchNextRequest(RequestDAO requestDao, RequestDispatcherQueue dispatcherQueue) {
        System.out.println("\nJob Request Dispatch");
        try {
            for (ServiceRequest r : requestDao.findAll()) {
                if (r.getStatus() == RequestStatus.OPEN
                        && r.getRequestId() != null
                        && !dispatcherQueue.containsRequestId(r.getRequestId())) {
                    dispatcherQueue.enqueueStandardRequest(r);
                }
            }
        } catch (DatabaseOperationException e) {
            System.err.println("  Database sync skipped: " + e.getMessage());
        }

        if (!dispatcherQueue.containsRequestId(999)) {
            ServiceRequest emergencyReq = new ServiceRequest(999, 102, "Urgent Medical Supply Delivery",
                    "Same day van needed", 3500.0);
            dispatcherQueue.enqueueEmergencyRequest(emergencyReq);
        }
        System.out.println("  Added urgent request at front. Pending: " + dispatcherQueue.pendingCount());
        if (dispatcherQueue.hasPending()) {
            ServiceRequest dispatched = dispatcherQueue.dispatchNext();
            System.out.println("  Dispatched next: " + dispatched);
        } else {
            System.out.println("  No pending requests.");
        }
    }

    private static void runLiveBidding(List<Bid> liveBids, AsyncAuditService auditService)
            throws InterruptedException, ExecutionException {
        System.out.println("\nLive Bidding Simulation");
        liveBids.clear();
        BidBuffer buffer = new BidBuffer(3);
        BidProducer producer = new BidProducer(buffer, 501, 4);
        BidConsumer consumer = new BidConsumer(buffer, liveBids);

        Thread producerThread = new Thread(producer, "ProducerThread");
        consumer.start();
        producerThread.start();

        producerThread.join();
        int waitedMs = 0;
        while (buffer.getQueueSize() > 0 && waitedMs < 2000) {
            Thread.sleep(20);
            waitedMs += 20;
        }
        consumer.interrupt();
        consumer.join();

        System.out.println("  Total bids received: " + liveBids.size());
        Future<Double> totalFuture = auditService.calculateTotalAsync(liveBids);
        System.out.printf("  Total quoted amount: $%.2f\n", totalFuture.get());
        auditService.scheduleReminder("Check new bids for Request #501", 150);
        auditService.submitAuditTask("LIVE_BIDDING", "Total bids: " + liveBids.size());
    }

    private static void rankAndSortBids(List<Bid> liveBids, BidPriorityQueue bidPriorityQueue) {
        System.out.println("\nWinning and Sorted Bids");
        seedBidsIfEmpty(liveBids);
        bidPriorityQueue.clear();
        for (Bid b : liveBids) {
            bidPriorityQueue.addBid(b);
        }
        System.out.println("  Queue size: " + bidPriorityQueue.size());
        System.out.println("  Current bids:");
        bidPriorityQueue.printAllRankedBids();

        System.out.println("  Top peek: " + bidPriorityQueue.peekWinningBid());
        Bid winningBid = bidPriorityQueue.pollWinningBid();
        System.out.println("  Lowest bid polled: " + winningBid);
        System.out.println("  Remaining in queue: " + (bidPriorityQueue.isEmpty() ? 0 : bidPriorityQueue.size()));

        System.out.println("  Bids from highest to lowest:");
        liveBids.sort(BidComparators.BY_PRICE_DESC);
        for (Bid b : liveBids) {
            System.out.println("    " + b);
        }
    }

    private static void showBidAnalytics(List<Bid> liveBids, AnalyticsEngine analyticsEngine) {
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

        analyticsEngine.findLowestBid(liveBids).ifPresent(b -> System.out.println("  Cheapest bid: " + b));
        analyticsEngine.findHighestBid(liveBids).ifPresent(b -> System.out.println("  Highest bid: " + b));
        analyticsEngine.findFirstForRequest(liveBids, 501).ifPresent(b -> System.out.println("  First for #501: " + b));

        System.out.println("  Any bid under $200: " + analyticsEngine.hasBidUnder(liveBids, 200.0));
        System.out.println("  Unique proposals: " + analyticsEngine.extractUniqueProposals(liveBids));
        System.out.println("  Joined proposals: " + analyticsEngine.joinProposalText(liveBids));
        System.out.println("  Top slice (2nd and 3rd): " + analyticsEngine.getBidSlice(liveBids, 1, 2));
        System.out.println("  " + analyticsEngine.buildTimestampedSummary(liveBids));
    }

    private static void exportAndSaveReport(List<Bid> liveBids, ServiceRequest defaultReq,
                                            AnalyticsEngine analyticsEngine) throws IOException {
        System.out.println("\nExport Bids and Report");
        seedBidsIfEmpty(liveBids);
        String csvFile = "prizz_bids_export.csv";
        CsvFileHandler.exportBidsToCsv(csvFile, liveBids);
        System.out.println("  Saved " + liveBids.size() + " bids to " + csvFile);

        List<Bid> loaded = CsvFileHandler.importBidsFromCsv(csvFile);
        if (!loaded.isEmpty()) {
            liveBids.clear();
            liveBids.addAll(loaded);
        }
        System.out.println("  Loaded " + loaded.size() + " bids back into memory from " + csvFile);

        String card = ReportFormatter.buildRequestCard(defaultReq);
        String table = ReportFormatter.buildBidSummaryTable(liveBids);
        String fullReport = card + "\n" + table + "\n" + analyticsEngine.buildTimestampedSummary(liveBids) + "\n";

        String reportFile = "prizz_report.txt";
        CsvFileHandler.saveTextReport(reportFile, fullReport);
        System.out.println("  Saved report to " + reportFile);
        System.out.println(table);
    }

    private static void runValidationChecks(Customer sampleCustomer) {
        System.out.println("\nValidation Checks");
        try {
            validateAndProcessBid(new Bid(99, 501, 999, -50.0, "Negative price test", new Date()));
        } catch (InvalidBidException ex) {
            System.err.println("  Rejected invalid bid: " + ex);
        }

        try {
            simulateWalletDeduction(sampleCustomer, 5000.0);
        } catch (InsufficientFundsException ex) {
            System.err.println("  Rejected payment: " + ex);
        }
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
        try {
            userDao.findAll();
        } catch (DatabaseOperationException e) {
            System.err.println("Database unavailable: " + e.getMessage());
            return;
        }

        System.out.println("  1. View all users");
        System.out.println("  2. View all requests");
        System.out.println("  3. Add new request");
        System.out.println("  4. Find request by ID");
        System.out.println("  5. Change request status");
        System.out.println("  6. Remove request by ID");
        System.out.println("  7. Check database info");
        System.out.print("Pick an option (1-7): ");

        Integer sub = readPositiveInt(scanner, true);
        if (sub == null) {
            return;
        }
        try {
            switch (sub) {
                case 1:
                    List<User> users = userDao.findAll();
                    System.out.print(ReportFormatter.formatUserSummaries(users));
                    break;
                case 2:
                    List<ServiceRequest> list = requestDao.findAll();
                    if (list.isEmpty()) {
                        System.out.println("  No requests found.");
                    } else {
                        for (ServiceRequest r : list) {
                            System.out.println("  " + r);
                        }
                    }
                    break;
                case 3:
                    System.out.print("Request ID: ");
                    Integer reqId = readPositiveInt(scanner, false);
                    if (reqId == null) return;
                    if (requestDao.findById(reqId) != null) {
                        System.out.println(Result.failure("Request ID #" + reqId + " already exists."));
                        break;
                    }
                    System.out.print("Customer ID (e.g. 101): ");
                    Integer custId = readPositiveInt(scanner, false);
                    if (custId == null) return;
                    User customer = userDao.findById(custId);
                    if (!(customer instanceof Customer)) {
                        System.out.println(Result.failure("Customer #" + custId + " does not exist."));
                        break;
                    }
                    System.out.print("Title: ");
                    String title = readNonEmptyText(scanner, "Title");
                    if (title == null) return;
                    System.out.print("Description: ");
                    String desc = readLineOrNull(scanner);
                    if (desc == null) return;
                    System.out.print("Budget: ");
                    Double budget = readPositiveDouble(scanner);
                    if (budget == null) return;

                    ServiceRequest newReq = new ServiceRequest(reqId, custId, title, desc, budget);
                    requestDao.create(newReq);
                    System.out.println(Result.success("Saved request", newReq));
                    break;
                case 4:
                    System.out.print("Enter Request ID: ");
                    Integer findId = readPositiveInt(scanner, false);
                    if (findId == null) return;
                    ServiceRequest found = requestDao.findById(findId);
                    if (found != null) {
                        System.out.println(Result.success("Request found", found));
                    } else {
                        System.out.println(Result.failure("Request #" + findId + " not found"));
                    }
                    break;
                case 5:
                    System.out.print("Enter Request ID to update: ");
                    Integer updId = readPositiveInt(scanner, false);
                    if (updId == null) return;
                    ServiceRequest existing = requestDao.findById(updId);
                    if (existing == null) {
                        System.out.println(Result.failure("Request #" + updId + " not found."));
                        break;
                    }
                    System.out.print("New status (OPEN, ACCEPTED, IN_PROGRESS, COMPLETED, CANCELLED): ");
                    String statusText = readLineOrNull(scanner);
                    if (statusText == null || statusText.isEmpty()) {
                        System.out.println("Status cannot be empty.");
                        break;
                    }
                    existing.setStatus(RequestStatus.valueOf(statusText.toUpperCase()));
                    requestDao.update(existing);
                    System.out.println("Updated: " + existing);
                    break;
                case 6:
                    System.out.print("Enter Request ID to delete: ");
                    Integer delId = readPositiveInt(scanner, false);
                    if (delId == null) return;
                    requestDao.delete(delId);
                    System.out.println("Deleted request #" + delId + ".");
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
            List<User> users = userDao.findAll();
            System.out.println("Current users in DB:");
            for (User u : users) {
                System.out.println("  " + u);
            }

            System.out.print("Booking ID (e.g. 1001): ");
            Integer bookingId = readPositiveInt(scanner, false);
            if (bookingId == null) return;
            System.out.print("Request ID (e.g. 501): ");
            Integer requestId = readPositiveInt(scanner, false);
            if (requestId == null) return;
            System.out.print("Customer ID (e.g. 101): ");
            Integer customerId = readPositiveInt(scanner, false);
            if (customerId == null) return;
            System.out.print("Provider ID (e.g. 201): ");
            Integer providerId = readPositiveInt(scanner, false);
            if (providerId == null) return;
            System.out.print("Payment Amount: ");
            Double amount = readPositiveDouble(scanner);
            if (amount == null) return;

            ServiceRequest req = requestDao.findById(requestId);
            if (req == null) {
                System.out.println(Result.failure("Request #" + requestId + " does not exist."));
                return;
            }
            User custUser = userDao.findById(customerId);
            if (!(custUser instanceof Customer)) {
                System.out.println(Result.failure("Customer #" + customerId + " does not exist."));
                return;
            }
            User provUser = userDao.findById(providerId);
            if (!(provUser instanceof ServiceProvider)) {
                System.out.println(Result.failure("Provider #" + providerId + " does not exist."));
                return;
            }
            Booking existingBooking = bookingDao.findById(bookingId);
            if (existingBooking != null && Boolean.TRUE.equals(existingBooking.getPaymentCompleted())) {
                System.out.println(Result.failure("Booking #" + bookingId + " is already paid."));
                return;
            }
            boolean createdNow = false;
            if (existingBooking == null) {
                Booking b = new Booking(bookingId, requestId, customerId, providerId, amount);
                bookingDao.create(b);
                createdNow = true;
            } else {
                Booking updatedDraft = new Booking(bookingId, requestId, customerId, providerId, amount);
                bookingDao.update(updatedDraft);
            }

            try {
                boolean paid = txManager.executeBookingPayment(bookingId, customerId, providerId, amount);
                if (paid) {
                    req.setStatus(RequestStatus.ACCEPTED);
                    requestDao.update(req);
                    Booking updated = bookingDao.findById(bookingId);
                    System.out.println(Result.success("Payment completed", updated));
                }
            } catch (InsufficientFundsException | DatabaseOperationException e) {
                if (createdNow) {
                    try {
                        bookingDao.delete(bookingId);
                    } catch (DatabaseOperationException cleanupErr) {
                        System.err.println("Cleanup failed: " + cleanupErr.getMessage());
                    }
                }
                throw e;
            }

            System.out.println("Bookings in DB:");
            for (Booking b : bookingDao.findAll()) {
                System.out.println("  " + b);
            }
        } catch (InsufficientFundsException e) {
            System.err.println("Payment stopped: " + e.getMessage());
        } catch (DatabaseOperationException e) {
            System.err.println("Transaction failed: " + e.getMessage());
        }
    }

    private static String readLineOrNull(Scanner scanner) {
        if (!scanner.hasNextLine()) {
            return null;
        }
        return scanner.nextLine().trim();
    }

    private static String readNonEmptyText(Scanner scanner, String label) {
        while (true) {
            String text = readLineOrNull(scanner);
            if (text == null) {
                return null;
            }
            if (!text.isEmpty()) {
                return text;
            }
            System.out.print(label + " cannot be empty. Enter again: ");
        }
    }

    private static Integer readPositiveInt(Scanner scanner, boolean allowMenuRangeOnly) {
        while (true) {
            String text = readLineOrNull(scanner);
            if (text == null) {
                return null;
            }
            try {
                int val = Integer.parseInt(text);
                if (val <= 0) {
                    if (allowMenuRangeOnly) {
                        System.out.println("Invalid DB action.");
                        return null;
                    }
                    System.out.print("Enter a positive integer: ");
                    continue;
                }
                return val;
            } catch (NumberFormatException e) {
                if (allowMenuRangeOnly) {
                    System.out.println("Invalid DB action.");
                    return null;
                }
                System.out.print("Enter a valid positive integer: ");
            }
        }
    }

    private static Double readPositiveDouble(Scanner scanner) {
        while (true) {
            String text = readLineOrNull(scanner);
            if (text == null) {
                return null;
            }
            try {
                double val = Double.parseDouble(text);
                if (!Double.isFinite(val) || val <= 0) {
                    System.out.print("Enter a positive finite number: ");
                    continue;
                }
                return val;
            } catch (NumberFormatException e) {
                System.out.print("Enter a valid positive number: ");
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
