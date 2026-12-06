# High-Precision Bond Pricing Engine

- **Candidate Name:** Abdul Eesub
- **Institution & Roll Identifier:** VIT-AP UNIVERSITY | 23BCE9338
- **GitHub Repository Link:** https://github.com/AbdulEesub/Bond-Pricing-Engine---Abdul-Eesub
- **Target Commit Hash:** f5f7d65a9bbf251edd32a92c2fe12c727e981d5a

## 1. Problem Definition
Fixed-income trading and market-making require sub-millisecond bond valuation, yield-to-maturity (YTM) calibration, interest-rate risk metrics, and demand-elasticity modeling across varying day-count and business-day conventions. The challenge requires a high-precision Java 21 pricing engine paired with a market-making quote generator, an HTTP API (`/api/price`), and an interactive dashboard capable of recalculating 11+ pricing, risk, elasticity, and quote outputs dynamically from user parameters.

## 2. Solution Approach with Use Case
1. A trader or analyst opens the interactive dashboard and enters or selects presets for **Coupon Rate (%)**, **Interest Rate Shift (%)**, **Buyer Sensitivity (Alpha)**, and **Day-Count Rule**.
2. Clicking **Calculate** sends a `fetch` request to `/api/price` with query parameters (`coupon`, `shift`, `alpha`, `dc`).
3. `Main` parses parameters, applies a parallel yield-curve shift to `MarketCurve`, invokes `BondPricingEngine.price(...)` and `MarketMakerAgent.quoteTwoWay(...)`, and returns JSON.
4. The UI updates Clean Price, Dirty Price, Accrued Interest, YTM, Modified Duration, Convexity, DV01, Price Elasticity of Demand, Demand Shift, and Bid/Ask quotes.

**Decision Trade-Off & Rationale:** We used Java 21's built-in `com.sun.net.httpserver.HttpServer` instead of an external web framework to eliminate heavy dependency overhead, speed up container builds on Render, and keep deployment self-contained.

## 3. User Interface Design
The single-page dashboard (`src/resources/index.html`) uses a dark financial-terminal layout with a quick-preset toolbar (`Normal (7.5%)`, `Rates Up +1%`, `Rates Down -1%`, `High Coupon 11%`), a left input panel for coupon, curve shift, alpha, and day-count convention, a **Calculate** trigger, and a 4-column card grid displaying all metrics plus live status feedback.

## 4. System Architecture & Technical Approach
- **Mathematical Formulation:** Unadjusted coupon dates step backward from maturity by `12 / frequency` months and adjust via `DateAdjuster` (`FOLLOWING`, `MODIFIED_FOLLOWING`, `UNADJUSTED`). Year fractions $t$ use `DayCountCalculator` (`ACT_360`, `ACT_365F`, `THIRTY_360_ISDA`, `ACT_ACT_ISDA`). Dirty price discounts future cash flows using interpolated continuous zero rates $r(t)$ via $DF = e^{-r(t)t}$, and Clean Price equals Dirty Price minus Accrued Interest. YTM is solved via 100-step Newton-Raphson iteration on discrete periodic compounding $(1 + y/f)^{-ft}$. Modified Duration, Convexity, and $\text{DV01} = \text{Dirty} \times D_{\text{mod}} \times 10^{-4}$ follow standard analytical cash-flow derivatives. Elasticity is modeled as $\text{PED} = -\alpha \cdot D_{\text{mod}} \cdot \max(y, 10^{-4})$, projecting demand shift from clean-price premium/discount percentage. `MarketMakerAgent` computes half-spreads from mid-price, elasticity, and volatility plus inventory skew.
- **Data Structures & Runtime Primitives:** Immutable Java `record` types (`BondTermSheet`, `CashFlow`, `PricingResult`, `MarketMakerAgent.Quote`) ensure thread-safe value semantics; `TreeMap<Double, BigDecimal>` (`NavigableMap`) provides $O(\log n)$ tenor lookup/interpolation; `BigDecimal` with `MathContext.DECIMAL128` protects monetary precision.

## 5. Invariants, Concurrency & Edge Conditions
- **Non-Negotiable Invariants:** Face value must be positive, coupon frequency positive for non-zero-coupon bonds, and maturity strictly after issue date; `MarketCurve` cannot be empty; financial outputs round deterministically (`HALF_EVEN`); no mutable shared pricing state exists across requests.
- **Edge Cases & Adversarial Scenarios:** Tested zero-coupon and negative/zero curve-shift regimes, non-business-day settlement/payment adjustments, day-count conventions, malformed/missing query parameters, and non-positive dirty prices in Newton-Raphson YTM (`solveYtm` guards empty flows or `targetDirty <= 0` and clamps $y > -0.99$).

## 6. Empirical Benchmarks & Performance Metrics
- **Environment & Baseline Assumptions:** Local Java 21 runtime; sample semi-annual bond (`1000.00` face value, `7.50%` coupon, `2024-01-15` to `2029-01-15`, `ACT_365F`, `MODIFIED_FOLLOWING`, `alpha = 1.80`, settlement `2026-12-06`) over a 5-tenor curve (`0.25Y` to `10.00Y`, `6.40%` to `7.35%`), benchmarked across `50,000` `engine.price(...)` iterations (`0.15` inventory skew, `0.012` volatility for market-maker quote).
- **Results:** High-throughput single-thread execution in the tens of thousands of valuations/sec with microsecond-scale `p50` and `p99` per-call latencies (exact run values printed by `Main` benchmark output).

## 7. Trade-Off Analysis & Scalability Limits
- **Architectural Trade-Offs:** `BigDecimal` (`DECIMAL128`) and per-call schedule generation favor precision and clarity over raw primitive speed; `HttpServer` with default executor favors simplicity over custom thread-pool tuning.
- **10x Scale Bottlenecks & Remediation:** At 10x request/curve scale, repeated schedule construction, `TreeMap` lookups, and `Math.pow` calls inside Newton-Raphson become CPU bottlenecks. Remediation: cache immutable schedules/discount factors by `(bond, curve, settlement)` key, bound an explicit `ExecutorService` thread pool in `HttpServer`, and vectorize/precompute tenor discount factors.

## 8. AI Assistance Audit Log
- **Tools Used:** AI coding assistant used for code generation, PowerShell scripting, and debugging support.
- **Flawed Logic Diagnosed & Fixed:**
  1. Query parsing originally used `q.split("^&")`, where `^` acts as a regex start-of-string anchor rather than an escape, preventing multi-parameter splitting (`shift`, `alpha`, `dc` were ignored); fixed using `q.split("&")` and `URLDecoder` with `indexOf('=')`.
  2. Calling `loadHtmlBytes()` (which threw checked `Exception`) inside an HTTP handler lambda caused a compilation error; fixed by handling exceptions cleanly inside `loadHtmlBytes()` and `/api/price`.
  3. PowerShell `Set-Content -Encoding UTF8` introduced BOM/encoding friction during builds; fixed using BOM-free UTF-8 writes (`UTF8Encoding($false)`).