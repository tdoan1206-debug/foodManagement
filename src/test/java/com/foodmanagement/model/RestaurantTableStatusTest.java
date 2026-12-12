package com.foodmanagement.model;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RestaurantTableStatusTest {
    @Test
    void derivesAvailableAndOccupiedOnlyForActiveTables() {
        RestaurantTable available = table(true, false);
        RestaurantTable occupied = table(true, true);

        assertEquals(RestaurantTableStatus.AVAILABLE, available.serviceStatus());
        assertEquals(RestaurantTableStatus.OCCUPIED, occupied.serviceStatus());
        assertFalse(available.hasInactiveOpenOrder());
        assertFalse(occupied.hasInactiveOpenOrder());
    }

    @Test
    void inactiveOpenOrderRemainsVisibleAsAnInconsistency() {
        RestaurantTable inactive = table(false, false);
        RestaurantTable inconsistent = table(false, true);

        assertEquals(RestaurantTableStatus.INACTIVE, inactive.serviceStatus());
        assertEquals(RestaurantTableStatus.INACTIVE, inconsistent.serviceStatus());
        assertTrue(inconsistent.occupied(), "The raw OPEN-order fact must not be hidden by inactive status.");
        assertTrue(inconsistent.hasInactiveOpenOrder());
        assertFalse(inactive.hasInactiveOpenOrder());
    }

    private static RestaurantTable table(boolean active, boolean occupied) {
        return new RestaurantTable(1, "Bàn kiểm thử", 4, null, active, occupied, LocalDateTime.MIN);
    }
}
