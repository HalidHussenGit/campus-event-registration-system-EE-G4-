package com.sit.campusevents;

import com.sit.campusevents.models.Registration;
import com.sit.campusevents.models.RegistrationStatus;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RegistrationModelTest {

    @Test
    void statusHelpersAndNullGuardWork() {
        assertTrue(RegistrationStatus.CONFIRMED.consumesCapacity());
        assertFalse(RegistrationStatus.WAITLISTED.consumesCapacity());
        assertFalse(RegistrationStatus.CANCELLED.isActive());

        Registration reg = new Registration(
                1L, 1L, 10L, 2L, RegistrationStatus.CONFIRMED,
                LocalDateTime.now(), "Aman", "aman@sit.edu", null, "SIT-10-ABCD"
        );
        assertTrue(reg.isActive());
        assertTrue(reg.isConfirmed());
        assertFalse(reg.isWaitlisted());

        assertThrows(IllegalArgumentException.class, () -> reg.setRegistrationStatus(null));

        reg.setRegistrationStatus(RegistrationStatus.WAITLISTED);
        assertTrue(reg.isActive());
        assertTrue(reg.isWaitlisted());

        reg.setRegistrationStatus(RegistrationStatus.CANCELLED);
        assertFalse(reg.isActive());
    }
}
