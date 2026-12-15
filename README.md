# PRIZZ

Put the problem out. Let the market answer.

This repository contains two parts:
1. **`java-prizz/`** — The core Java console application (OOP, Collections, Multithreading, JDBC with SQLite, Lambdas, Stream API, Generics, and File I/O). See [java-prizz/README.md](java-prizz/README.md) and [java-prizz/TESTING.md](java-prizz/TESTING.md) for setup, architecture, test evidence, and run commands.
2. **Root React UI (`src/`)** — An interactive React + Vite + Tailwind web prototype running locally in browser `localStorage` (with a reference Postgres schema in `supabase/schema.sql`).

## Java Console Quick Start

```powershell
cd java-prizz
mkdir out -ErrorAction SilentlyContinue
javac -Xlint:all -d out src\app\*.java src\arrays\*.java src\collections\*.java src\database\*.java src\enums\*.java src\exceptions\*.java src\fileio\*.java src\generics\*.java src\models\*.java src\multithreading\*.java src\streams\*.java src\tests\*.java
java --enable-native-access=ALL-UNNAMED -cp "out;lib\*" app.PrizzConsoleApp
```

## Web UI Demo Setup

1. Install dependencies:
   ```bash
   npm install
   ```
2. Start the dev server:
   ```bash
   npm run dev
   ```
3. Build for production:
   ```bash
   npm run build
   ```
4. Open `/admin` and click **Reset demo** to load the seeded "150 chairs" scenario in `localStorage`. (`supabase/schema.sql` and `.env.example` are included for optional Supabase Postgres/Realtime setup.)
