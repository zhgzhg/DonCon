package com.github.zhgzhg.doncon.update;

import java.util.Arrays;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A version such as 1.2.3 or 1.2.3-SNAPSHOT. The one with a suffix comes before the one without.
 */
final class Version implements Comparable<Version> {
    private static final Pattern FORMAT = Pattern.compile("v?(\\d{1,9})(?:\\.(\\d{1,9}))?(?:\\.(\\d{1,9}))?(?:-([0-9A-Za-z.-]+))?");

    private final int[] numbers = new int[3];
    private final String suffix;

    private Version(final Matcher matcher) {
        for (int i = 0; i < this.numbers.length; ++i) {
            String number = matcher.group(i + 1);
            this.numbers[i] = number != null ? Integer.parseInt(number) : 0;
        }
        this.suffix = matcher.group(4);
    }

    /**
     * @return null if that's not a version
     */
    static Version parse(final String text) {
        Matcher matcher = FORMAT.matcher(text != null ? text.trim() : "");
        return matcher.matches() ? new Version(matcher) : null;
    }

    /**
     * @return whether both are versions, and the first one is newer
     */
    static boolean isNewer(final String version, final String other) {
        Version first = parse(version);
        Version second = parse(other);
        return first != null && second != null && first.compareTo(second) > 0;
    }

    @Override
    public int compareTo(final Version other) {
        for (int i = 0; i < this.numbers.length; ++i) {
            int result = Integer.compare(this.numbers[i], other.numbers[i]);
            if (result != 0) return result;
        }
        if (this.suffix == null || other.suffix == null) {
            return Boolean.compare(this.suffix == null, other.suffix == null);
        }
        return this.suffix.compareTo(other.suffix);
    }

    @Override
    public boolean equals(final Object other) {
        return other instanceof Version && compareTo((Version) other) == 0;
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(this.numbers) * 31 + Objects.hashCode(this.suffix);
    }
}
