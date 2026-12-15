package database;

import exceptions.DatabaseOperationException;
import exceptions.InsufficientFundsException;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class TransactionManager {
    private final DBConnectionManager connectionManager;

    public TransactionManager() {
        this.connectionManager = DBConnectionManager.getInstance();
    }

    public boolean executeBookingPayment(int bookingId, int customerId, int providerId, double amount)
            throws DatabaseOperationException, InsufficientFundsException {
        if (!Double.isFinite(amount) || amount <= 0) {
            throw new DatabaseOperationException("Payment amount must be a positive number.");
        }
        if (customerId == providerId) {
            throw new DatabaseOperationException("Customer and provider must be different users.");
        }

        String sqlCheckBalance = "SELECT wallet_balance FROM users WHERE user_id = ?";
        String sqlDeductCustomer = "UPDATE users SET wallet_balance = wallet_balance - ? WHERE user_id = ?";
        String sqlCreditProvider = "UPDATE users SET wallet_balance = wallet_balance + ? WHERE user_id = ?";
        String sqlUpdateBooking = "UPDATE bookings SET payment_completed = 1 WHERE booking_id = ? AND payment_completed = 0";

        Connection conn = null;
        PreparedStatement psCheck = null;
        PreparedStatement psDeduct = null;
        PreparedStatement psCredit = null;
        PreparedStatement psBooking = null;
        ResultSet rs = null;

        try {
            conn = connectionManager.getConnection();
            conn.setAutoCommit(false);

            psCheck = conn.prepareStatement(sqlCheckBalance);
            psCheck.setInt(1, customerId);
            rs = psCheck.executeQuery();

            if (!rs.next()) {
                throw new DatabaseOperationException("Customer not found with ID: " + customerId);
            }

            double currentBalance = rs.getDouble("wallet_balance");
            if (currentBalance < amount) {
                throw new InsufficientFundsException("Insufficient funds: Available $" + currentBalance
                        + ", Required $" + amount);
            }

            psDeduct = conn.prepareStatement(sqlDeductCustomer);
            psDeduct.setDouble(1, amount);
            psDeduct.setInt(2, customerId);
            if (psDeduct.executeUpdate() == 0) {
                throw new DatabaseOperationException("Could not deduct from customer #" + customerId);
            }

            psCredit = conn.prepareStatement(sqlCreditProvider);
            psCredit.setDouble(1, amount);
            psCredit.setInt(2, providerId);
            if (psCredit.executeUpdate() == 0) {
                throw new DatabaseOperationException("Provider not found with ID: " + providerId);
            }

            psBooking = conn.prepareStatement(sqlUpdateBooking);
            psBooking.setInt(1, bookingId);
            if (psBooking.executeUpdate() == 0) {
                throw new DatabaseOperationException("Booking #" + bookingId + " not found or already paid.");
            }

            conn.commit();
            return true;

        } catch (InsufficientFundsException | DatabaseOperationException e) {
            rollbackQuietly(conn);
            throw e;
        } catch (SQLException e) {
            rollbackQuietly(conn);
            throw new DatabaseOperationException("Transaction failed and was rolled back: " + e.getMessage(), e);
        } finally {
            closeQuietly(rs);
            closeQuietly(psCheck);
            closeQuietly(psDeduct);
            closeQuietly(psCredit);
            closeQuietly(psBooking);
            if (conn != null) {
                try {
                    conn.setAutoCommit(true);
                } catch (SQLException e) {
                    System.err.println("Error resetting auto-commit: " + e.getMessage());
                }
                closeQuietly(conn);
            }
        }
    }

    private void closeQuietly(AutoCloseable resource) {
        if (resource != null) {
            try {
                resource.close();
            } catch (Exception e) {
                System.err.println("Error closing transaction resource: " + e.getMessage());
            }
        }
    }

    private void rollbackQuietly(Connection conn) {
        if (conn != null) {
            try {
                conn.rollback();
            } catch (SQLException ex) {
                System.err.println("Rollback failed: " + ex.getMessage());
            }
        }
    }
}
