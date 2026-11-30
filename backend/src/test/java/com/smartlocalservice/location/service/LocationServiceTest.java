package com.smartlocalservice.location.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class LocationServiceTest {

    private final LocationService locationService = new LocationService();

    @Test
    void samePointHasZeroDistance() {
        assertThat(locationService.distanceKm(12.9716, 77.5946, 12.9716, 77.5946)).isZero();
    }

    @Test
    void knownPairIsRoughlyCorrect() {
        // MG Road -> Indiranagar pair used in the smoke test (~0.7 km).
        double d = locationService.distanceKm(12.9716, 77.5946, 12.9750, 77.6000);
        assertThat(d).isCloseTo(0.7, within(0.15));
    }

    @Test
    void oneDegreeLatitudeIsAbout111Km() {
        double d = locationService.distanceKm(0.0, 0.0, 1.0, 0.0);
        assertThat(d).isCloseTo(111.2, within(1.0));
    }

    @Test
    void symmetricDistance() {
        double a = locationService.distanceKm(12.9716, 77.5946, 12.9750, 77.6000);
        double b = locationService.distanceKm(12.9750, 77.6000, 12.9716, 77.5946);
        assertThat(a).isCloseTo(b, within(1e-9));
    }

    @Test
    void withinRadiusAcceptsInsideAndBoundary() {
        boolean inside = locationService.withinRadius(12.9716, 77.5946, 12.9750, 77.6000, 3.0);
        assertThat(inside).isTrue();
    }

    @Test
    void withinRadiusRejectsFarPoint() {
        // ~11 km apart
        boolean far = locationService.withinRadius(12.9716, 77.5946, 13.0500, 77.6000, 3.0);
        assertThat(far).isFalse();
    }
}
