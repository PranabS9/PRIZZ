package fileio;

import models.Bid;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

public class CsvFileHandler {

    public static void exportBidsToCsv(String filePath, List<Bid> bids) throws IOException {
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(filePath, StandardCharsets.UTF_8))) {
            writer.write("bidId,requestId,providerId,bidAmount,proposalMessage");
            writer.newLine();

            if (bids == null) {
                return;
            }
            for (Bid bid : bids) {
                if (bid == null) {
                    continue;
                }
                String rawMsg = (bid.getProposalMessage() != null) ? bid.getProposalMessage() : "";
                String sanitizedMsg = rawMsg.replace("\"", "\"\"");
                String line = String.format("%d,%d,%d,%.2f,\"%s\"",
                        bid.getBidId(),
                        bid.getRequestId(),
                        bid.getProviderId(),
                        bid.getBidAmount(),
                        sanitizedMsg);
                writer.write(line);
                writer.newLine();
            }
        }
    }

    public static List<Bid> importBidsFromCsv(String filePath) throws IOException {
        List<Bid> bids = new ArrayList<>();
        File file = new File(filePath);
        if (!file.exists()) {
            System.out.println("  CSV file not found: " + filePath);
            return bids;
        }

        try (BufferedReader reader = new BufferedReader(new FileReader(file, StandardCharsets.UTF_8))) {
            String line;
            boolean header = true;
            int lineNum = 0;
            while ((line = reader.readLine()) != null) {
                lineNum++;
                if (header) {
                    header = false;
                    continue;
                }
                if (line.trim().isEmpty()) {
                    continue;
                }
                String[] parts = line.split(",", 5);
                if (parts.length < 5) {
                    System.err.println("  Skipped CSV line " + lineNum + ": expected 5 columns");
                    continue;
                }
                try {
                    int bidId = Integer.parseInt(parts[0].trim());
                    int reqId = Integer.parseInt(parts[1].trim());
                    int provId = Integer.parseInt(parts[2].trim());
                    double amt = Double.parseDouble(parts[3].trim());
                    if (bidId <= 0 || reqId <= 0 || provId <= 0) {
                        System.err.println("  Skipped CSV line " + lineNum + ": invalid positive ID");
                        continue;
                    }
                    if (!Double.isFinite(amt) || amt <= 0) {
                        System.err.println("  Skipped CSV line " + lineNum + ": invalid bid amount");
                        continue;
                    }
                    String msg = parts[4].trim();
                    if (msg.startsWith("\"") && msg.endsWith("\"") && msg.length() >= 2) {
                        msg = msg.substring(1, msg.length() - 1).replace("\"\"", "\"");
                    }
                    bids.add(new Bid(bidId, reqId, provId, amt, msg, new Date()));
                } catch (NumberFormatException e) {
                    System.err.println("  Skipped CSV line " + lineNum + ": " + e.getMessage());
                }
            }
        }
        return bids;
    }

    public static void saveTextReport(String filePath, String text) throws IOException {
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(filePath, StandardCharsets.UTF_8))) {
            writer.write((text != null) ? text : "");
        }
    }
}
