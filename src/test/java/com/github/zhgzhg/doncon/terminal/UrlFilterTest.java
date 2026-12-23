package com.github.zhgzhg.doncon.terminal;

import com.jediterm.terminal.model.hyperlinks.LinkResult;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class UrlFilterTest {
    @Test
    void findsWebAddresses() {
        assertEquals(Arrays.asList("https://a.b/c?d=e#f", "http://localhost:80"),
                opened("see https://a.b/c?d=e#f, or (http://localhost:80)."));
    }

    @Test
    void ignoresOtherLinks() {
        assertEquals(Collections.emptyList(), opened("file:///C:/Windows/System32/calc.exe ssh://host javascript:alert(1) text"));
        assertNull(new UrlFilter(url -> {}).apply(null));
    }

    private static List<String> opened(final String line) {
        List<String> opened = new ArrayList<>();
        LinkResult links = new UrlFilter(opened::add).apply(line);
        if (links != null) links.getItems().forEach(item -> item.getLinkInfo().navigate());
        return opened;
    }

    @Test
    void recognizesOnlyWebAddresses() {
        assertTrue(UrlFilter.isWebAddress("https://arduino.cc/x?y=1"));
        for (String text : new String[] { null, "", "text", "file:///C:/x.exe", "see https://arduino.cc", "https://a.b\nfile:///x" }) {
            assertFalse(UrlFilter.isWebAddress(text), text);
        }
    }
}
