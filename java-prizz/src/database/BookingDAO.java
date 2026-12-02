package database;

import exceptions.DatabaseOperationException;
import generics.GenericDAO;
import models.Booking;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class BookingDAO implements GenericDAO<Booking, Integer> {
    private final DBConnectionManager db;

    public BookingDAO() {
        this.db = DBConnectionManager.getInstance();
    }

    @Override
    public void create(Booking b) throws DatabaseOperationException {
        String sql = "INSERT INTO bookings (booking_id, request_id, customer_id, provider_id, final_amount, payment_completed) VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, b.getBookingId());
            ps.setInt(2, b.getRequestId());
            ps.setInt(3, b.getCustomerId());
            ps.setInt(4, b.getProviderId());
            ps.setDouble(5, b.getFinalAmount());
            ps.setBoolean(6, b.getPaymentCompleted());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to create booking #" + b.getBookingId() + ": " + e.getMessage(), e);
        }
    }

    @Override
    public Booking findById(Integer id) throws DatabaseOperationException {
        String sql = "SELECT booking_id, request_id, customer_id, provider_id, final_amount, payment_completed FROM bookings WHERE booking_id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    Booking b = new Booking(
                            rs.getInt("booking_id"),
                            rs.getInt("request_id"),
                            rs.getInt("customer_id"),
                            rs.getInt("provider_id"),
                            rs.getDouble("final_amount")
                    );
                    b.setPaymentCompleted(rs.getBoolean("payment_completed"));
                    return b;
                }
            }
            return null;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to find booking #" + id + ": " + e.getMessage(), e);
        }
    }

    @Override
    public List<Booking> findAll() throws DatabaseOperationException {
        String sql = "SELECT booking_id, request_id, customer_id, provider_id, final_amount, payment_completed FROM bookings";
        List<Booking> list = new ArrayList<>();
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Booking b = new Booking(
                        rs.getInt("booking_id"),
                        rs.getInt("request_id"),
                        rs.getInt("customer_id"),
                        rs.getInt("provider_id"),
                        rs.getDouble("final_amount")
                );
                b.setPaymentCompleted(rs.getBoolean("payment_completed"));
                list.add(b);
            }
            return list;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to fetch bookings: " + e.getMessage(), e);
        }
    }

    @Override
    public void update(Booking b) throws DatabaseOperationException {
        String sql = "UPDATE bookings SET final_amount = ?, payment_completed = ? WHERE booking_id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setDouble(1, b.getFinalAmount());
            ps.setBoolean(2, b.getPaymentCompleted());
            ps.setInt(3, b.getBookingId());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to update booking #" + b.getBookingId() + ": " + e.getMessage(), e);
        }
    }

    @Override
    public void delete(Integer id) throws DatabaseOperationException {
        String sql = "DELETE FROM bookings WHERE booking_id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to delete booking #" + id + ": " + e.getMessage(), e);
        }
    }
}
