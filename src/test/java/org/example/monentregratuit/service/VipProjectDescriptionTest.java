package org.example.monentregratuit.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class VipProjectDescriptionTest {

    @Test
    void nullAndBlankAreStoredAsNull() {
        assertNull(ReservationService.normalizeVipProjectDescription(null));
        assertNull(ReservationService.normalizeVipProjectDescription(""));
        assertNull(ReservationService.normalizeVipProjectDescription("   \n "));
    }

    @Test
    void textIsTrimmed() {
        assertEquals("Isolation des combles", ReservationService.normalizeVipProjectDescription("  Isolation des combles \n"));
    }

    @Test
    void maxLengthIsAcceptedAndLongerIsRejected() {
        String max = "a".repeat(ReservationService.VIP_PROJECT_DESCRIPTION_MAX_LENGTH);
        assertEquals(max, ReservationService.normalizeVipProjectDescription(max));
        assertThrows(IllegalArgumentException.class,
                () -> ReservationService.normalizeVipProjectDescription(max + "a"));
    }
}
