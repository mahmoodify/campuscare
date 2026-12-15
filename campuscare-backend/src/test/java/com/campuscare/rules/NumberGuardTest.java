package com.campuscare.rules;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Set;
import org.junit.jupiter.api.Test;

class NumberGuardTest {

    @Test
    void findsIntegersAndDecimals() {
        assertEquals(Set.of("12", "3.5", "0"), NumberGuard.numbersIn("12 reports, 3.5 hours, 0 open"));
    }

    @Test
    void sameValueInDifferentWritingIsTheSameNumber() {
        assertEquals(Set.of("3"), NumberGuard.numbersIn("3.0"));
        assertEquals(Set.of("2.5"), NumberGuard.numbersIn("2,50"));
        assertEquals(Set.of("0"), NumberGuard.numbersIn("0.0"));
    }

    @Test
    void textWithoutNumbersIsAlwaysFine() {
        assertTrue(NumberGuard.onlyKnownNumbers("Nothing to see here.", Set.of()));
        assertTrue(NumberGuard.numbersIn(null).isEmpty());
    }

    @Test
    void anUnknownNumberIsDetected() {
        assertTrue(NumberGuard.onlyKnownNumbers("5 reports, 2 open", Set.of("5", "2", "9")));
        assertFalse(NumberGuard.onlyKnownNumbers("6 reports", Set.of("5")));
        assertFalse(NumberGuard.onlyKnownNumbers("up 37 percent", Set.of("37.5")));
    }
}
