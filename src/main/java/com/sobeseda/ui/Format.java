package com.sobeseda.ui;

import com.sobeseda.util.Percent;

import java.util.regex.Pattern;

public final class Format {

    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    private Format() {
    }

    public static String plural(int count, String one, String few, String many) {
        int mod100 = Math.abs(count) % 100;
        int mod10 = mod100 % 10;
        if (mod100 >= 11 && mod100 <= 14) {
            return count + " " + many;
        }
        if (mod10 == 1) {
            return count + " " + one;
        }
        if (mod10 >= 2 && mod10 <= 4) {
            return count + " " + few;
        }
        return count + " " + many;
    }

    public static String questions(int count) {
        return plural(count, "вопрос", "вопроса", "вопросов");
    }

    public static String topics(int count) {
        return plural(count, "тема", "темы", "тем");
    }

    public static String interviews(int count) {
        return plural(count, "собеседование", "собеседования", "собеседований");
    }

    public static String percent(int value) {
        return value + "%";
    }

    public static String percent(int pass, int rated) {
        return rated == 0 ? "—" : percent(Percent.of(pass, rated));
    }

    public static String truncate(String value, int limit) {
        if (value == null) {
            return "";
        }
        String clean = WHITESPACE.matcher(value).replaceAll(" ").trim();
        return clean.length() <= limit ? clean : clean.substring(0, Math.max(0, limit - 1)) + "…";
    }
}
