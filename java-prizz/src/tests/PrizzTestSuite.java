package tests;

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
import fileio.CsvFileHandler;
import fileio.ReportFormatter;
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

import java.io.File;
import java.io.FileWriter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Map;

public class PrizzTestSuite {
    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) throws Exception {
        testPricingMatrix();
        testDispatcherAndPriorityQueue();
        testAnalyticsEngine();
        testCsvExportImportAndErrors();
        testMultithreadingBufferAndCallable();
        testJdbcCrudAndTransaction();

        System.out.println("\nSummary: " + passed + " passed, " + failed + " failed");
        if (failed > 0) {
            System.exit(1);
        }
    }

    private static void testPricingMatrix() {
        PricingMatrix pm = new PricingMatrix();
        check("PricingMatrix emergency metro", Math.abs(pm.calculateAdjustedBudget(500.0, 2, 0) - 875.0) < 0.001);
        boolean threwNegative = false;
        try {
            pm.calculateAdjustedBudget(-10.0, 0, 0);
        } catch (IllegalArgumentException e) {
            threwNegative = true;
        }
        check("PricingMatrix rejects negative budget", threwNegative);
    }

    private static void testDispatcherAndPriorityQueue() {
        RequestDispatcherQueue dq = new RequestDispatcherQueue();
        ServiceRequest normal = new ServiceRequest(1, 101, "Normal", "Desc", 200.0);
        ServiceRequest urgent = new ServiceRequest(2, 101, "Urgent", "Desc", 500.0);
        dq.enqueueStandardRequest(null);
        dq.enqueueStandardRequest(normal);
        dq.enqueueEmergencyRequest(urgent);
        check("Dispatcher containsRequestId tracks queued jobs", dq.containsRequestId(1) && dq.containsRequestId(2));
        check("Dispatcher deque LIFO emergency first", dq.dispatchNext().getRequestId() == 2);
        check("Dispatcher deque FIFO normal second", dq.dispatchNext().getRequestId() == 1);

        BidPriorityQueue pq = new BidPriorityQueue();
        Bid b1 = new Bid(1, 501, 201, 300.0, "Van", new Date());
        Bid b2 = new Bid(2, 501, 202, 150.0, "Express", new Date());
        pq.addBid(b1);
        pq.addBid(b2);
        check("PriorityQueue lowest bid first", pq.pollWinningBid().getBidId() == 2);

        List<Bid> list = new ArrayList<>(Arrays.asList(b2, b1));
        list.sort(BidComparators.BY_PRICE_DESC);
        check("Comparator BY_PRICE_DESC order", list.get(0).getBidId() == 1);
    }

    private static void testAnalyticsEngine() {
        AnalyticsEngine engine = new AnalyticsEngine();
        List<Bid> bids = Arrays.asList(
                new Bid(1, 501, 201, 200.0, "Van", new Date()),
                new Bid(2, 501, 202, 400.0, "Truck", new Date()),
                new Bid(3, 502, 203, 200.0, "Van", new Date())
        );
        check("Stream total volume", Math.abs(engine.calculateTotalBiddedVolume(bids) - 800.0) < 0.001);
        check("Stream filter count", engine.filterBidsUnderCeiling(bids, 250.0, (b, c) -> b.getBidAmount() <= c).size() == 2);
        Map<Boolean, List<Bid>> part = engine.partitionByBudget(bids, 250.0);
        check("Stream partitionByBudget", part.get(true).size() == 2 && part.get(false).size() == 1);
        check("Stream lowest bid Optional", engine.findLowestBid(bids).isPresent());
        check("Stream unique proposals distinct", engine.extractUniqueProposals(bids).size() == 2);
        check("Stream empty summary safe", engine.buildTimestampedSummary(Collections.emptyList()).contains("No bids available"));
        check("Stream engine handles null list", Math.abs(engine.calculateTotalBiddedVolume(null)) < 0.001);
    }

    private static void testCsvExportImportAndErrors() throws Exception {
        String testCsv = "prizz_test_bids.csv";
        String badCsv = "prizz_test_bad.csv";
        List<Bid> bids = Arrays.asList(
                new Bid(1, 501, 201, 210.0, "Fast, safe", new Date()),
                new Bid(2, 501, 202, 320.0, null, new Date())
        );
        CsvFileHandler.exportBidsToCsv(testCsv, bids);
        List<Bid> loaded = CsvFileHandler.importBidsFromCsv(testCsv);
        check("CSV export/import round-trip count", loaded.size() == 2);
        check("CSV missing file returns empty", CsvFileHandler.importBidsFromCsv("missing_no_file.csv").isEmpty());

        try (FileWriter fw = new FileWriter(badCsv)) {
            fw.write("bidId,requestId,providerId,bidAmount,proposalMessage\n");
            fw.write("1,501,201,notanumber,\"bad\"\n");
            fw.write("2,501,202,-10,\"neg\"\n");
            fw.write("0,501,203,180.0,\"zeroId\"\n");
            fw.write("3,501,203,180.0,\"ok\"\n");
        }
        List<Bid> cleaned = CsvFileHandler.importBidsFromCsv(badCsv);
        check("CSV skips malformed rows", cleaned.size() == 1 && cleaned.get(0).getBidId() == 3);

        String table = ReportFormatter.buildBidSummaryTable(bids);
        check("ReportFormatter handles null proposal", table.contains("320.00"));

        String card = ReportFormatter.formatUserSummaries(Collections.singletonList(
                new Customer(1, "Test User", "t@test.com", 100.0, 10)));
        check("Wildcard user summary formatter", card.contains("Loyalty Points: 10"));

        new File(testCsv).delete();
        new File(badCsv).delete();
    }

    private static void testMultithreadingBufferAndCallable() throws Exception {
        boolean badCap = false;
        try {
            new BidBuffer(0);
        } catch (IllegalArgumentException e) {
            badCap = true;
        }
        check("BidBuffer rejects non-positive capacity", badCap);

        List<Bid> sink = new ArrayList<>();
        BidBuffer buffer = new BidBuffer(2);
        Thread p = new Thread(new BidProducer(buffer, 501, 3));
        BidConsumer c = new BidConsumer(buffer, sink);
        c.start();
        p.start();
        p.join();
        int waited = 0;
        while (buffer.getQueueSize() > 0 && waited < 2000) {
            Thread.sleep(20);
            waited += 20;
        }
        c.interrupt();
        c.join();
        check("Producer-consumer processed 3 bids", sink.size() == 3);

        AsyncAuditService audit = new AsyncAuditService(1);
        double asyncTotal = audit.calculateTotalAsync(sink).get();
        audit.shutdown();
        check("Callable Future sum positive", asyncTotal > 0);
    }

    private static void testJdbcCrudAndTransaction() throws Exception {
        File dbFile = new File("prizz_database.db");
        boolean existedBefore = dbFile.exists();
        if (existedBefore) {
            dbFile.delete();
        }

        DatabaseHelper helper = new DatabaseHelper();
        UserDAO userDao = new UserDAO();
        RequestDAO requestDao = new RequestDAO();
        BookingDAO bookingDao = new BookingDAO();
        TransactionManager tx = new TransactionManager();

        helper.initTables();
        helper.seedSampleData(userDao, requestDao);

        User alice = userDao.findById(101);
        User provider = userDao.findById(201);
        check("UserDAO persists Customer loyalty points", alice instanceof Customer && ((Customer) alice).getLoyaltyPoints() == 250);
        check("UserDAO persists Provider rating", provider instanceof ServiceProvider && Math.abs(((ServiceProvider) provider).getRating() - 4.8) < 0.01);

        ServiceRequest r = new ServiceRequest(701, 101, "Test Req", "Desc", 400.0);
        requestDao.create(r);
        r.setStatus(RequestStatus.IN_PROGRESS);
        requestDao.update(r);
        check("RequestDAO CRUD update", requestDao.findById(701).getStatus() == RequestStatus.IN_PROGRESS);
        requestDao.delete(701);
        check("RequestDAO CRUD delete", requestDao.findById(701) == null);

        Booking b = new Booking(9001, 501, 101, 201, 300.0);
        bookingDao.create(b);
        check("TransactionManager commit", tx.executeBookingPayment(9001, 101, 201, 300.0));
        check("Transaction updates Alice balance", Math.abs(userDao.findById(101).getWalletBalance() - 1200.0) < 0.01);
        check("Transaction updates Provider balance", Math.abs(userDao.findById(201).getWalletBalance() - 700.0) < 0.01);

        boolean fundsRejected = false;
        try {
            tx.executeBookingPayment(9001, 102, 201, 5000.0);
        } catch (InsufficientFundsException e) {
            fundsRejected = true;
        }
        check("Transaction rejects insufficient funds", fundsRejected);

        boolean missingProviderRejected = false;
        try {
            tx.executeBookingPayment(9001, 101, 9999, 50.0);
        } catch (DatabaseOperationException e) {
            missingProviderRejected = true;
        }
        check("Transaction rolls back on missing provider", missingProviderRejected);
        check("Alice balance unchanged after rollback", Math.abs(userDao.findById(101).getWalletBalance() - 1200.0) < 0.01);

        boolean selfRejected = false;
        try {
            tx.executeBookingPayment(9001, 101, 101, 50.0);
        } catch (DatabaseOperationException e) {
            selfRejected = true;
        }
        check("Transaction rejects same customer and provider", selfRejected);

        boolean duplicatePayRejected = false;
        try {
            tx.executeBookingPayment(9001, 101, 201, 50.0);
        } catch (DatabaseOperationException e) {
            duplicatePayRejected = true;
        }
        check("Transaction rejects duplicate booking payment", duplicatePayRejected);
        check("Alice balance unchanged after duplicate pay", Math.abs(userDao.findById(101).getWalletBalance() - 1200.0) < 0.01);

        dbFile.delete();
    }

    private static void check(String name, boolean condition) {
        if (condition) {
            passed++;
            System.out.println("PASS: " + name);
        } else {
            failed++;
            System.err.println("FAIL: " + name);
        }
    }
}
