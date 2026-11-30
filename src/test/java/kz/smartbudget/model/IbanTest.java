package kz.smartbudget.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class IbanTest {

    private static final String REGISTRY_EXAMPLE = "KZ86125KZT5004100100";

    @Test
    void acceptsRegistryExampleAndIgnoresSpaces() {
        assertEquals(REGISTRY_EXAMPLE, new Iban("KZ86 125K ZT50 0410 0100").value());
    }

    @Test
    void masksMiddleDigitsInToString() {
        assertEquals("KZ86****0100", new Iban(REGISTRY_EXAMPLE).toString());
    }

    @Test
    void fingerprintIsTheSha256PrefixOfTheNormalisedNumber() {
        assertEquals("0efbdcc590c7", new Iban("KZ86 125K ZT50 0410 0100").fingerprint());
    }

    @Test
    void rejectsWrongCheckDigits() {
        assertThrows(IllegalArgumentException.class, () -> new Iban("KZ87125KZT5004100100"));
    }

    @Test
    void rejectsForeignCountryAndWrongLength() {
        assertThrows(IllegalArgumentException.class, () -> new Iban("DE89370400440532013000"));
        assertThrows(IllegalArgumentException.class, () -> new Iban("KZ86125KZT50041001"));
    }

    @Test
    void buildsRegistryExampleFromBban() {
        assertEquals(REGISTRY_EXAMPLE, Iban.fromBban("125KZT5004100100").value());
    }
}
