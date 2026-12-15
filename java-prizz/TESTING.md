# PRIZZ Java Test Cases and Results

## 1. Automated Self-Test Suite (`tests.PrizzTestSuite`)

Compile and run from `java-prizz`:

```powershell
javac -Xlint:all -d out src\app\*.java src\arrays\*.java src\collections\*.java src\database\*.java src\enums\*.java src\exceptions\*.java src\fileio\*.java src\generics\*.java src\models\*.java src\multithreading\*.java src\streams\*.java src\tests\*.java
java --enable-native-access=ALL-UNNAMED -cp "out;lib\*" tests.PrizzTestSuite
```

### Observed Output (`35 passed, 0 failed`)

| # | Area | Test Case | Expected Result | Observed Result |
|---|---|---|---|---|
| 1 | `PricingMatrix` | Emergency tier in Metro (`$500.0`) | `$875.00` | PASS |
| 2 | `PricingMatrix` | Negative base budget (`-10.0`) | Throws `IllegalArgumentException` | PASS |
| 3 | `RequestDispatcherQueue` | Null safety & `containsRequestId` tracking | Tracks IDs `#1` and `#2`, ignores `null` | PASS |
| 4 | `RequestDispatcherQueue` | Emergency LIFO + standard FIFO | Urgent ID `2` dispatched before ID `1` | PASS |
| 5 | `BidPriorityQueue` | Lowest bid priority poll | Bid ID `2` (`$150.0`) polled first | PASS |
| 6 | `BidComparators` | `BY_PRICE_DESC` list sort | Highest bid (`$300.0`) first | PASS |
| 7 | `AnalyticsEngine` | Stream `reduce` total volume | `800.0` | PASS |
| 8 | `AnalyticsEngine` | Lambda `BidFilter` under `$250` | Count `2` | PASS |
| 9 | `AnalyticsEngine` | `Collectors.partitioningBy` (`<= 250`) | `true=2`, `false=1` | PASS |
| 10 | `AnalyticsEngine` | `findLowestBid` returns `Optional` | `isPresent() == true` | PASS |
| 11 | `AnalyticsEngine` | `extractUniqueProposals` (`distinct`) | Size `2` | PASS |
| 12 | `AnalyticsEngine` | `buildTimestampedSummary` on empty list & `null` list guard | Safe output (`0.0` volume, no NPE/Infinity) | PASS |
| 13 | `CsvFileHandler` | Export & import 2 bids (including `null` msg) | 2 bids imported safely | PASS |
| 14 | `CsvFileHandler` | Missing CSV file (`missing_no_file.csv`) | Prints notice, returns empty list | PASS |
| 15 | `CsvFileHandler` | Bad CSV rows (non-number, negative amount, `0` ID) | Skips invalid lines, loads valid row `#3` | PASS |
| 16 | `ReportFormatter` | Null proposal safety & `List<? extends User>` | Formats table & `"Loyalty Points: 10"` | PASS |
| 17 | Multithreading | `BidBuffer(0)` guard, `BidProducer` + `BidConsumer` via `BidBuffer(2)` | Rejects `0` capacity, processes all 3 bids | PASS |
| 18 | Concurrency | `AsyncAuditService.calculateTotalAsync` | `Future.get()` returns positive sum | PASS |
| 19 | `UserDAO` | Persist `Customer` loyalty points (`250`) | Loaded `loyaltyPoints == 250` | PASS |
| 20 | `UserDAO` | Persist `ServiceProvider` rating (`4.8`) | Loaded `rating == 4.8` | PASS |
| 21 | `RequestDAO` | Create, update to `IN_PROGRESS`, delete `#701` | Updated status matches, deleted returns `null` | PASS |
| 22 | `TransactionManager` | Atomic booking payment (`$300` from `101` to `201`) | Returns `true`, Alice `$1200`, Provider `$700` | PASS |
| 23 | `TransactionManager` | Insufficient funds (`$5000` on Bob `$200`) | Throws `InsufficientFundsException` | PASS |
| 24 | `TransactionManager` | Missing provider (`9999`), self-transfer, duplicate pay | Throws `DatabaseOperationException` & rolls back Alice balance (`$1200`) | PASS |

## 2. Manual Console & Edge-Case Verification (`app.PrizzConsoleApp`)

- **Invalid menu inputs (`""`, `"abc"`, `"-1"`, `"999999999999"`):** Printed `"Please enter a valid number."` / `"Enter a number between 1 and 10."` and stayed in menu loop.
- **Database <-> Collection sync:** After Option 9 committed Booking `#1001` (`$300.00`), Option 1 immediately showed `Alice Walker` balance updated to `$1200.00` and `FastFreight Co` to `$700.00`.
- **Input validation in Option 8 & Option 9:** Rejected negative IDs, non-finite inputs (`NaN`, `Infinity`), empty titles, duplicate request IDs (`#502`), non-existent customer/provider/request IDs, invalid status strings (`BAD_STATUS`), and already-paid booking IDs (`#1001`) without leaving orphan bookings.
- **Database offline test (`java -cp out app.PrizzConsoleApp` without `lib/*`):** Startup printed a warning (`SQLite JDBC driver not found. Run with lib/*.`), Options 1–7 kept working, and Options 8–9 aborted cleanly with a clear error message.
- **Frontend build (`npm run build`):** Built 63 modules cleanly via Vite (`exit code 0`).
