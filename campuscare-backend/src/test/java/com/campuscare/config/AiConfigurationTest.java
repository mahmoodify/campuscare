package com.campuscare.config;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class AiConfigurationTest {

    @Test
    void temperatureIsANumberOrOmitted() {
        assertEquals(0.0, AiConfiguration.parseTemperature("0"), 0.0001);
        assertEquals(0.2, AiConfiguration.parseTemperature(" 0.2 "), 0.0001);
        assertNull(AiConfiguration.parseTemperature(""));
        assertNull(AiConfiguration.parseTemperature(null));
        assertNull(AiConfiguration.parseTemperature("omit"));
        assertNull(AiConfiguration.parseTemperature("NONE"));
    }

    @Test
    void aTemperatureThatIsNotANumberStopsTheStart() {
        IllegalStateException e = assertThrows(IllegalStateException.class, () -> AiConfiguration.parseTemperature("warm"));
        assertTrue(e.getMessage().contains("OPENAI_TEMPERATURE"));
    }
}
