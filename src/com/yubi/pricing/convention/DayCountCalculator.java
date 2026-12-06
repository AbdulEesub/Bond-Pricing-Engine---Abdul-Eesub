package com.yubi.pricing.convention;

import com.yubi.pricing.model.DayCountConvention;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

public final class DayCountCalculator {
    private DayCountCalculator() {}

    public static double yearFraction(LocalDate start, LocalDate end, DayCountConvention convention) {
        if (!end.isAfter(start)) return 0.0;
        return switch (convention) {
            case ACT_360 -> ChronoUnit.DAYS.between(start, end) / 360.0;
            case ACT_365F -> ChronoUnit.DAYS.between(start, end) / 365.0;
            case THIRTY_360_ISDA -> calc30360Isda(start, end);
            case ACT_ACT_ISDA -> calcActActIsda(start, end);
        };
    }

    private static double calc30360Isda(LocalDate start, LocalDate end) {
        int d1 = Math.min(start.getDayOfMonth(), 30);
        int d2 = (d1 == 30) ? Math.min(end.getDayOfMonth(), 30) : end.getDayOfMonth();
        int m1 = start.getMonthValue(), m2 = end.getMonthValue();
        int y1 = start.getYear(), y2 = end.getYear();
        return (360.0 * (y2 - y1) + 30.0 * (m2 - m1) + (d2 - d1)) / 360.0;
    }

    private static double calcActActIsda(LocalDate start, LocalDate end) {
        if (start.getYear() == end.getYear()) {
            return (double) ChronoUnit.DAYS.between(start, end) / start.lengthOfYear();
        }
        LocalDate endOfStartYear = LocalDate.of(start.getYear() + 1, 1, 1);
        LocalDate startOfEndYear = LocalDate.of(end.getYear(), 1, 1);
        double part1 = (double) ChronoUnit.DAYS.between(start, endOfStartYear) / start.lengthOfYear();
        double part2 = (double) ChronoUnit.DAYS.between(startOfEndYear, end) / end.lengthOfYear();
        int fullYears = end.getYear() - start.getYear() - 1;
        return part1 + fullYears + part2;
    }
}
