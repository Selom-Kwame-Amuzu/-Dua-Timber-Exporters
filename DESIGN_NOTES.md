# Design Notes

## Goals
- Make the tally correct under load (no wrong totals, no crashes, no file-handle leaks).
- Preserve the program's reported output/behavior.
- Fix root causes (no symptom-hiding, no serialization "fix").
- Make the upcoming consignment type (`TRANSHIPMENT`, own weight rules) safe to add.

## Key decisions

### 1. Per-file local aggregation + main-thread merge (concurrency fix)
**Problem:** workers concurrently mutated shared non-thread-safe state (`HashMap`, `ArrayList`, plain `long`) and performed non-atomic read-modify-write updates.

**Chosen approach:** each manifest file is processed by a task that returns a local `FileTally` (local map/count/warnings). The main thread waits for all futures, checks for failures, then merges results into a `TallyResult`.

**Why this over alternatives:**
- **Over shared `ConcurrentHashMap` + atomics:** simpler to reason about; no shared mutable business state during processing; merge logic is explicit and deterministic.
- **Over synchronizing the whole method / single-threading:** would hide races by serializing work, violating the lab constraint and reducing throughput on busy days.
- **Over locking shared structures:** easy to miss a field/operation and still racy; harder to prove complete.

**Safety property:** no task mutates shared tally state; merge happens only after `Future.get()` confirms task completion.

### 2. Explicit resource management (leak fix)
**Problem:** manifest readers were never closed.

**Chosen approach:** try-with-resources around `openLog(f)` (UTF-8 `InputStreamReader` over `Files.newInputStream`). Open/close counters remain for stress evidence.

**Why:** deterministic cleanup on normal and error paths; prevents FD exhaustion under sustained load.

### 3. Fail-fast error handling (no silent partial success)
**Problem:** read errors were swallowed and executor termination/failures were not surfaced.

**Chosen approach:**
- Parse/format errors throw `IllegalArgumentException` with file + line number + raw line.
- I/O errors throw `IOException` with manifest context.
- `tally()` uses `Future.get()` to surface worker exceptions and checks `awaitTermination()` (timeout => `shutdownNow()` + error).
- `stress()` records failed runs and continues reporting.

**Why:** a partial tally must not look successful; failures are visible and actionable.

### 4. `ConsignmentType` enum as single source of truth (extensibility)
**Problem:** DOMESTIC/EXPORT rules were duplicated string/limit checks.

**Chosen approach:** nested `ConsignmentType` enum with limit and parsing:
- `DOMESTIC(28_000)`, `EXPORT(26_000)`
- `fromManifestToken(...)` parses/validates tokens (unknown => fail fast)
- `isOverweight(...)` and `warningLabel()` centralize rule/format

**How TRANSHIPMENT is added safely:**
1. Add one enum constant: `TRANSHIPMENT(<weightLimitKg>)`.
2. No parsing/overweight/warning-logic changes required because all call sites use the enum.
3. Unknown/mistyped tokens fail fast; centralized rule avoids silently missed limit checks.

This keeps "every place needing a change" to the enum definition.

### 5. Improvement beyond brief: CI-friendly stress exit code
**Change:** `stress` exits non-zero when any run is wrong, any worker run crashes/fails, or opened/closed reader counts mismatch.

**Why it matters:** makes correctness regression-detectable in CI/scripts (machine-verifiable), protecting future changes (including adding `TRANSHIPMENT`) from reintroducing silent under-load failures.

## Output/behavior compatibility
- `run` output format/values preserved.
- Stress summary format preserved; added non-zero exit status only on failure.
- Data generation logic preserved (same seed/rules/output).