package io.github.wxxsfxyzm.tetherncm;

import java.util.Arrays;

final class UsbRequest {
    private static final String NCM = "ncm\\d";
    private int generation;
    private boolean pending;

    // Settings dispatches preference events and its USB callbacks on the UI thread.
    int begin() {
        if (pending) return 0;
        pending = true;
        return ++generation;
    }

    boolean pending() { return pending; }

    boolean finish() {
        boolean previous = pending;
        pending = false;
        return previous;
    }

    boolean expire(int ticket) {
        return generation == ticket && finish();
    }

    static boolean hasNcm(String[] interfaces) {
        if (interfaces == null) return false;
        for (String name : interfaces) {
            if (name != null && name.matches(NCM)) return true;
        }
        return false;
    }

    static String[] includeNcm(String[] rules) {
        if (rules == null) return new String[]{NCM};
        for (String rule : rules) if (NCM.equals(rule)) return rules;
        String[] extended = Arrays.copyOf(rules, rules.length + 1);
        extended[rules.length] = NCM;
        return extended;
    }
}
