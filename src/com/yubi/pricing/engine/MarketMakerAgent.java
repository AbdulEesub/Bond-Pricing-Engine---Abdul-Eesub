package com.yubi.pricing.engine;

import com.yubi.pricing.model.PricingResult;
import java.math.BigDecimal;
import java.math.RoundingMode;

public final class MarketMakerAgent {
    public record Quote(BigDecimal bidPrice, BigDecimal askPrice, BigDecimal spreadBps) {}

    public Quote quoteTwoWay(PricingResult fairValue, double inventoryRatio, double marketVolatility) {
        double mid = fairValue.cleanPrice().doubleValue();
        double elasticityFactor = Math.max(0.5, Math.abs(fairValue.priceElasticityOfDemand().doubleValue()));
        double baseHalfSpread = (0.0010 * mid) / elasticityFactor;
        double volAdjustment = marketVolatility * fairValue.dv01().doubleValue() * 5.0;
        double halfSpread = baseHalfSpread + volAdjustment;

        double skew = -inventoryRatio * halfSpread * 0.75;
        double bid = mid - halfSpread + skew;
        double ask = mid + halfSpread + skew;
        double spreadBps = ((ask - bid) / mid) * 10000.0;

        return new Quote(
            BigDecimal.valueOf(bid).setScale(4, RoundingMode.HALF_EVEN),
            BigDecimal.valueOf(ask).setScale(4, RoundingMode.HALF_EVEN),
            BigDecimal.valueOf(spreadBps).setScale(2, RoundingMode.HALF_EVEN)
        );
    }
}
