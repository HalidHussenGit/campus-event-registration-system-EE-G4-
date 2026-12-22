package com.sit.campusevents;

import com.sit.campusevents.models.Guest;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GuestModelTest {

    @Test
    void enforcesGuestInvitationAndAttendanceInvariants() {
        assertThrows(IllegalArgumentException.class,
                () -> new Guest(0L, "Guest", null, null, null, Guest.GuestType.OTHER));
        assertThrows(IllegalArgumentException.class,
                () -> new Guest(1L, " ", null, null, null, Guest.GuestType.OTHER));

        Guest guest = new Guest(1L, "Dr. Hana", "hana@sit.edu", "0911", "SIT", Guest.GuestType.SPEAKER);
        assertFalse(guest.canMarkPresent());
        assertThrows(IllegalStateException.class, guest::markAttendance);

        guest.confirmInvitation();
        assertTrue(guest.canMarkPresent());
        guest.markAttendance();
        assertTrue(guest.hasAttended());
        assertThrows(IllegalStateException.class, guest::declineInvitation);

        Guest declined = new Guest(1L, "Mr. Bekele", null, null, null, Guest.GuestType.VIP);
        declined.declineInvitation();
        assertThrows(IllegalStateException.class, declined::confirmInvitation);
    }
}
