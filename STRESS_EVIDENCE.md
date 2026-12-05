# Stress Evidence (Before / After)

## Environment / command
- Java: JDK 21
- Compile: `javac -d target/classes src/main/java/BatchTally.java`
- Stress: `java -cp target/classes BatchTally stress 200 16` (also verified with 500 runs)
- Oracle: `data/EXPECTED.txt` => `191802923,251,251` (`grandTotal,overweightContainers,overweightWarningsCount`)

## Before fix (baseline, pre-code-change)
Command:
```bash
javac -d target/classes src/main/java/BatchTally.java
java -cp target/classes BatchTally stress
```

Observed:
```text
run 0: grand 182441537 (expected 191802923), overweight containers 239 (expected 251), overweight flags 225 (expected 251), a worker thread crashed
run 1: grand 185127361 (expected 191802923), overweight containers 241 (expected 251), overweight flags 227 (expected 251), a worker thread crashed
run 2: grand 181162406 (expected 191802923), overweight containers 242 (expected 251), overweight flags 234 (expected 251), a worker thread crashed
run 3: grand 191802923 (expected 191802923), overweight containers 251 (expected 251), overweight flags 242 (expected 251)
run 4: grand 191582681 (expected 191802923), overweight containers 251 (expected 251), overweight flags 248 (expected 251)
...
--- 200 runs on 16 threads: 198 wrong, 3 with a crashed worker, 2 correct
--- log readers opened: 30000, closed: 0
```

## After fix (final)
Commands:
```bash
javac -d target/classes src/main/java/BatchTally.java
java -cp target/classes BatchTally run
java -cp target/classes BatchTally stress 200 16
java -cp target/classes BatchTally stress 500 16
```

Observed:
```text
150 vessels loaded, 191802923 kg in total.
251 containers over their legal limit, for example:
  Overweight: DUA001-23 on VESSEL_001, 26334 kg (export limit 26000)
  Overweight: DUA001-27 on VESSEL_001, 26156 kg (export limit 26000)
  Overweight: DUA002-21 on VESSEL_002, 26596 kg (export limit 26000)
  Overweight: DUA002-47 on VESSEL_002, 26148 kg (export limit 26000)
  Overweight: DUA003-48 on VESSEL_003, 26496 kg (export limit 26000)
```

```text
--- 200 runs on 16 threads: 0 wrong, 0 with a crashed worker, 200 correct
--- log readers opened: 30000, closed: 30000
```

```text
--- 500 runs on 16 threads: 0 wrong, 0 with a crashed worker, 500 correct
--- log readers opened: 75000, closed: 75000
```

## Result
- Wrong totals/crashed runs eliminated in stress runs (200 and 500 runs, 16 threads).
- Reader handles balanced (opened == closed), confirming leak fix.
- Reported output preserved (same totals/count/format as expected oracle).