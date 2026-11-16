package kz.smartbudget.analytics;

import java.util.List;

/** Median-based statistics: a few huge purchases cannot drag the baseline the way they drag a mean. */
public final class RobustStatistics {

    private RobustStatistics() {
    }

    public static double median(List<Double> values) {
        List<Double> sorted = values.stream().sorted().toList();
        int size = sorted.size();
        return size % 2 == 1 ? sorted.get(size / 2) : (sorted.get(size / 2 - 1) + sorted.get(size / 2)) / 2;
    }

    public static double medianAbsoluteDeviation(List<Double> values, double median) {
        return median(values.stream().map(value -> Math.abs(value - median)).toList());
    }
}
