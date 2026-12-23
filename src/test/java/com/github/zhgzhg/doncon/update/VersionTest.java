package com.github.zhgzhg.doncon.update;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class VersionTest {
    @Test
    void ordersVersions() {
        String[] ascending = { "0.1.0-SNAPSHOT", "0.1.0", "0.1.1-beta", "0.1.1-rc", "0.1.1", "0.2", "0.10.0", "1", "1.0.1" };
        for (int i = 0; i < ascending.length; ++i) {
            for (int j = 0; j < ascending.length; ++j) {
                assertEquals(i > j, Version.isNewer(ascending[i], ascending[j]), ascending[i] + " and " + ascending[j]);
            }
        }
    }

    @Test
    void ignoresThePrefix() {
        assertEquals(Version.parse("v1.2.0"), Version.parse("1.2"));
        assertEquals(Version.parse("v1.2.0").hashCode(), Version.parse("1.2").hashCode());
    }

    @Test
    void neverPrefersWhatIsNotAVersion() {
        for (String text : new String[] { null, "", "(development version)", "nightly", "1.2.3.4", "1..2", "1.2-", "99999999999" }) {
            assertNull(Version.parse(text), text);
            assertFalse(Version.isNewer(text, "0.1.0"), text);
            assertFalse(Version.isNewer("0.1.0", text), text);
        }
    }
}
