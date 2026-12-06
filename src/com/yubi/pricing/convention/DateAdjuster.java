package com.yubi.pricing.convention;

import com.yubi.pricing.model.BusinessDayConvention;
import java.time.DayOfWeek;
import java.time.LocalDate;

public final class DateAdjuster {
    private DateAdjuster() {}

    public static boolean isBusinessDay(LocalDate date) {
        DayOfWeek dow = date.getDayOfWeek();
        return dow != DayOfWeek.SATURDAY && dow != DayOfWeek.SUNDAY;
    }

    public static LocalDate adjust(LocalDate date, BusinessDayConvention convention) {
        if (convention == BusinessDayConvention.UNADJUSTED || isBusinessDay(date)) {
            return date;
        }
        LocalDate next = date;
        while (!isBusinessDay(next)) {
            next = next.plusDays(1);
        }
        if (convention == BusinessDayConvention.MODIFIED_FOLLOWING && next.getMonthValue() != date.getMonthValue()) {
            LocalDate prev = date;
            while (!isBusinessDay(prev)) {
                prev = prev.minusDays(1);
            }
            return prev;
        }
        return next;
    }
}
