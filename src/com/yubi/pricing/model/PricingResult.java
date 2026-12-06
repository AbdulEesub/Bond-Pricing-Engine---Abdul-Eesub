package com.yubi.pricing.model;

import java.math.BigDecimal;
import java.util.List;

public record PricingResult(
    String isin,
    BigDecimal cleanPrice,
    BigDecimal dirtyPrice,
    BigDecimal accruedInterest,
    BigDecimal yieldToMaturity,
    BigDecimal modifiedDuration,
    BigDecimal convexity,
    BigDecimal dv01,
    BigDecimal priceElasticityOfDemand,
    BigDecimal projectedDemandShiftPct,
    List<CashFlow> schedule
) {}
