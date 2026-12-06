package com.yubi.pricing.model;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CashFlow(
    LocalDate accrualStart,
    LocalDate accrualEnd,
    LocalDate paymentDate,
    double yearFraction,
    BigDecimal couponAmount,
    BigDecimal principalAmount,
    BigDecimal totalAmount
) {}
