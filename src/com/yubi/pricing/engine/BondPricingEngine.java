package com.yubi.pricing.engine;

import com.yubi.pricing.convention.DateAdjuster;
import com.yubi.pricing.convention.DayCountCalculator;
import com.yubi.pricing.model.*;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class BondPricingEngine {
    private static final MathContext MC = MathContext.DECIMAL128;
    private static final int SCALE = 8;

    public List<CashFlow> generateSchedule(BondTermSheet bond) {
        if (bond.isZeroCoupon()) {
            double yf = DayCountCalculator.yearFraction(bond.issueDate(), bond.maturityDate(), bond.dayCount());
            LocalDate payDate = DateAdjuster.adjust(bond.maturityDate(), bond.businessDayConvention());
            return List.of(new CashFlow(bond.issueDate(), bond.maturityDate(), payDate, yf, BigDecimal.ZERO, bond.faceValue(), bond.faceValue()));
        }
        int monthsStep = 12 / bond.frequency();
        List<LocalDate> unadjustedDates = new ArrayList<>();
        LocalDate cursor = bond.maturityDate();
        while (cursor.isAfter(bond.issueDate())) {
            unadjustedDates.add(cursor);
            cursor = cursor.minusMonths(monthsStep);
        }
        unadjustedDates.add(bond.issueDate());
        Collections.reverse(unadjustedDates);

        List<CashFlow> schedule = new ArrayList<>(unadjustedDates.size() - 1);
        for (int i = 1; i < unadjustedDates.size(); i++) {
            LocalDate start = unadjustedDates.get(i - 1);
            LocalDate end = unadjustedDates.get(i);
            LocalDate payDate = DateAdjuster.adjust(end, bond.businessDayConvention());
            double yf = DayCountCalculator.yearFraction(start, end, bond.dayCount());

            BigDecimal coupon = bond.faceValue()
                .multiply(bond.couponRate(), MC)
                .multiply(BigDecimal.valueOf(yf), MC);
            BigDecimal principal = (i == unadjustedDates.size() - 1) ? bond.faceValue() : BigDecimal.ZERO;
            schedule.add(new CashFlow(start, end, payDate, yf, coupon, principal, coupon.add(principal, MC)));
        }
        return schedule;
    }

    public PricingResult price(BondTermSheet bond, MarketCurve curve, LocalDate settlementDate, BigDecimal marketCleanPriceOpt) {
        List<CashFlow> fullSchedule = generateSchedule(bond);
        List<CashFlow> futureFlows = new ArrayList<>();
        BigDecimal accrued = BigDecimal.ZERO;

        for (CashFlow cf : fullSchedule) {
            if (cf.paymentDate().isAfter(settlementDate)) {
                futureFlows.add(cf);
                if (cf.accrualStart().isBefore(settlementDate)) {
                    double elapsedYf = DayCountCalculator.yearFraction(cf.accrualStart(), settlementDate, bond.dayCount());
                    accrued = bond.faceValue()
                        .multiply(bond.couponRate(), MC)
                        .multiply(BigDecimal.valueOf(elapsedYf), MC);
                }
            }
        }

        BigDecimal dirtyPrice = BigDecimal.ZERO;
        for (CashFlow cf : futureFlows) {
            double t = DayCountCalculator.yearFraction(settlementDate, cf.paymentDate(), bond.dayCount());
            double r = curve.getZeroRate(t);
            double df = Math.exp(-r * t);
            dirtyPrice = dirtyPrice.add(cf.totalAmount().multiply(BigDecimal.valueOf(df), MC), MC);
        }

        BigDecimal cleanPrice = dirtyPrice.subtract(accrued, MC);
        if (marketCleanPriceOpt != null) {
            cleanPrice = marketCleanPriceOpt;
            dirtyPrice = cleanPrice.add(accrued, MC);
        }

        double ytm = solveYtm(futureFlows, settlementDate, dirtyPrice.doubleValue(), bond.frequency(), bond.dayCount());
        double[] riskMetrics = computeDurationAndConvexity(futureFlows, settlementDate, dirtyPrice.doubleValue(), ytm, bond.frequency(), bond.dayCount());
        double modDuration = riskMetrics[0];
        double convexity = riskMetrics[1];
        double dv01 = dirtyPrice.doubleValue() * modDuration * 0.0001;

        double alpha = bond.demandElasticityAlpha() != null ? bond.demandElasticityAlpha().doubleValue() : 1.5;
        double ped = -alpha * modDuration * Math.max(ytm, 0.0001);
        double pricePremiumPct = (cleanPrice.subtract(bond.faceValue(), MC).divide(bond.faceValue(), MC)).doubleValue();
        double projectedDemandShift = ped * pricePremiumPct * 100.0;

        return new PricingResult(
            bond.isin(),
            cleanPrice.setScale(SCALE, RoundingMode.HALF_EVEN),
            dirtyPrice.setScale(SCALE, RoundingMode.HALF_EVEN),
            accrued.setScale(SCALE, RoundingMode.HALF_EVEN),
            BigDecimal.valueOf(ytm).setScale(SCALE, RoundingMode.HALF_EVEN),
            BigDecimal.valueOf(modDuration).setScale(SCALE, RoundingMode.HALF_EVEN),
            BigDecimal.valueOf(convexity).setScale(SCALE, RoundingMode.HALF_EVEN),
            BigDecimal.valueOf(dv01).setScale(SCALE, RoundingMode.HALF_EVEN),
            BigDecimal.valueOf(ped).setScale(SCALE, RoundingMode.HALF_EVEN),
            BigDecimal.valueOf(projectedDemandShift).setScale(4, RoundingMode.HALF_EVEN),
            futureFlows
        );
    }

    private double solveYtm(List<CashFlow> flows, LocalDate settle, double targetDirty, int freq, DayCountConvention dc) {
        if (flows.isEmpty() || targetDirty <= 0.0) return 0.0;
        int f = Math.max(freq, 1);
        double y = 0.05;
        for (int iter = 0; iter < 100; iter++) {
            double pv = 0.0;
            double dpv = 0.0;
            for (CashFlow cf : flows) {
                double t = DayCountCalculator.yearFraction(settle, cf.paymentDate(), dc);
                double c = cf.totalAmount().doubleValue();
                double base = 1.0 + y / f;
                double exp = -f * t;
                double df = Math.pow(base, exp);
                pv += c * df;
                dpv += c * exp * Math.pow(base, exp - 1.0) * (1.0 / f);
            }
            double diff = pv - targetDirty;
            if (Math.abs(diff) < 1e-12) break;
            y = Math.max(-0.99, y - diff / dpv);
        }
        return y;
    }

    private double[] computeDurationAndConvexity(List<CashFlow> flows, LocalDate settle, double dirty, double ytm, int freq, DayCountConvention dc) {
        if (dirty <= 0.0) return new double[]{0.0, 0.0};
        int f = Math.max(freq, 1);
        double macDurNum = 0.0;
        double convNum = 0.0;
        double base = 1.0 + ytm / f;

        for (CashFlow cf : flows) {
            double t = DayCountCalculator.yearFraction(settle, cf.paymentDate(), dc);
            double c = cf.totalAmount().doubleValue();
            double pv = c * Math.pow(base, -f * t);
            macDurNum += t * pv;
            convNum += pv * t * (t + 1.0 / f);
        }
        double macDur = macDurNum / dirty;
        double modDur = macDur / base;
        double convexity = convNum / (dirty * base * base);
        return new double[]{modDur, convexity};
    }
}
