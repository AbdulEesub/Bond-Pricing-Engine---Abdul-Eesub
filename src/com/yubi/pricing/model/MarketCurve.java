package com.yubi.pricing.model;

import java.math.BigDecimal;
import java.util.NavigableMap;
import java.util.TreeMap;

public final class MarketCurve {
    private final NavigableMap<Double, BigDecimal> zeroRates;

    public MarketCurve(NavigableMap<Double, BigDecimal> zeroRates) {
        if (zeroRates == null || zeroRates.isEmpty()) {
            throw new IllegalArgumentException("Yield curve cannot be empty");
        }
        this.zeroRates = new TreeMap<>(zeroRates);
    }

    public double getZeroRate(double t) {
        if (t <= zeroRates.firstKey()) return zeroRates.firstEntry().getValue().doubleValue();
        if (t >= zeroRates.lastKey()) return zeroRates.lastEntry().getValue().doubleValue();

        var lower = zeroRates.floorEntry(t);
        var upper = zeroRates.ceilingEntry(t);
        if (lower.getKey().equals(upper.getKey())) return lower.getValue().doubleValue();

        double t1 = lower.getKey(), t2 = upper.getKey();
        double r1 = lower.getValue().doubleValue(), r2 = upper.getValue().doubleValue();
        return r1 + (r2 - r1) * ((t - t1) / (t2 - t1));
    }
}
