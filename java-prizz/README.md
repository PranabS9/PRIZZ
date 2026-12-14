# PRIZZ Java Console Project

This is a Java console application for a local logistics bidding marketplace. Customers post service requests, providers submit bids, the lowest offer wins, and booking payments update customer and provider wallets in SQLite.

## Package structure

- `models`: `User`, `Customer`, `ServiceProvider`, `ServiceRequest`, `Bid`, `Booking`
- `enums`: `RequestStatus`
- `arrays`: `PricingMatrix`
- `collections`: `RequestDispatcherQueue`, `BidPriorityQueue`, `BidComparators`
- `multithreading`: `BidBuffer`, `BidProducer`, `BidConsumer`, `AsyncAuditService`
- `database`: `DBConnectionManager`, `DatabaseHelper`, `UserDAO`, `RequestDAO`, `BookingDAO`, `TransactionManager`
- `generics`: `GenericDAO`, `BidFilter`, `Result`
- `streams`: `AnalyticsEngine`
- `fileio`: `CsvFileHandler`, `ReportFormatter`
- `exceptions`: `PrizzAppException`, `InvalidBidException`, `InsufficientFundsException`, `DatabaseOperationException`
- `app`: `PrizzConsoleApp`

## Database tables

`DatabaseHelper` creates three tables in `prizz_database.db` on startup:

1. `users`: `user_id`, `name`, `email`, `role`, `wallet_balance`, `rating`, `loyalty_points`
2. `service_requests`: `request_id`, `customer_id`, `title`, `description`, `budget`, `status`
3. `bookings`: `booking_id`, `request_id`, `customer_id`, `provider_id`, `final_amount`, `payment_completed`

## How to compile and run

Open PowerShell inside `java-prizz`:

```powershell
javac -d out src\app\*.java src\arrays\*.java src\collections\*.java src\database\*.java src\enums\*.java src\exceptions\*.java src\fileio\*.java src\generics\*.java src\models\*.java src\multithreading\*.java src\streams\*.java
java -cp "out;lib\*" app.PrizzConsoleApp
```
