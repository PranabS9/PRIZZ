# PRIZZ Java Test Cases and Results

## 1. Automated Self-Test Suite (`tests.PrizzTestSuite`)

Compile and run from `java-prizz`:

```powershell
javac -Xlint:all -d out src\app\*.java src\arrays\*.java src\collections\*.java src\database\*.java src\enums\*.java src\exceptions\*.java src\fileio\*.java src\generics\*.java src\models\*.java src\multithreading\*.java src\streams\*.java src\tests\*.java
java --enable-native-access=ALL-UNNAMED -cp "out;lib\*" tests.PrizzTestSuite
```

### Observed Output (`28 passed, 0 failed`)

| # | Area | Test Case | Expected Result | Observed Result |
|---|---|---|---|---|
| 1 | `PricingMatrix` | Emergency tier in Metro (`$500.0`) | `$875.00` | PASS |
| 2 | `PricingMatrix` | Negative base budget (`-10.0`) | Throws `IllegalArgumentException` | PASS |
| 3 | `RequestDispatcherQueue` | Emergency LIFO + standard FIFO | Urgent ID `2` dispatched before ID `1` | PASS |
| 4 | `BidPriorityQueue` | Lowest bid priority poll | Bid ID `2` (`$150.0`) polled first | PASS |
| 5 | `BidComparators` | `BY_PRICE_DESC` list sort | Highest bid (`$300.0`) first | PASS |
| 6 | `AnalyticsEngine` | Stream `reduce` total volume | `800.0` | PASS |
| 7 | `AnalyticsEngine` | Lambda `BidFilter` under `$250` | Count `2` | PASS |
| 8 | `AnalyticsEngine` | `Collectors.partitioningBy` (`<= 250`) | `true=2`, `false=1` | PASS |
| 9 | `AnalyticsEngine` | `findLowestBid` returns `Optional` | `isPresent() == true` | PASS |
| 10 | `AnalyticsEngine` | `extractUniqueProposals` (`distinct`) | Size `2` | PASS |
| 11 | `AnalyticsEngine` | `buildTimestampedSummary` on empty list | Contains `"No bids available"` (no `Infinity`) | PASS |
| 12 | `CsvFileHandler` | Export & import 2 bids (including `null` msg) | 2 bids imported safely | PASS |
| 13 | `CsvFileHandler` | Missing CSV file (`missing_no_file.csv`) | Prints notice, returns empty list | PASS |
| 14 | `CsvFileHandler` | Bad CSV rows (non-number, negative amount) | Skips bad lines with line number, loads valid row | PASS |
| 15 | `ReportFormatter` | `formatUserSummaries(List<? extends User>)` | Contains `"Loyalty Points: 10"` | PASS |
| 16 | Multithreading | `BidProducer` + `BidConsumer` via `BidBuffer(2)` | All 3 bids consumed without loss | PASS |
| 17 | Concurrency | `AsyncAuditService.calculateTotalAsync` | `Future.get()` returns positive sum | PASS |
| 18 | `UserDAO` | Persist `Customer` loyalty points (`250`) | Loaded `loyaltyPoints == 250` | PASS |
| 19 | `UserDAO` | Persist `ServiceProvider` rating (`4.8`) | Loaded `rating == 4.8` | PASS |
| 20 | `RequestDAO` | Create, update to `IN_PROGRESS`, delete `#701` | Updated status matches, deleted returns `null` | PASS |
| 21 | `TransactionManager` | Atomic booking payment (`$300` from `101` to `201`) | Returns `true`, Alice `$1200`, Provider `$700` | PASS |
| 22 | `TransactionManager` | Insufficient funds (`$5000` on Bob `$200`) | Throws `InsufficientFundsException` | PASS |
| 23 | `TransactionManager` | Missing provider (`9999`) mid-transaction | Throws `DatabaseOperationException` and rolls back Alice balance to `$1200` | PASS |

## 2. Manual Console & Edge-Case Verification (`app.PrizzConsoleApp`)

- **Invalid menu inputs (`""`, `"abc"`, `"-1"`, `"999999999999"`):** Printed `"Please enter a valid number."` / `"Enter a number between 1 and 10."` and stayed in menu loop.
- **Database <-> Collection sync:** After Option 9 committed Booking `#1001` (`$300.00`), Option 1 immediately showed `Alice Walker` balance updated to `$1200.00` and `FastFreight Co` to `$700.00`.
- **Input validation in Option 8 & Option 9:** Rejected negative IDs, non-finite inputs (`NaN`, `Infinity`), empty titles, duplicate request IDs (`#502`), non-existent customer/provider/request IDs, invalid status strings (`BAD_STATUS`), and already-paid booking IDs (`#1001`) without leaving orphan bookings.
- **Database offline test (`java -cp out app.PrizzConsoleApp` without `lib/*`):** Startup printed a warning (`SQLite JDBC driver not found. Run with lib/*.`), Options 1–7 kept working, and Options 8–9 aborted cleanly with a clear error message.
- **Frontend build (`npm run build`):** Built 63 modules cleanly via Vite (`exit code 0`).
