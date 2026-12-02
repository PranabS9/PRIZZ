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

        String sqlCheckBalance = "SELECT wallet_balance FROM users WHERE user_id = ?";
        String sqlDeductCustomer = "UPDATE users SET wallet_balance = wallet_balance - ? WHERE user_id = ?";
        String sqlCreditProvider = "UPDATE users SET wallet_balance = wallet_balance + ? WHERE user_id = ?";
        String sqlUpdateBooking = "UPDATE bookings SET payment_completed = true WHERE booking_id = ?";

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
            psDeduct.executeUpdate();

            psCredit = conn.prepareStatement(sqlCreditProvider);
            psCredit.setDouble(1, amount);
            psCredit.setInt(2, providerId);
            psCredit.executeUpdate();

            psBooking = conn.prepareStatement(sqlUpdateBooking);
            psBooking.setInt(1, bookingId);
            psBooking.executeUpdate();

            conn.commit();
            return true;

        } catch (SQLException e) {
            if (conn != null) {
                try {
                    conn.rollback();
                } catch (SQLException ex) {
                    System.err.println("Rollback failed: " + ex.getMessage());
                }
            }
            throw new DatabaseOperationException("Transaction failed and was rolled back: " + e.getMessage(), e);
        } finally {
            try {
                if (rs != null) rs.close();
                if (psCheck != null) psCheck.close();
                if (psDeduct != null) psDeduct.close();
                if (psCredit != null) psCredit.close();
                if (psBooking != null) psBooking.close();
                if (conn != null) {
                    conn.setAutoCommit(true);
                    conn.close();
                }
            } catch (SQLException e) {
                System.err.println("Error closing transaction resources: " + e.getMessage());
            }
        }
    }
}

