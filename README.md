# High-Precision Bond Pricing & Price Elasticity Engine

Deterministic, zero-dependency Java 21 fixed-income pricing and market-making engine.

## One-Command Execution
```bash
docker build -t yubi-bond-engine . && docker run --rm yubi-bond-engine
```

## Local Execution (JDK 21+)
```bash
mkdir -p out && javac -d out src/com/yubi/pricing/model/*.java src/com/yubi/pricing/convention/*.java src/com/yubi/pricing/engine/*.java src/com/yubi/pricing/Main.java tests/com/yubi/pricing/InvariantTestSuite.java
java -cp out com.yubi.pricing.InvariantTestSuite
java -cp out com.yubi.pricing.Main
```

## Interactive Web Terminal
Run with `--server` flag and open `http://localhost:8080` (or set `PORT` in cloud environments).
