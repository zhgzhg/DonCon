package com.github.zhgzhg.doncon.terminal;

import org.junit.jupiter.api.Test;

import java.io.File;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class TerminalEnvironmentTest {
    private static final File IDE = new File("/opt/arduino") {
        @Override
        public String getPath() {
            return "/opt/arduino"; // on Windows too
        }
    };

    private final Map<String, String> ide = new HashMap<>();

    @Test
    void removesWhatTheIdeLauncherHasAdded() {
        ide.put("PATH", "/opt/arduino/java/bin:/usr/bin:/opt/arduino-cli");
        ide.put("LD_LIBRARY_PATH", "/opt/arduino/lib");
        ide.put("CLASSPATH", ":/opt/arduino/lib/pde.jar:/home/me/my.jar");
        ide.put("JAVA_TOOL_OPTIONS", "");
        Map<String, String> terminal = TerminalEnvironment.create(ide, IDE, Os.UNIX, "1.0");

        assertEquals("/usr/bin:/opt/arduino-cli", terminal.get("PATH"));
        assertEquals("/home/me/my.jar", terminal.get("CLASSPATH"));
        assertFalse(terminal.containsKey("LD_LIBRARY_PATH"));
        assertFalse(terminal.containsKey("JAVA_TOOL_OPTIONS"));
    }

    @Test
    void describesTheTerminal() {
        ide.put("TERM", "dumb");
        ide.put("OTHER", "kept");
        Map<String, String> terminal = TerminalEnvironment.create(ide, null, Os.WINDOWS, "1.0");

        assertEquals("xterm-256color", terminal.get("TERM"));
        assertEquals("truecolor", terminal.get("COLORTERM"));
        assertEquals("doncon", terminal.get("TERM_PROGRAM"));
        assertEquals("kept", terminal.get("OTHER"));
        assertEquals("dumb", ide.get("TERM"));
    }

    @Test
    void setsUtf8OnMacOsOnlyIfThereIsNoLocale() {
        assertEquals("UTF-8", TerminalEnvironment.create(ide, null, Os.MACOS, "1.0").get("LC_CTYPE"));
        assertNull(TerminalEnvironment.create(ide, null, Os.UNIX, "1.0").get("LC_CTYPE"));
        ide.put("LANG", "bg_BG.UTF-8");
        assertNull(TerminalEnvironment.create(ide, null, Os.MACOS, "1.0").get("LC_CTYPE"));
    }

    @Test
    void doesNotLookLikeANestedClaudeCodeSession() {
        ide.put("CLAUDECODE", "1");
        assertFalse(TerminalEnvironment.create(ide, null, Os.UNIX, "1.0").containsKey("CLAUDECODE"));
    }
}
