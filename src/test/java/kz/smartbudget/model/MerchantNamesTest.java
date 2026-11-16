package kz.smartbudget.model;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class MerchantNamesTest {

    @Test
    void titleCasesSingleCaseNamesAndCollapsesSpaces() {
        assertEquals("Dodo Pizza", MerchantNames.normalize("  DODO   PIZZA "));
        assertEquals("Dodo Pizza", MerchantNames.normalize("dodo pizza"));
    }

    @Test
    void keepsMixedCase() {
        assertEquals("Apple iCloud", MerchantNames.normalize("Apple iCloud"));
    }

    @Test
    void keyIgnoresCaseAndSpacing() {
        assertEquals(MerchantNames.keyOf("INDRIVE"), MerchantNames.keyOf(" inDrive"));
    }
}
