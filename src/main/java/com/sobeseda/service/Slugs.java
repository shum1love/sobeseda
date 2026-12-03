package com.sobeseda.service;

import java.util.Locale;
import java.util.Set;

final class Slugs {

    private static final int MAX_LENGTH = 60;

    private Slugs() {
    }

    static String of(String source) {
        String lower = source == null ? "" : source.toLowerCase(Locale.ROOT).trim();
        StringBuilder builder = new StringBuilder();
        boolean pendingDash = false;
        for (int index = 0; index < lower.length(); index++) {
            char symbol = lower.charAt(index);
            if (Character.isLetterOrDigit(symbol)) {
                if (pendingDash && builder.length() > 0) {
                    builder.append('-');
                }
                pendingDash = false;
                builder.append(symbol);
            } else {
                pendingDash = true;
            }
            if (builder.length() >= MAX_LENGTH) {
                break;
            }
        }
        String trimmed = builder.toString();
        while (trimmed.endsWith("-")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        return trimmed.isBlank() ? "q-" + Integer.toHexString(lower.hashCode()) : trimmed;
    }

    static String unique(String slug, Set<String> used) {
        if (!used.contains(slug)) {
            return slug;
        }
        int index = 2;
        while (used.contains(slug + "-" + index)) {
            index++;
        }
        return slug + "-" + index;
    }
}
