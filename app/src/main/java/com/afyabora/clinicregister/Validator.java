package com.afyabora.clinicregister;

import java.util.regex.Pattern;

/** All validation rules from the data requirements table. Each method returns an error message or null if valid. */
public final class Validator {
    private static final Pattern ID = Pattern.compile("^P\\d{4}$");
    private static final Pattern PHONE = Pattern.compile("^(07|01)\\d{8}$");

    private Validator() { }

    public static String patientId(String s) {
        return ID.matcher(s).matches() ? null : "Use P followed by 4 digits, e.g. P0001";
    }
    public static String fullName(String s) {
        return (s.trim().length() >= 3) ? null : "Name is required (at least 3 characters)";
    }
    public static String age(String s) {
        if (s.trim().isEmpty()) return "Age is required";
        try {
            int a = Integer.parseInt(s.trim());
            return (a >= 0 && a <= 120) ? null : "Age must be between 0 and 120";
        } catch (NumberFormatException e) {
            return "Age must be a whole number";
        }
    }
    public static String phone(String s) {
        return PHONE.matcher(s).matches() ? null : "Phone must be 10 digits starting with 07 or 01";
    }
}

