# PRIZZ Java Console Project

This is the Java console application for my Programming in Java (25CSE0202) CA 4 submission. I integrated the core Java modules, collections, multithreading, JDBC persistence, Stream reporting, and file handling into one menu-driven application.

## Problem definition

Small logistics jobs often involve several providers quoting different prices for the same delivery. Customers need a simple way to post job requests, collect bids, pick the lowest valid offer, check summary stats, and pay the provider safely.

## Use cases

1. View customer profiles and calculate urgency/zone tariffs using a 2D array.
2. Dispatch standard and emergency job requests in FIFO/LIFO order.
3. Run concurrent bid generation and consumption using producer and consumer threads, then compute total bid volume with `Callable` and `Future`.
4. Rank incoming bids in a `PriorityQueue` (lowest price first) and sort bids using `Comparator` lambdas.
5. Analyze bids using Stream API (`filter`, `reduce`, `groupingBy`, `partitioningBy`, `counting`, `joining`, `Optional`, and `LocalDateTime`).
6. Export bids to CSV, read CSV rows back into `Bid` objects, and save formatted text reports.
7. Validate invalid bids and insufficient wallet balances with custom checked exceptions.
8. Create, read, update, and delete job requests in SQLite via JDBC DAOs and view database metadata.
9. Create a booking and transfer payment from customer to provider inside a JDBC transaction (`commit` and `rollback`).

## Architecture and data flow

The console driver `PrizzConsoleApp` takes user choices and routes them to separate layers:

- `models` and `enums`: Hold domain data (`User`, `Customer`, `ServiceProvider`, `ServiceRequest`, `Bid`, `Booking`, `RequestStatus`).
- `arrays` and `collections`: Handle tariff calculations (`PricingMatrix`), request queuing (`RequestDispatcherQueue`), and bid ranking (`BidPriorityQueue`, `BidComparators`).
- `multithreading`: Handle concurrent bid intake (`BidBuffer`, `BidProducer`, `BidConsumer`) and background pool/scheduled tasks (`AsyncAuditService`).
- `streams` and `fileio`: Handle bid analytics (`AnalyticsEngine`), CSV read/write (`CsvFileHandler`), and formatted text output (`ReportFormatter`).
- `generics` and `exceptions`: Provide reusable contracts (`GenericDAO<T, ID>`, `BidFilter`, `Result<T>`) and custom exceptions (`PrizzAppException`, `InvalidBidException`, `InsufficientFundsException`, `DatabaseOperationException`).
- `database`: Handle JDBC connections (`DBConnectionManager`), schema setup and metadata (`DatabaseHelper`), CRUD (`UserDAO`, `RequestDAO`, `BookingDAO`), and escrow payments (`TransactionManager`).

## Collection and persistence choices

- `ArrayList`: Stores live bids in insertion order and supports sorting with `Comparator`.
- `HashSet`: Tracks unique categories and provider skills without duplicates.
- `HashMap`: Gives fast ID-based lookup for customers in memory.
- `ArrayDeque`: Supports both normal FIFO request queuing (`addLast`) and urgent LIFO preemption (`addFirst`).
- `PriorityQueue`: Automatically places the lowest bid at the front for reverse-auction selection.
- CSV files (`BufferedReader` and `BufferedWriter`): Used for exporting/importing bid records and saving readable reports.
- SQLite JDBC (`DriverManager`, `PreparedStatement`, `Connection`): Used for relational persistence of users, requests, and bookings, plus atomic wallet transfers.

## Database design

`DatabaseHelper` creates three SQLite tables at startup in `prizz_database.db`:

1. `users`: `user_id` (PK), `name`, `email`, `role`, `wallet_balance`, `rating`, `loyalty_points`
2. `service_requests`: `request_id` (PK), `customer_id`, `title`, `description`, `budget`, `status`
3. `bookings`: `booking_id` (PK), `request_id`, `customer_id`, `provider_id`, `final_amount`, `payment_completed`

`TransactionManager` turns off auto-commit (`conn.setAutoCommit(false)`), checks the customer balance, deducts from the customer, credits the provider, marks `payment_completed` as true, and calls `conn.commit()`. If an `SQLException` happens, it calls `conn.rollback()`.

## Test evidence

I compiled the project with `javac` (JDK 26.0.1) and ran all 10 menu options against `sqlite-jdbc-3.45.3.0.jar`:

- Option 1: Printed Alice Walker ($1500.00) and Bob Vance ($850.00) and computed $500.00 -> $875.00 for Emergency in Metro.
- Option 2: Dispatched urgent Request #999 before standard Request #501.
- Option 3: Produced and consumed 4 bids via `BidBuffer`, returned total bid amount via `Future.get()`, and printed the scheduled reminder.
- Option 4: Ranked 4 bids in `PriorityQueue`, polled the lowest bid, and sorted descending.
- Option 5: Printed filtered bids, `reduce` total, `groupingBy` averages, `counting`, `partitioningBy`, `Optional` lowest bid, `joining` text, `skip`/`limit` slice, and `LocalDateTime` summary.
- Option 6: Exported 4 bids to `prizz_bids_export.csv`, imported 4 `Bid` objects back, and wrote `prizz_report.txt`.
- Option 7: Caught `InvalidBidException` for `-50.0` bid and `InsufficientFundsException` for `$5000.0` payout.
- Option 8: Listed DB users and requests, inserted Request #502, blocked duplicate ID #502, searched #502, updated status to `IN_PROGRESS`, deleted #502, and printed SQLite 3.45.3 `DatabaseMetaData` and `ResultSetMetaData`.
- Option 9: Rejected non-existent provider #999, committed Booking #1001 ($300.00 from Alice #101 to FastFreight #201, balances updated to $1200.00 and $700.00), blocked duplicate payment on #1001, and stopped #1002 ($5000.00) due to insufficient funds on Bob #102 ($200.00).

## How to compile and run

Open PowerShell inside `java-prizz`:

```powershell
javac -d out src\app\*.java src\arrays\*.java src\collections\*.java src\database\*.java src\enums\*.java src\exceptions\*.java src\fileio\*.java src\generics\*.java src\models\*.java src\multithreading\*.java src\streams\*.java
java -cp "out;lib\*" app.PrizzConsoleApp
```
