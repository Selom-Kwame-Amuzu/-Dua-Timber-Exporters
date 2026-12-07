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

### 4. `ConsignmentType` as single source of truth (extensibility)
**Problem:** DOMESTIC/EXPORT rules were duplicated string/limit checks.

**Chosen approach:** a `ConsignmentType` rule interface (shared default overweight/label logic) with concrete type classes and a registry:
- `DomesticConsignment` (`DOMESTIC`, 28_000 kg), `ExportConsignment` (`EXPORT`, 26_000 kg)
- `ConsignmentTypes.fromManifestToken(...)` parses/validates tokens (unknown => fail fast via typed exception)
- `ConsignmentType.isOverweight(...)` and `warningLabel()` centralize rule/format
- `DefaultConsignmentTypes` is the composition/wiring point; services accept injected `ConsignmentTypes`

**How TRANSHIPMENT is added safely:**
1. Add one concrete class (e.g. `TranshipmentConsignment`) with its token/limit.
2. Register it in `DefaultConsignmentTypes.REGISTRY`.
3. No parsing/overweight/warning-logic changes required because call sites use the `ConsignmentType` abstraction.
4. Unknown/mistyped tokens fail fast; centralized rule avoids silently missed limit checks.

This keeps the type-specific change local (new class + registry wiring), with no scattered limit checks.

### 5. Improvement beyond brief: diagnosable stress failures
**Change:** stress now prints stack traces for failed/crashed runs (limited to shown failures) and routes report output through a single output sink. Domain-specific exceptions (`UnknownConsignmentTypeException`, `MalformedManifestRecordException`, `ManifestReadException`, etc.) preserve file/line/cause context.

**Why it matters:** when a run crashes under load, a one-line summary is not enough to debug; the stack trace and typed cause make failures actionable. The stress command also preserves a non-zero exit status on wrong/crashed/leaking runs so CI/scripts can detect regressions.

## Output/behavior compatibility
- `run` output format/values preserved.
- Stress summary format preserved; stress still exits non-zero on wrong/crashed/leaking runs.
- Data generation logic preserved (same seed/rules/output), moved to test/tooling (`tally.app.ManifestGenerator`).