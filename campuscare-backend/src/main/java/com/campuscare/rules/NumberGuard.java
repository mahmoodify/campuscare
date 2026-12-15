package com.campuscare.rules;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Guards against invented numbers in AI-written text: every number in the text must also occur in the data
 * the AI was given. "225" and "225.0" count as the same number.
 */
public final class NumberGuard {
    private static final Pattern NUMBER = Pattern.compile("\\d+(?:[.,]\\d+)?");

    private NumberGuard() {}

    public static Set<String> numbersIn(String text) {
        Set<String> found = new HashSet<>();
        if (text == null) return found;
        Matcher m = NUMBER.matcher(text);
        while (m.find()) found.add(normalize(m.group()));
        return found;
    }

    /** true when the text contains no number that is missing from the allowed set. */
    public static boolean onlyKnownNumbers(String text, Set<String> allowed) {
        return allowed.containsAll(numbersIn(text));
    }

    private static String normalize(String number) {
        BigDecimal value = new BigDecimal(number.replace(',', '.'));
        return value.signum() == 0 ? "0" : value.stripTrailingZeros().toPlainString();
    }
}
