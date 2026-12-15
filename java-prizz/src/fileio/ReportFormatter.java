package fileio;

import models.Bid;
import models.ServiceRequest;
import models.User;

import java.util.List;

public class ReportFormatter {

    public static String formatUserSummaries(List<? extends User> users) {
        StringBuilder sb = new StringBuilder();
        for (User u : users) {
            sb.append("  ").append(u.getProfileSummary()).append("\n");
        }
        return sb.toString();
    }

    public static String buildRequestCard(ServiceRequest request) {
        StringBuilder sb = new StringBuilder();
        sb.append("Service Request #").append(request.getRequestId()).append(": ").append(request.getTitle()).append("\n");
        sb.append("Customer ID: ").append(request.getCustomerId()).append("\n");
        sb.append(String.format("Budget: $%.2f\n", request.getBudget()));
        sb.append("Status: ").append(request.getStatus()).append("\n");
        sb.append("Details: ").append(request.getDescription()).append("\n");
        return sb.toString();
    }

    public static String buildBidSummaryTable(List<Bid> bids) {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("%-6s %-10s %-11s %-10s %s\n", "BidID", "RequestID", "ProviderID", "Price($)", "Proposal"));
        if (bids == null) {
            return sb.toString();
        }
        for (Bid b : bids) {
            String msg = (b.getProposalMessage() != null) ? b.getProposalMessage() : "";
            if (msg.length() > 36) {
                msg = msg.substring(0, 33) + "...";
            }
            sb.append(String.format("%-6d %-10d %-11d %-10.2f %s\n",
                    b.getBidId(), b.getRequestId(), b.getProviderId(), b.getBidAmount(), msg));
        }
        return sb.toString();
    }
}
