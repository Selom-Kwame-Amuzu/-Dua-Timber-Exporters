# Dua Timber Exporters: Daily Manifest Tally

Starter repository for the **Java Advanced** applied lab. Read the lab brief
alongside this repository; it explains the business, what you must deliver, and how
your work is assessed.

## What this is

This is the tally that reads the port's manifests, one per vessel, totals the weight loaded on each vessel, and flags every container over its legal limit. The corrected version produces the expected totals under load, fails fast on malformed input, and closes manifest readers deterministically.

Supporting documents:
- [`DIAGNOSIS.md`](DIAGNOSIS.md) — pre-fix stress evidence and root-cause diagnosis.
- [`DESIGN_NOTES.md`](DESIGN_NOTES.md) — fix rationale and safe extension point for `TRANSHIPMENT`.
- [`STRESS_EVIDENCE.md`](STRESS_EVIDENCE.md) — before/after stress evidence.

## Running it

The program is plain Java with no runtime dependencies. You need JDK 21. Sample data
is already in `data/`.

```bash
javac -d target/classes $(find src/main/java -name "*.java")

# run the job once and print the vessel totals and overweight flags
java -cp target/classes tally.app.BatchTally run

# reproduce the failures: runs the job many times and compares each result
# with the known correct answer (default 200 runs on 16 threads)
java -cp target/classes tally.app.BatchTally stress
java -cp target/classes tally.app.BatchTally stress 500 8     # runs, then threads

# regenerate the sample data (optional; test/tooling source set, rewrites data/ and the expected answer)
mvn -q test-compile
java -cp "target/classes:target/test-classes" tally.app.ManifestGenerator
```

Run `stress` first, before changing anything. It is your evidence: note how many runs
come out wrong, how many had a worker thread crash, and the count of log readers opened
and closed. Run it again after each fix.

## Tests

Unit tests use JUnit 5 as a test-only dependency and run with Maven:

```bash
mvn test
```

The `stress` harness remains the end-to-end check; the unit tests cover the weight
rules, manifest parsing and result merging.

## What to hand in

See the lab brief: DIAGNOSIS.md, committed before your first code change and using the
stress results as evidence; a corrected version that is right under load, with before and
after stress results; a short design rationale; and one improvement. You will talk
through your work in a live review.
