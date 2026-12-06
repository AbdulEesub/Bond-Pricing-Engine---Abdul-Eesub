Submission Header: Problem 3 — High-Precision Bond Pricing Engine

Candidate Name: Abdul Eesub

Institution \& Roll Identifier: \[Your College Name | Roll Number]

GitHub Repository Link: \[Your Actual GitHub Repo URL]

Target Commit Hash: \[Paste 40-char git rev-parse HEAD output]



\## 1. Problem Definition

Institutional fixed-income desks require deterministic, sub-millisecond bond valuation that strictly obeys ISDA day-count fractions, business-day roll conventions, accrued interest boundaries, non-linear yield-to-maturity solving, and price elasticity of demand modeling for liquidity and market-making decisions.



\## 2. Solution Approach with Usecase

\- Step 1: Parse immutable bond term sheets and zero-coupon yield curves.

\- Step 2: Generate adjusted cash-flow schedules applying Following/Modified-Following weekend roll logic.

\- Step 3: Compute exact year fractions (ACT/360, ACT/365F, 30/360 ISDA, ACT/ACT ISDA) and discount cash flows using BigDecimal (DECIMAL128) to reduce floating-point rounding drift.

\- Step 4: Solve YTM via Newton-Raphson iteration, compute Modified Duration, Convexity, DV01, and Price Elasticity of Demand (Ed), and generate two-way market-making quotes with inventory skew.

\- Trade-off Rationale: Zero external dependencies using pure Java 21 ensures fast builds, deterministic execution, and simple cloud deployment.



\## 3. User Interface Design

Includes an embedded HTTP server (jdk.httpserver) serving an interactive pricing and elasticity dashboard at / (and /api/price JSON endpoint), allowing live adjustment of coupon rates, day-count conventions, curve shifts, and demand elasticity alpha.



\## 4. System Architecture \& Technical Approach

\- Mathematical Formulation: Dirty price P\_dirty = sum(CF\_i \* exp(-r(t\_i) \* t\_i)). Accrued interest AI = F \* c \* tau(t\_prev, t\_settle). YTM solves sum(CF\_i \* (1 + y/m)^(-m\*t\_i)) - P\_dirty = 0 via Newton-Raphson. Price Elasticity of Demand Ed = -alpha \* D\_mod \* y.

\- Data Structures: TreeMap<Double, BigDecimal> provides O(log N) floor/ceiling lookups for piecewise-linear zero-curve interpolation. Java record types provide immutable data models.



\## 5. Invariants, Concurrency \& Edge Conditions

\- Financial Invariants: Dirty price equals clean price plus accrued interest; bond price decreases as yield rises; positive convexity; negative demand elasticity.

\- Concurrency: Stateless engine and immutable records allow safe reuse across threads.

\- Edge Cases Tested: Leap-year ACT/ACT ISDA year fraction, clean/dirty parity, price-yield monotonicity, and positive convexity.



\## 6. Empirical Benchmarks \& Performance Metrics

\- Environment: Java 21 runtime on local Windows x86\_64 machine.

\- Metrics (50,000 bonds): 53,683 bonds/sec throughput; p50 latency 17.00 us; p99 latency 58.60 us; test suite runs in under 3 seconds.



\## 7. Trade-Off Analysis \& Scalability Limits

\- Trade-off: BigDecimal is used for monetary/cash-flow arithmetic while double is used inside the iterative YTM solver and risk/elasticity math for speed.

\- 10x Scale Bottleneck \& Remediation: High-volume runs creating many BigDecimal objects can increase GC pressure. Remediation: reuse precomputed schedule/year-fraction arrays and partition batches across threads.



\## 8. AI Assistance Audit Log (Mandatory)

\- Tools Used: Gemini AI assistant for code scaffolding, test setup, and deployment instructions.

\- Bug Diagnosis \& Fix: Initial ACT/ACT ISDA logic needed careful handling across calendar years; updated to split periods across year boundaries using LocalDate.lengthOfYear() (365 vs 366 days).

