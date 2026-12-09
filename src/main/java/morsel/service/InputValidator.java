package morsel.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.regex.Pattern;

/**
 * Shared input validation and normalization rules for prices, quantities, and passwords.
 */
public final class InputValidator {

    public static final BigDecimal MIN_PRICE = new BigDecimal("0.01");
    public static final BigDecimal MAX_PRICE = new BigDecimal("999999.99");
    public static final int MAX_PRICE_SCALE = 2;

    public static final int MIN_QUANTITY = 1;
    public static final int MAX_QUANTITY = 99;

    private static final Pattern PRICE_PATTERN = Pattern.compile("^(?:[0-9]+(?:\\.[0-9]{1,2})?|\\.[0-9]{1,2})$");
    private static final Pattern QUANTITY_PATTERN = Pattern.compile("^[0-9]+$");

    private InputValidator() {
    }

    /**
     * Parses and validates a raw price string using strict ASCII decimal syntax,
     * bounds [0.01, 999999.99], and scale 2.
     */
    public static BigDecimal parseAndValidatePrice(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException(
                    "Menu item price must be a valid decimal between $0.01 and $999,999.99 (up to 2 decimal places).");
        }
        String trimmed = raw.trim();
        if (!PRICE_PATTERN.matcher(trimmed).matches()) {
            throw new IllegalArgumentException(
                    "Menu item price must be a valid ASCII decimal between $0.01 and $999,999.99 (up to 2 decimal places).");
        }
        BigDecimal bd;
        try {
            bd = new BigDecimal(trimmed);
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException(
                    "Menu item price must be a valid ASCII decimal between $0.01 and $999,999.99 (up to 2 decimal places).");
        }
        if (bd.compareTo(MIN_PRICE) < 0 || bd.compareTo(MAX_PRICE) > 0) {
            throw new IllegalArgumentException("Menu item price must be between $0.01 and $999,999.99.");
        }
        return bd.setScale(MAX_PRICE_SCALE, RoundingMode.UNNECESSARY);
    }

    /**
     * Validates a double price for finiteness, bounds [0.01, 999999.99], and at most 2 decimal places.
     */
    public static void validatePrice(double price) {
        if (!Double.isFinite(price)) {
            throw new IllegalArgumentException("Menu item price must be a finite number between $0.01 and $999,999.99.");
        }
        BigDecimal bd = BigDecimal.valueOf(price);
        if (bd.compareTo(MIN_PRICE) < 0 || bd.compareTo(MAX_PRICE) > 0) {
            throw new IllegalArgumentException("Menu item price must be between $0.01 and $999,999.99.");
        }
        if (bd.stripTrailingZeros().scale() > MAX_PRICE_SCALE) {
            throw new IllegalArgumentException("Menu item price may have at most 2 decimal places.");
        }
    }

    /**
     * Parses and validates an order quantity string using strict ASCII digits only in [1, 99].
     */
    public static int parseAndValidateQuantity(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException(
                    "Quantity must be a whole number between 1 and 99 (ASCII digits only).");
        }
        String trimmed = raw.trim();
        if (!QUANTITY_PATTERN.matcher(trimmed).matches()) {
            throw new IllegalArgumentException(
                    "Quantity must be a whole number between 1 and 99 (ASCII digits only).");
        }
        int qty;
        try {
            qty = Integer.parseInt(trimmed);
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException(
                    "Quantity must be a whole number between 1 and 99 (ASCII digits only).");
        }
        if (qty < MIN_QUANTITY || qty > MAX_QUANTITY) {
            throw new IllegalArgumentException(
                    "Quantity must be a whole number between 1 and 99 (ASCII digits only).");
        }
        return qty;
    }

    /**
     * Returns true iff password is non-null, non-empty, and every character is ASCII printable (0x20..0x7E).
     */
    public static boolean isAsciiPrintablePassword(String password) {
        if (password == null || password.isEmpty()) {
            return false;
        }
        for (int i = 0; i < password.length(); i++) {
            char ch = password.charAt(i);
            if (ch < 0x20 || ch > 0x7E) {
                return false;
            }
        }
        return true;
    }

    /**
     * Returns true iff password is non-null, non-empty, and every character is ASCII printable (0x20..0x7E).
     */
    public static boolean isAsciiPrintablePassword(char[] password) {
        if (password == null || password.length == 0) {
            return false;
        }
        for (char ch : password) {
            if (ch < 0x20 || ch > 0x7E) {
                return false;
            }
        }
        return true;
    }

    /**
     * Validates a password for registration or password change: non-null, non-empty, non-blank,
     * and containing only standard ASCII keyboard-printable characters (0x20..0x7E).
     */
    public static void validateAsciiPassword(String password) {
        if (password == null || password.isEmpty()) {
            throw new IllegalArgumentException("Password cannot be empty.");
        }
        if (password.isBlank()) {
            throw new IllegalArgumentException("Password cannot be blank or whitespace only.");
        }
        if (!isAsciiPrintablePassword(password)) {
            throw new IllegalArgumentException(
                    "Password may only contain standard ASCII keyboard-printable characters.");
        }
    }
}
