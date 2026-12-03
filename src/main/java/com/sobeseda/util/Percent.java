package com.sobeseda.util;

public final class Percent {

    private Percent() {
    }

    public static int of(int part, int total) {
        return total <= 0 ? 0 : (int) Math.round(part * 100.0 / total);
    }
}
