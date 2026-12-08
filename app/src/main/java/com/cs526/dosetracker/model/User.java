package com.cs526.dosetracker.model;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * The person using the app. Maps to the "users" table (database version 2).
 * The 4-digit PIN is never stored: only SHA-256(salt + PIN) and the random salt.
 */
public class User {

    private long id = -1;
    private String fullName;
    private String pinHash;
    private String pinSalt;
    private boolean requirePin = true;
    private String createdAt;

    public User() {
    }

    /** Creates a new user with a freshly salted PIN hash. */
    public static User create(String fullName, String pin, String createdAt) {
        User user = new User();
        user.fullName = fullName;
        user.createdAt = createdAt;
        user.setPin(pin);
        return user;
    }

    /** Replaces the PIN (new salt each time). */
    public void setPin(String pin) {
        pinSalt = newSalt();
        pinHash = hashPin(pin, pinSalt);
    }

    /** True if {@code pin} matches. Uses a constant-time comparison. */
    public boolean checkPin(String pin) {
        if (pin == null || pinHash == null || pinSalt == null) {
            return false;
        }
        byte[] expected = pinHash.getBytes(StandardCharsets.UTF_8);
        byte[] actual = hashPin(pin, pinSalt).getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(expected, actual);
    }

    public static boolean isValidPin(String pin) {
        return pin != null && pin.matches("[0-9]{4}");
    }

    static String hashPin(String pin, String salt) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest((salt + ":" + pin).getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    private static String newSalt() {
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        return Base64.getEncoder().encodeToString(salt);
    }

    /** First name only, for greetings ("Good evening, Albatool"). */
    public String getFirstName() {
        if (fullName == null) {
            return "";
        }
        String trimmed = fullName.trim();
        int space = trimmed.indexOf(' ');
        return space > 0 ? trimmed.substring(0, space) : trimmed;
    }

    // ------------------------------------------------------------------ getters / setters

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getPinHash() {
        return pinHash;
    }

    public void setPinHash(String pinHash) {
        this.pinHash = pinHash;
    }

    public String getPinSalt() {
        return pinSalt;
    }

    public void setPinSalt(String pinSalt) {
        this.pinSalt = pinSalt;
    }

    public boolean isRequirePin() {
        return requirePin;
    }

    public void setRequirePin(boolean requirePin) {
        this.requirePin = requirePin;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(String createdAt) {
        this.createdAt = createdAt;
    }
}
