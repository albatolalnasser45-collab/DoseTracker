package com.cs526.dosetracker;

import com.cs526.dosetracker.model.User;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

/** Local unit tests for sign-in: PIN rules and salted hashing. */
public class UserTest {

    @Test
    public void correctPinIsAccepted_wrongPinRejected() {
        User user = User.create("Albatool Alnasser", "4821", "2026-11-18T20:00");
        assertTrue(user.checkPin("4821"));
        assertFalse(user.checkPin("4822"));
        assertFalse(user.checkPin(""));
        assertFalse(user.checkPin(null));
    }

    @Test
    public void pinIsNeverStoredInPlainText() {
        User user = User.create("Zahra", "1234", "2026-11-18T20:00");
        assertFalse(user.getPinHash().contains("1234"));
        assertNotEquals("1234", user.getPinHash());
    }

    @Test
    public void samePinGetsDifferentHashForDifferentUsers() {
        User a = User.create("A", "1111", "x");
        User b = User.create("B", "1111", "x");
        assertNotEquals(a.getPinSalt(), b.getPinSalt());
        assertNotEquals(a.getPinHash(), b.getPinHash());
    }

    @Test
    public void changingPinReplacesOldOne() {
        User user = User.create("Batool", "1111", "x");
        user.setPin("2222");
        assertTrue(user.checkPin("2222"));
        assertFalse(user.checkPin("1111"));
    }

    @Test
    public void onlyFourDigitPinsAreValid() {
        assertTrue(User.isValidPin("0000"));
        assertTrue(User.isValidPin("9876"));
        assertFalse(User.isValidPin("123"));
        assertFalse(User.isValidPin("12345"));
        assertFalse(User.isValidPin("12a4"));
        assertFalse(User.isValidPin(null));
    }

    @Test
    public void firstNameIsUsedInGreetings() {
        assertEquals("Albatool", User.create("Albatool Fayez Alnasser", "1234", "x").getFirstName());
        assertEquals("Zainab", User.create("  Zainab  ", "1234", "x").getFirstName());
        assertEquals("فاطمة", User.create("فاطمة محمد", "1234", "x").getFirstName());
    }
}
