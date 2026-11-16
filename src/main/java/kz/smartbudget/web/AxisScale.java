package kz.smartbudget.web;

import java.math.BigDecimal;

final class AxisScale {

    private AxisScale() {
    }

    /** Smallest multiple of half a power of ten that is at least {@code maximum}; 1 for non-positive input. */
    static BigDecimal niceCeiling(BigDecimal maximum) {
        if (maximum.signum() <= 0) {
            return BigDecimal.ONE;
        }
        double value = maximum.doubleValue();
        double halfMagnitude = Math.pow(10, Math.floor(Math.log10(value))) / 2;
        return BigDecimal.valueOf(Math.ceil(value / halfMagnitude) * halfMagnitude);
    }
}
