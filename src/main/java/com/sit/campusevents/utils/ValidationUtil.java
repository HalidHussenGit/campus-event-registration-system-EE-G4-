package com.sit.campusevents.utils;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Shared input validation and normalization rules used across JavaFX forms and services.
 */
public final class ValidationUtil {

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final DateTimeFormatter STRICT_TIME_FMT = DateTimeFormatter.ofPattern("H:mm");

    private ValidationUtil() {
    }

    /**
     * Unified person-name validator (Unicode letters, spaces, hyphens, straight/curly apostrophes).
     * Rejects empty values, digits (numeric-only or mixed with letters), and punctuation-only strings.
     */
    public static String validatePersonName(String raw, String fieldLabel) {
        return validateNameInternal(raw, fieldLabel, false);
    }

    /**
     * Strict person-name validator alias matching the unified service/controller rule.
     */
    public static String validateStrictPersonName(String raw, String fieldLabel) {
        return validateNameInternal(raw, fieldLabel, false);
    }

    /**
     * Guest-name validator allowing honorific dots (e.g., "Dr. Leul Wondimu") while strictly rejecting digits and symbols.
     */
    public static String validateGuestName(String raw, String fieldLabel) {
        return validateNameInternal(raw, fieldLabel, true);
    }

    private static String validateNameInternal(
            String raw,
            String fieldLabel,
            boolean allowDots
    ) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException(fieldLabel + " is required.");
        }
        String clean = raw.trim().replaceAll("\\s+", " ");
        if (clean.length() > 100) {
            throw new IllegalArgumentException(fieldLabel + " cannot exceed 100 characters.");
        }

        int letterCount = 0;
        for (int i = 0; i < clean.length(); ) {
            int cp = clean.codePointAt(i);
            boolean isLetter = Character.isLetter(cp);
            boolean isSpace = cp == ' ';
            boolean isHyphen = cp == '-';
            boolean isApostrophe = cp == '\'' || cp == '\u2019';
            boolean isDot = allowDots && cp == '.';

            if (isLetter) {
                letterCount++;
            } else if (Character.isDigit(cp)) {
                throw new IllegalArgumentException(fieldLabel + " cannot contain numbers.");
            } else if (!(isSpace || isHyphen || isApostrophe || isDot)) {
                throw new IllegalArgumentException(
                        fieldLabel + " may only contain letters, spaces, hyphens, or apostrophes."
                );
            }
            i += Character.charCount(cp);
        }

        if (letterCount == 0 || !Character.isLetter(clean.codePointAt(0))) {
            throw new IllegalArgumentException(
                    fieldLabel + " must contain valid letters and cannot be numeric or punctuation only."
            );
        }
        return clean;
    }

    /**
     * Validates an email address and returns a trimmed lowercase value (or null if optional & blank).
     */
    public static String validateEmail(String raw, String fieldLabel, boolean required) {
        if (raw == null || raw.isBlank()) {
            if (required) {
                throw new IllegalArgumentException(fieldLabel + " is required.");
            }
            return null;
        }
        String clean = raw.trim().toLowerCase(Locale.ROOT);
        if (clean.length() > 150) {
            throw new IllegalArgumentException(fieldLabel + " cannot exceed 150 characters.");
        }
        if (clean.contains("..") || !EMAIL_PATTERN.matcher(clean).matches()) {
            throw new IllegalArgumentException("Enter a valid " + fieldLabel.toLowerCase(Locale.ROOT) + " (e.g., name@example.com).");
        }
        return clean;
    }

    /**
     * Validates Ethiopian and international phone numbers, rejecting letters/invalid symbols and extreme lengths.
     * Preserves optional leading '+', strips formatting separators into normalized form (or null if optional & blank).
     */
    public static String validateAndNormalizePhone(String raw, String fieldLabel, boolean required) {
        if (raw == null || raw.isBlank()) {
            if (required) {
                throw new IllegalArgumentException(fieldLabel + " is required.");
            }
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.length() > 30) {
            throw new IllegalArgumentException(fieldLabel + " cannot exceed 30 characters.");
        }
        boolean hasLeadingPlus = trimmed.startsWith("+");
        StringBuilder digits = new StringBuilder();
        for (int i = 0; i < trimmed.length(); i++) {
            char ch = trimmed.charAt(i);
            if (i == 0 && ch == '+') {
                continue;
            }
            if (ch >= '0' && ch <= '9') {
                digits.append(ch);
            } else if (!(ch == ' ' || ch == '-' || ch == '(' || ch == ')')) {
                throw new IllegalArgumentException(
                        fieldLabel + " may only contain digits, optional leading '+', spaces, parentheses, or hyphens."
                );
            }
        }
        if (digits.length() < 7 || digits.length() > 15) {
            throw new IllegalArgumentException(
                    fieldLabel + " must contain between 7 and 15 digits (e.g., 0912345678 or +251912345678)."
            );
        }
        return (hasLeadingPlus ? "+" : "") + digits;
    }

    public static void validatePassword(String password, boolean required) {
        if (password == null || password.isBlank()) {
            if (required) {
                throw new IllegalArgumentException("Password is required.");
            }
            return;
        }
        if (password.length() < 6) {
            throw new IllegalArgumentException("Password must contain at least 6 characters.");
        }
        if (password.length() > 128) {
            throw new IllegalArgumentException("Password cannot exceed 128 characters.");
        }
    }

    public static int parsePositiveInt(String raw, String fieldLabel, int max) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException(fieldLabel + " is required.");
        }
        int parsed;
        try {
            parsed = Integer.parseInt(raw.trim());
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException(fieldLabel + " must be a whole positive number.");
        }
        if (parsed < 1) {
            throw new IllegalArgumentException(fieldLabel + " must be greater than zero.");
        }
        if (max > 0 && parsed > max) {
            throw new IllegalArgumentException(fieldLabel + " cannot exceed " + max + ".");
        }
        return parsed;
    }

    public static Integer parseOptionalPositiveInt(String raw, String fieldLabel, int max) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return parsePositiveInt(raw, fieldLabel, max);
    }

    public static BigDecimal parseNonNegativeMoney(String raw, String fieldLabel) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException(fieldLabel + " is required.");
        }
        BigDecimal value;
        try {
            value = new BigDecimal(raw.trim());
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException(fieldLabel + " must be a valid amount (e.g., 0.00 or 50.00).");
        }
        if (value.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException(fieldLabel + " cannot be negative.");
        }
        if (value.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException(fieldLabel + " supports at most 2 decimal places.");
        }
        if (value.compareTo(new BigDecimal("9999999.99")) > 0) {
            throw new IllegalArgumentException(fieldLabel + " exceeds maximum allowed amount.");
        }
        return value;
    }

    public static LocalTime parseTime(String raw, String fieldLabel) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException(fieldLabel + " is required (HH:mm).");
        }
        try {
            return LocalTime.parse(raw.trim(), STRICT_TIME_FMT);
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException(fieldLabel + " must use HH:mm format, for example 09:30.");
        }
    }

    public static String requireText(String raw, String fieldLabel, int maxLen) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException(fieldLabel + " is required.");
        }
        String clean = raw.trim();
        if (clean.length() > maxLen) {
            throw new IllegalArgumentException(fieldLabel + " cannot exceed " + maxLen + " characters.");
        }
        return clean;
    }

    public static String trimMax(String raw, int maxLen, String fieldLabel) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String clean = raw.trim();
        if (clean.length() > maxLen) {
            throw new IllegalArgumentException(fieldLabel + " cannot exceed " + maxLen + " characters.");
        }
        return clean;
    }
}
