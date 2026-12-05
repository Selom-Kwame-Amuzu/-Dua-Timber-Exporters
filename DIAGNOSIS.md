# DIAGNOSIS.md

## Baseline (before any code change)

Command run (from repo root):

```bash
javac -d target/classes src/main/java/BatchTally.java
java -cp target/classes BatchTally stress
```

Observed baseline (`stress`, default 200 runs, 16 threads):

- `--- 200 runs on 16 threads: 198 wrong, 3 with a crashed worker, 2 correct`
- `--- log readers opened: 30000, closed: 0`

Representative failing runs (from the same baseline run):

- `run 0: grand 182441537 (expected 191802923), overweight containers 239 (expected 251), overweight flags 225 (expected 251), a worker thread crashed`
- `run 1: grand 185127361 (expected 191802923), overweight containers 241 (expected 251), overweight flags 227 (expected 251), a worker thread crashed`
- `run 3: grand 191802923 (expected 191802923), overweight containers 251 (expected 251), overweight flags 242 (expected 251)` (grand/count matched, flags wrong)
- `run 4: grand 191582681 (expected 191802923), overweight containers 251 (expected 251), overweight flags 248 (expected 251)`

`java -cp target/classes BatchTally run` also produced a wrong/interleaved result in one observed run (`151 vessels loaded, 181217717 kg in total`, `230` overweight containers) with a worker-thread exception stack trace interleaved in output.

Expected oracle (`data/EXPECTED.txt`): `191802923,251,251` (`grandTotal,overweightContainers,overweightWarningsCount`).

## What is failing

1. **Wrong totals / wrong overweight results (intermittent).** Grand total, overweight-container count, and/or overweight warning count are often wrong; occasionally all match by luck.
2. **Worker crashes (intermittent).** Some runs include an uncaught worker-thread exception.
3. **Resource leak (deterministic).** Every manifest reader opened is never closed (30000 opened / 0 closed in 200x150 runs). Over time this matches the reported "fails to open new ones" symptom.
4. **Incomplete work can be reported as success (risk).** Read failures are caught and logged, but processing continues and a total is still returned.

## Defects and root causes

### D1. Unsynchronized shared mutable state (data races) — primary correctness defect
**Location:** `BatchTally` shared fields and `processFile()` / `tally()`:
- `final Map<String, Long> totals = new HashMap<>()`
- `long overweightContainers = 0`
- `final List<String> warnings = new ArrayList<>()`

**Root cause:** multiple executor worker threads concurrently mutate/read these non-thread-safe fields with no synchronization or happens-before coordination.
- `HashMap` is not thread-safe; concurrent `getOrDefault`/`put`/resize is a data race.
- `totals.put(key, totals.getOrDefault(key, 0L) + value)` is a non-atomic read-modify-write (lost update).
- `overweightContainers = overweightContainers + 1` is a non-atomic read-modify-write on a plain `long` (lost update / visibility problem).
- `warnings` (`ArrayList`) is concurrently mutated/iterated.
- `tally()` resets state with plain writes while relying only on executor shutdown for completion.

**Why intermittent / load-dependent:** correctness depends on thread scheduling interleaving. With 16 threads processing 150 files repeatedly, races are frequent but not identical each run; some runs accidentally produce the expected numbers (2/200), others lose different updates. A single-thread/quiet run is much less likely to expose it.

**Business risk:** silently wrong cargo totals and missed overweight flags. An overweight container can be missed (fine/refused shipment) or weights can be misreported.

### D2. Concurrent collection corruption causing crashes / undefined behavior
**Location:** same shared `HashMap` / `ArrayList` accessed by `processFile()`.

**Root cause:** concurrent structural mutation of non-thread-safe collections can corrupt internal invariants (HashMap buckets/tree nodes; ArrayList backing array/size). This can surface as runtime exceptions, inconsistent reads, or other undefined behavior.

**Why intermittent / load-dependent:** only specific interleavings hit unsafe structural windows; higher concurrency increases probability.

**Evidence:** 3 runs reported "a worker thread crashed"; a `run` showed interleaved worker exception output and an impossible vessel count (`151 vessels loaded` for 150 manifest files), consistent with corrupted map state.

**Business risk:** crashed or partially processed runs, and corrupted state that can also produce silent miscounts.

### D3. Manifest readers are never closed (file-handle leak) — deterministic defect
**Location:** `processFile()` opens a reader with `openLog(f)` but never closes it (no try-with-resources / finally). `openLog()` wraps a `FileReader` in a `BufferedReader` and counts opens/closes.

**Root cause:** missing resource management.

**Why intermittent / load-dependent:** the leak happens on every file read (deterministic). The visible failure appears after enough accumulated open descriptors (busy day / repeated runs), causing "too many open files" / inability to open new manifests.

**Evidence:** stress baseline reported `log readers opened: 30000, closed: 0` (200 runs x 150 files).

**Business risk:** tally stops being able to read manifests on busy/long runs, forcing manual checking and delaying sailings.

### D4. Read failures are swallowed (partial tally can look successful)
**Location:** `processFile()` catches `IOException`, prints `could not read ...`, and returns normally.

**Root cause:** file-read errors are not propagated to fail the run or mark results incomplete; `tally()` still returns/prints aggregated totals.

**Why intermittent / load-dependent:** occurs when a file cannot be read (missing/locked/corrupt input, or FD exhaustion caused by D3).

**Business risk:** incomplete data can produce an undercounted but "successful" report — a silent wrong answer.

### D5. Warning dedupe is racy (and contributes to missing flags)
**Location:** `addWarning()`.

**Root cause:** check-then-act (`for` scan then `warnings.add`) on a shared `ArrayList` without synchronization; concurrent iteration/mutation is unsafe. This can lose warnings, duplicate work, or throw runtime exceptions.

**Why intermittent / load-dependent:** scheduling-dependent; more workers means more contention.

**Evidence:** warning count is frequently below expected (e.g. 225/242/248 vs 251) even when other totals sometimes match.

**Business risk:** overweight containers may not be flagged in the report.

### D6. Weak executor/termination error handling
**Location:** `tally()`.

**Root cause:** `pool.awaitTermination(1, TimeUnit.MINUTES)` return value is ignored; no timeout/failure handling; task exceptions are not collected by the caller (`runOnce()` does not install an uncaught-exception handler). A timed-out or failed task set can still produce a returned total.

**Why intermittent / load-dependent:** shows up on hangs (e.g. corruption-induced loop), slow runs, or worker crashes.

**Business risk:** partial/incomplete result may be reported as complete.

### D7. Secondary/design issues (not the main reported failures)
- `FileReader` uses platform default charset (portability risk); manifest data is ASCII.
- No validation for malformed records/arguments.
- Consignment type rules are duplicated string `if/else` checks (`DOMESTIC`/`EXPORT`) in parsing logic; adding a third type (transhipment, per brief) is easy to miss in one place. This is a design risk for the upcoming change.

## Most dangerous defect for this business

**D1 (silent wrong totals/missed overweight flags due to data races) is the most dangerous.** It produces plausible but incorrect output without a hard failure, so an overweight container can slip through to sailing (fine, refused shipment, safety/compliance incident) or cargo weights can be misstated. Crashes (D2) and file-open failures (D3) are serious, but they are visible; silent wrong answers are harder to detect and directly create business/compliance loss.

## Fix direction (planned; no fixes applied in this diagnosis)

- Isolate per-run state and remove shared mutable races: parse records into immutable values and aggregate via thread-safe structures or per-task local aggregation merged after completion (`Callable`/`Future`/collector pattern). Do not "fix" by serializing all work.
- Close every manifest reader with try-with-resources and use explicit UTF-8.
- Make read/processing failures fail the run (or return an explicit error) instead of printing and continuing.
- Check executor termination/failures (`awaitTermination` result, surfaced task exceptions).
- Model consignment rules as a single explicit type (e.g. enum/strategy with limit per type) so adding `TRANSHIPMENT` requires one centralized change and compiler-visible updates.
