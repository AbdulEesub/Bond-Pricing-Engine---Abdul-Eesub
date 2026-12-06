package com.yubi.pricing.model;

import java.math.BigDecimal;
import java.time.LocalDate;

public record BondTermSheet(
    String isin,
    BigDecimal faceValue,
    BigDecimal couponRate,
    int frequency,
    LocalDate issueDate,
    LocalDate maturityDate,
    DayCountConvention dayCount,
    BusinessDayConvention businessDayConvention,
    boolean isZeroCoupon,
    BigDecimal demandElasticityAlpha
) {
    public BondTermSheet {
        if (faceValue.compareTo(BigDecimal.ZERO) <= 0) throw new IllegalArgumentException("Face value must be positive");
        if (frequency <= 0 && !isZeroCoupon) throw new IllegalArgumentException("Coupon frequency must be positive");
        if (!maturityDate.isAfter(issueDate)) throw new IllegalArgumentException("Maturity must be after issue date");
    }
}
