package io.github.snipperxx.periodclaims;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.Test;

class SkyTest {

    @Test
    void oneArcsecondInDeclination() {
        assertThat(Sky.separationArcsec(250, 40, 250, 40 + 1 / 3600.0)).isCloseTo(1, within(1e-6));
    }

    @Test
    void rightAscensionShrinksWithDeclinationAndWrapsAtZero() {
        assertThat(Sky.separationArcsec(359.9995, 60, 0.0005, 60)).isCloseTo(1.8, within(1e-6));
    }
}
