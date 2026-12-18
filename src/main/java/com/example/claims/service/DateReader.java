package com.example.claims.service;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Turns a customer's written date into a LocalDate. Accepts only full, unambiguous dates in English or Indonesian.
 * "last Tuesday", "12 December" and "05/12/2026" (5 December or May 12?) are left for a person.
 */
final class DateReader {

    private static final Pattern DAY_FIRST =
            Pattern.compile("\\b(\\d{1,2})(?:st|nd|rd|th)?\\s+(?:of\\s+)?([a-z]+)\\.?,?\\s+(\\d{4})\\b");
    private static final Pattern MONTH_FIRST =
            Pattern.compile("\\b([a-z]+)\\.?\\s+(\\d{1,2})(?:st|nd|rd|th)?,?\\s+(\\d{4})\\b");
    private static final Pattern ISO = Pattern.compile("\\b(\\d{4})-(\\d{2})-(\\d{2})\\b");
    private static final Map<String, Integer> MONTHS = months();

    private DateReader() {
    }

    static Optional<LocalDate> read(String text) {
        String s = text.toLowerCase(Locale.ROOT);
        Set<LocalDate> found = new HashSet<>();
        for (Matcher m = DAY_FIRST.matcher(s); m.find();) {
            add(found, m.group(3), MONTHS.get(m.group(2)), m.group(1));
        }
        for (Matcher m = MONTH_FIRST.matcher(s); m.find();) {
            add(found, m.group(3), MONTHS.get(m.group(1)), m.group(2));
        }
        for (Matcher m = ISO.matcher(s); m.find();) {
            add(found, m.group(1), Integer.valueOf(m.group(2)), m.group(3));
        }
        return found.size() == 1 ? Optional.of(found.iterator().next()) : Optional.empty();
    }

    private static void add(Set<LocalDate> found, String year, Integer month, String day) {
        if (month == null) {
            return;
        }
        try {
            found.add(LocalDate.of(Integer.parseInt(year), month, Integer.parseInt(day)));
        } catch (DateTimeException e) {
            // not a real date, such as 31 February
        }
    }

    private static Map<String, Integer> months() {
        String[] names = { "january januari jan", "february februari feb", "march maret mar", "april apr", "may mei",
                "june juni jun", "july juli jul", "august agustus aug agu", "september sept sep", "october oktober oct okt",
                "november nov", "december desember dec des" };
        Map<String, Integer> map = new HashMap<>();
        for (int i = 0; i < names.length; i++) {
            for (String name : names[i].split(" ")) {
                map.put(name, i + 1);
            }
        }
        return map;
    }
}
