package com.sit.campusevents;

import com.sit.campusevents.utils.PasswordUtil;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PasswordUtilTest {

    @Test
    void hashAndVerifyRoundTripSucceeds() {
        String hash = PasswordUtil.hashPassword("Secret123!".toCharArray());
        assertTrue(PasswordUtil.verifyPassword("Secret123!".toCharArray(), hash));
        assertFalse(PasswordUtil.verifyPassword("WrongPass".toCharArray(), hash));
    }

    @Test
    void verifyHandlesNullAndMalformedHashesGracefully() {
        assertFalse(PasswordUtil.verifyPassword(null, "PBKDF2$210000$abc$def"));
        assertFalse(PasswordUtil.verifyPassword("pass".toCharArray(), null));
        assertFalse(PasswordUtil.verifyPassword("pass".toCharArray(), "not-a-valid-hash"));
        assertFalse(PasswordUtil.verifyPassword("pass".toCharArray(), "PBKDF2$0$abc$def"));
    }

    @Test
    void hashRejectsNullOrEmptyPassword() {
        assertThrows(IllegalArgumentException.class, () -> PasswordUtil.hashPassword(null));
        assertThrows(IllegalArgumentException.class, () -> PasswordUtil.hashPassword(new char[0]));
    }
}
