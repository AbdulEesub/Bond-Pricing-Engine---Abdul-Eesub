package com.yubi.pricing;

import com.yubi.pricing.convention.DayCountCalculator;
import com.yubi.pricing.engine.BondPricingEngine;
import com.yubi.pricing.model.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.NavigableMap;
import java.util.TreeMap;

public class InvariantTestSuite {
    public static void main(String[] args) {
        BondPricingEngine engine = new BondPricingEngine();
        NavigableMap<Double, BigDecimal> flatCurveMap = new TreeMap<>();
        flatCurveMap.put(1.0, new BigDecimal("0.0600"));
        flatCurveMap.put(10.0, new BigDecimal("0.0600"));
        MarketCurve flatCurve = new MarketCurve(flatCurveMap);

        BondTermSheet bond = new BondTermSheet("TEST-INV-1", new BigDecimal("1000"), new BigDecimal("0.08"),
            2, LocalDate.of(2025, 1, 1), LocalDate.of(2030, 1, 1), DayCountConvention.ACT_365F,
            BusinessDayConvention.FOLLOWING, false, new BigDecimal("1.5"));
        PricingResult res = engine.price(bond, flatCurve, LocalDate.of(2026, 4, 15), null);
        BigDecimal recomputedDirty = res.cleanPrice().add(res.accruedInterest());
        assertCondition(recomputedDirty.subtract(res.dirtyPrice()).abs().doubleValue() < 1e-6,
            "Dirty = Clean + Accrued invariant failed");

        NavigableMap<Double, BigDecimal> highCurveMap = new TreeMap<>();
        highCurveMap.put(1.0, new BigDecimal("0.0900"));
        highCurveMap.put(10.0, new BigDecimal("0.0900"));
        PricingResult highYieldRes = engine.price(bond, new MarketCurve(highCurveMap), LocalDate.of(2026, 4, 15), null);
        assertCondition(highYieldRes.cleanPrice().compareTo(res.cleanPrice()) < 0,
            "Price must strictly decrease when yields increase");
        assertCondition(res.convexity().compareTo(BigDecimal.ZERO) > 0,
            "Option-free bond convexity must be strictly positive");

        assertCondition(res.priceElasticityOfDemand().compareTo(BigDecimal.ZERO) < 0,
            "Price elasticity of demand must be negative for normal fixed-income assets");

        double leapYf = DayCountCalculator.yearFraction(LocalDate.of(2024, 1, 1), LocalDate.of(2025, 1, 1), DayCountConvention.ACT_ACT_ISDA);
        assertCondition(Math.abs(leapYf - 1.0) < 1e-9, "Full leap year ACT/ACT ISDA must equal 1.0");

        System.out.println("ALL INVARIANT & EDGE-CASE TESTS PASSED SUCCESSFULLY.");
    }

    private static void assertCondition(boolean cond, String msg) {
        if (!cond) throw new AssertionError(msg);
    }
}
