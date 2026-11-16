package kz.smartbudget.web;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class AxisScaleTest {

    private static BigDecimal ceilingOf(String value) {
        return AxisScale.niceCeiling(new BigDecimal(value));
    }

    @Test
    void roundsUpToHalfAPowerOfTen() {
        assertEquals(0, new BigDecimal("2500000").compareTo(ceilingOf("2100000")));
        assertEquals(0, new BigDecimal("850000").compareTo(ceilingOf("820000")));
        assertEquals(0, new BigDecimal("450").compareTo(ceilingOf("431")));
    }

    @Test
    void exactRoundValueStaysAsItIs() {
        assertEquals(0, new BigDecimal("2000000").compareTo(ceilingOf("2000000")));
    }

    @Test
    void nonPositiveInputGivesOne() {
        assertEquals(BigDecimal.ONE, ceilingOf("0"));
    }
}
