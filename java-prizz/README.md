# PRIZZ Java Console Application

PRIZZ is a console-based on-demand logistics marketplace written in Java. Customers create delivery requests, providers submit competing price bids, the lowest quote wins, and booking payments transfer funds atomically between customer and provider wallets in SQLite.

## Prerequisites

- Java Development Kit (JDK) 21 or newer (compiled and verified on JDK 26.0.1)
- SQLite JDBC driver JARs included in `lib/`:
  - `lib/sqlite-jdbc-3.45.3.0.jar`
  - `lib/slf4j-api-2.0.13.jar`
- No external database server is required. SQLite creates `prizz_database.db` locally on startup.

## Setup Instructions

1. Clone or open the `PRIZZ` repository and move into `java-prizz`:
   ```powershell
   cd java-prizz
   ```
2. Verify that `lib/sqlite-jdbc-3.45.3.0.jar` and `lib/slf4j-api-2.0.13.jar` exist inside `java-prizz/lib/`.
3. Create the output directory `out/` if it does not exist:
   ```powershell
   New-Item -ItemType Directory -Force out | Out-Null
   ```

## How to Compile and Run

Compile all Java source files (including the self-test suite):

```powershell
javac -Xlint:all -d out src\app\*.java src\arrays\*.java src\collections\*.java src\database\*.java src\enums\*.java src\exceptions\*.java src\fileio\*.java src\generics\*.java src\models\*.java src\multithreading\*.java src\streams\*.java src\tests\*.java
```

Run the console application:

```powershell
java --enable-native-access=ALL-UNNAMED -cp "out;lib\*" app.PrizzConsoleApp
```

Run the automated test suite:

```powershell
java --enable-native-access=ALL-UNNAMED -cp "out;lib\*" tests.PrizzTestSuite
```

## Architecture and Data Flow

The application follows a layered console architecture where `PrizzConsoleApp` orchestrates domain models, in-memory collections, concurrent workers, Stream analytics, flat-file I/O, and SQLite JDBC persistence:

1. Startup (`PrizzConsoleApp.main`): Initializes in-memory collections (`liveBids` ArrayList, `uniqueCategories` HashSet, `customerRegistry` HashMap, `dispatcherQueue` ArrayDeque), starts a 2-thread `AsyncAuditService` pool, creates SQLite tables via `DatabaseHelper.initTables()`, and seeds initial users/requests if empty.
2. User & Rate Sync (Option 1): Reads current users from `UserDAO.findAll()` into `customerRegistry` (falling back to in-memory seed if DB is offline), formats summaries via `ReportFormatter.formatUserSummaries(List<? extends User>)`, and computes surge rates using `PricingMatrix`.
3. Request Dispatch (Option 2): Pulls `OPEN` requests from `RequestDAO.findAll()` into `RequestDispatcherQueue` (`ArrayDeque`), inserts urgent requests at the front (`addFirst`), and polls the highest-priority request.
4. Live Bidding Simulation (Option 3): Runs `BidProducer` (`Runnable`) and `BidConsumer` (`Thread`) over a bounded `BidBuffer(3)` using `synchronized`, `wait()`, and `notifyAll()`. Computes total bid value asynchronously via `Callable<Double>` and `Future<Double>`, then fires a `ScheduledExecutorService` reminder.
5. Bid Ranking & Stream Analytics (Options 4 and 5): Ranks `liveBids` in `BidPriorityQueue` (`PriorityQueue`) using `BidComparators`, and runs Stream pipelines in `AnalyticsEngine` (`filter`, `map`, `sorted`, `distinct`, `limit`, `skip`, `reduce`, `Collectors`, `Optional`, `LocalDateTime`).
6. File Export/Import (Option 6): Writes `liveBids` to `prizz_bids_export.csv` (`BufferedWriter`/`FileWriter`), reads validated records back into `liveBids` (`BufferedReader`/`FileReader`), and saves formatted tables to `prizz_report.txt`.
7. Database CRUD & Escrow Transactions (Options 8 and 9): Executes `PreparedStatement` CRUD via `UserDAO` and `RequestDAO`, displays `DatabaseMetaData` and `ResultSetMetaData`, creates `Booking` rows via `BookingDAO`, and transfers wallet funds in `TransactionManager` using `setAutoCommit(false)`, `commit()`, and `rollback()`.

## Major Modules

- `models` and `enums`: `User` (abstract), `Customer`, `ServiceProvider`, `ServiceRequest`, `Bid`, `Booking`, `RequestStatus`.
- `arrays` and `collections`: `PricingMatrix` (2D `double[][]` tariff table), `RequestDispatcherQueue` (synchronized `ArrayDeque`), `BidPriorityQueue` (`PriorityQueue` + `Iterator`), `BidComparators` (`Comparator` lambda and method reference).
- `multithreading`: `BidBuffer` (guarded monitor with `wait`/`notifyAll`), `BidProducer` (`Runnable`), `BidConsumer` (`Thread`), `AsyncAuditService` (`ExecutorService`, `Callable`, `Future`, `ScheduledExecutorService`).
- `database`: `DBConnectionManager` (synchronized Singleton), `DatabaseHelper` (`Statement` DDL + JDBC metadata), `UserDAO`, `RequestDAO`, `BookingDAO`, `TransactionManager` (atomic wallet transfer).
- `generics` and `exceptions`: `GenericDAO<T, ID>`, `BidFilter` (`@FunctionalInterface`), `Result<T>`, `PrizzAppException`, `InvalidBidException`, `InsufficientFundsException`, `DatabaseOperationException`.
- `streams` and `fileio`: `AnalyticsEngine` (13 Stream/Collector methods), `CsvFileHandler` (CSV read/write + validation + report saving), `ReportFormatter` (bounded wildcard user formatter + bid table).
- `tests`: `PrizzTestSuite` (35 self-contained assertions covering all modules).

## Database Setup and Seed Data

`DatabaseHelper.initTables()` and `DatabaseHelper.seedSampleData()` run automatically when the application starts, creating `prizz_database.db` and three SQLite tables:

1. `users`: `user_id` (INTEGER PRIMARY KEY), `name`, `email`, `role`, `wallet_balance`, `rating` (DEFAULT 5.0), `loyalty_points` (DEFAULT 0)
2. `service_requests`: `request_id` (INTEGER PRIMARY KEY), `customer_id`, `title`, `description`, `budget`, `status`
3. `bookings`: `booking_id` (INTEGER PRIMARY KEY), `request_id`, `customer_id`, `provider_id`, `final_amount`, `payment_completed` (DEFAULT 0)

Initial sample seed rows (inserted when tables are empty):
- Customer `101`: Alice Walker (`alice@prizz.io`), wallet `$1500.00`, `250` loyalty points
- Customer `102`: Bob Vance (`bob@vance.com`), wallet `$200.00`, `110` loyalty points
- Provider `201`: FastFreight Co (`dispatch@fastfreight.io`), wallet `$400.00`, rating `4.8`
- Service Request `501`: `"Warehouse Pallet Transport"`, budget `$600.00`, status `OPEN`

## Console Usage Walkthrough (Options 1–10)

- `1`: Loads live users from SQLite into `customerRegistry`, displays polymorphic summaries, shows service categories, and demonstrates `PricingMatrix`.
- `2`: Syncs unqueued `OPEN` requests from SQLite into `RequestDispatcherQueue`, inserts emergency Request `#999` at front, and dispatches next priority job.
- `3`: Runs producer-consumer live bidding (`BidProducer`, `BidConsumer`, bounded `BidBuffer(3)`), computes async sum via `Callable`/`Future`, and schedules a reminder.
- `4`: Ranks bids in ascending price order using `BidPriorityQueue`, polls the winning bid, and displays descending `BidComparators` order.
- `5`: Computes Stream API analytics (`filter`, `map`, `sorted`, `distinct`, `skip`, `limit`, `reduce`, `Collectors`, `Optional`, `LocalDateTime`).
- `6`: Exports bids to `prizz_bids_export.csv` (UTF-8), reloads validated rows back into `liveBids`, and saves a summary table to `prizz_report.txt`.
- `7`: Demonstrates custom checked exceptions (`InvalidBidException`, `InsufficientFundsException`) using current synced customer balance.
- `8`: Opens Database Requests submenu (`1–7`) for `PreparedStatement` CRUD on `service_requests`, user listing, and `DatabaseMetaData`/`ResultSetMetaData` inspection.
- `9`: Runs atomic booking payment via `TransactionManager` (debits customer, credits provider, marks booking paid, and updates request status to `ACCEPTED` with rollback on errors).
- `10`: Shuts down the `AsyncAuditService` thread pool and exits cleanly.

## Test Evidence

- Compiled cleanly with `javac -Xlint:all` (0 errors, 0 warnings).
- Automated suite (`tests.PrizzTestSuite`): **35 passed, 0 failed**, verifying `PricingMatrix`, `RequestDispatcherQueue`, `BidPriorityQueue`, `AnalyticsEngine` (including null safety), `CsvFileHandler` (round-trip, missing file, malformed rows, invalid positive IDs), `ReportFormatter` (null proposal safety + wildcard user summary), `BidBuffer` capacity guard + producer-consumer + `Callable`/`Future`, `UserDAO`/`RequestDAO` persistence, and `TransactionManager` commit + rollback + duplicate/self-transfer rejection.
- Full interactive console verification (`PrizzConsoleApp` Options 1–10): Verified empty/invalid inputs (`""`, `"abc"`, `-1`, `NaN`, `Infinity`), Option 9 wallet deduction (`$1500 -> $1200` and `$400 -> $700`) immediately reflected in Option 1 DB sync, Option 8 CRUD + metadata, and clean DB-offline handling without the JDBC driver. See `TESTING.md` for full test cases and outputs.

## Known Limitations

- Single-user local console application using a local SQLite file (`prizz_database.db`); no network server or login password authentication.
- The React web frontend in the parent folder operates independently in browser `localStorage` for UI demonstration and does not communicate with the Java console backend.
- Option 3 generates simulated random provider bid prices (`$120`–`$300`) for live bidding demonstration.

## Execution Guidance (Recommended Viva Demo Flow)

1. Run Option `1` to show users synced from SQLite, provider skills (`HashSet`), and the `PricingMatrix` 2D array.
2. Run Option `8` -> `3` (add Request `502`), `8` -> `4` (find), `8` -> `5` (update status), `8` -> `6` (delete), and `8` -> `7` (JDBC metadata).
3. Run Option `9` with valid inputs (`Booking 1001`, `Req 501`, `Cust 101`, `Prov 201`, `Amount 300`) to commit payment, then re-run Option `1` to show Alice's updated `$1200.00` balance loaded from SQLite.
4. Run Option `9` with `Cust 102` (`$200` balance) and `Amount 5000` to show `InsufficientFundsException` and orphan-booking cleanup.
5. Run Options `2`, `3`, `4`, `5`, `6`, and `7` in sequence to demonstrate dispatch, concurrent bidding, ranking, Stream stats, CSV/text reporting, and custom exceptions, then press `10` to shut down the thread pool and exit.
