package database;

import enums.RequestStatus;
import exceptions.DatabaseOperationException;
import models.Customer;
import models.ServiceProvider;
import models.ServiceRequest;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;

public class DatabaseHelper {
    private final DBConnectionManager db;

    public DatabaseHelper() {
        this.db = DBConnectionManager.getInstance();
    }

    public void initTables() throws DatabaseOperationException {
        String usersSql = "CREATE TABLE IF NOT EXISTS users ("
                + "user_id INTEGER PRIMARY KEY, "
                + "name TEXT NOT NULL, "
                + "email TEXT NOT NULL, "
                + "role TEXT NOT NULL, "
                + "wallet_balance REAL NOT NULL, "
                + "rating REAL DEFAULT 5.0, "
                + "loyalty_points INTEGER DEFAULT 0)";

        String reqSql = "CREATE TABLE IF NOT EXISTS service_requests ("
                + "request_id INTEGER PRIMARY KEY, "
                + "customer_id INTEGER NOT NULL, "
                + "title TEXT NOT NULL, "
                + "description TEXT, "
                + "budget REAL NOT NULL, "
                + "status TEXT NOT NULL)";

        String bookSql = "CREATE TABLE IF NOT EXISTS bookings ("
                + "booking_id INTEGER PRIMARY KEY, "
                + "request_id INTEGER NOT NULL, "
                + "customer_id INTEGER NOT NULL, "
                + "provider_id INTEGER NOT NULL, "
                + "final_amount REAL NOT NULL, "
                + "payment_completed INTEGER DEFAULT 0)";

        try (Connection conn = db.getConnection();
             Statement st = conn.createStatement()) {
            st.executeUpdate(usersSql);
            st.executeUpdate(reqSql);
            st.executeUpdate(bookSql);
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to create tables: " + e.getMessage(), e);
        }
    }

    public void seedSampleData(UserDAO userDao, RequestDAO reqDao) throws DatabaseOperationException {
        if (userDao.findAll().isEmpty()) {
            userDao.create(new Customer(101, "Alice Walker", "alice@prizz.io", 1500.0, 250));
            userDao.create(new Customer(102, "Bob Vance", "bob@vance.com", 200.0, 110));
            userDao.create(new ServiceProvider(201, "FastFreight Co", "dispatch@fastfreight.io", 400.0, 4.8));
        }

        if (reqDao.findAll().isEmpty()) {
            ServiceRequest r1 = new ServiceRequest(501, 101, "Warehouse Pallet Transport",
                    "Move 150 pallets from Dock A to Central Warehouse", 600.0);
            r1.setStatus(RequestStatus.OPEN);
            reqDao.create(r1);
        }
    }

    public void printMetadata() throws DatabaseOperationException {
        try (Connection conn = db.getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(
                     "SELECT user_id, name, email, role, wallet_balance, rating, loyalty_points FROM users")) {

            DatabaseMetaData dbMeta = conn.getMetaData();
            System.out.println("Database: " + dbMeta.getDatabaseProductName() + " " + dbMeta.getDatabaseProductVersion());
            System.out.println("Driver: " + dbMeta.getDriverName() + " " + dbMeta.getDriverVersion());

            ResultSetMetaData rsMeta = rs.getMetaData();
            int cols = rsMeta.getColumnCount();
            System.out.println("Users table columns (" + cols + "):");
            for (int i = 1; i <= cols; i++) {
                System.out.println("  " + i + ". " + rsMeta.getColumnName(i) + " (" + rsMeta.getColumnTypeName(i) + ")");
            }
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to read metadata: " + e.getMessage(), e);
        }
    }
}
