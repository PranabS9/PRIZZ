package fileio;

import models.Bid;

import java.io.*;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

public class CsvFileHandler {

    public static void exportBidsToCsv(String filePath, List<Bid> bids) throws IOException {
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(filePath))) {
            writer.write("bidId,requestId,providerId,bidAmount,proposalMessage");
            writer.newLine();

            for (Bid bid : bids) {
                String sanitizedMsg = bid.getProposalMessage().replace("\"", "\"\"");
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

    public static List<String> readCsvRawLines(String filePath) throws IOException {
        List<String> records = new ArrayList<>();
        File file = new File(filePath);
        if (!file.exists()) {
            return records;
        }

        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;
            boolean isHeader = true;
            while ((line = reader.readLine()) != null) {
                if (isHeader) {
                    isHeader = false;
                    continue;
                }
                if (!line.trim().isEmpty()) {
                    records.add(line);
                }
            }
        }
        return records;
    }

    public static List<Bid> importBidsFromCsv(String filePath) throws IOException {
        List<Bid> bids = new ArrayList<>();
        File file = new File(filePath);
        if (!file.exists()) {
            return bids;
        }

        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;
            boolean header = true;
            while ((line = reader.readLine()) != null) {
                if (header) {
                    header = false;
                    continue;
                }
                if (line.trim().isEmpty()) {
                    continue;
                }
                String[] parts = line.split(",", 5);
                if (parts.length < 5) {
                    continue;
                }
                try {
                    int bidId = Integer.parseInt(parts[0].trim());
                    int reqId = Integer.parseInt(parts[1].trim());
                    int provId = Integer.parseInt(parts[2].trim());
                    double amt = Double.parseDouble(parts[3].trim());
                    String msg = parts[4].trim();
                    if (msg.startsWith("\"") && msg.endsWith("\"") && msg.length() >= 2) {
                        msg = msg.substring(1, msg.length() - 1).replace("\"\"", "\"");
                    }
                    bids.add(new Bid(bidId, reqId, provId, amt, msg, new Date()));
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return bids;
    }

    public static void saveTextReport(String filePath, String text) throws IOException {
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(filePath))) {
            writer.write(text);
        }
    }
}

