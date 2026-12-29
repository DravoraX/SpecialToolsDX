package com.dravorax.specialtoolsdx;

import java.time.Duration;
import java.util.Locale;
import java.util.regex.Matcher;

final class Lifetime {
    private static final java.util.regex.Pattern INPUT =
            java.util.regex.Pattern.compile("([1-9][0-9]{0,5})([smhd])");

    static long parse(String text) {
        String value = text.toLowerCase(Locale.ROOT);
        if (value.equals("permanent")) return 0L;
        Matcher match = INPUT.matcher(value);
        if (match.matches()) {
            int count = Integer.parseInt(match.group(1));
            Duration duration = switch (match.group(2)) {
                case "s" -> Duration.ofSeconds(count);
                case "m" -> Duration.ofMinutes(count);
                case "h" -> Duration.ofHours(count);
                default -> Duration.ofDays(count);
            };
            if (duration.compareTo(Duration.ofDays(365)) <= 0) return duration.toMillis();
        }
        throw new IllegalArgumentException("Use permanent or a duration such as 30m, 12h or 7d (maximum 365d).");
    }

    static boolean active(long until, long now) {
        return until == 0 || now < until;
    }
}
