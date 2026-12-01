package com.deep.studenthousing.util;

import java.util.Locale;
import java.util.regex.Pattern;

/** Shared input rules for emails and phone numbers, so every sign-up/edit path behaves the same. */
public final class InputRules {

    private static final Pattern EMAIL =
            Pattern.compile("^[A-Za-z0-9._%+'-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    // Optional leading +, then digits, spaces, dashes and brackets. 7-20 characters in total.
    private static final Pattern PHONE = Pattern.compile("^\\+?[0-9][0-9 ()-]{6,18}$");

    private InputRules() {}

    /** Trim + lower-case, so "Deep@Mail.com" and "deep@mail.com" are the same account. */
    public static String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    public static boolean isValidEmail(String email) {
        return email != null && email.length() <= 254 && EMAIL.matcher(email).matches();
    }

    public static boolean isValidPhone(String phone) {
        return phone != null && PHONE.matcher(phone).matches();
    }
}
