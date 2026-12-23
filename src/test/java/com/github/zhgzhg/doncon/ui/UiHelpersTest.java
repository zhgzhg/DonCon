package com.github.zhgzhg.doncon.ui;

import com.github.zhgzhg.doncon.terminal.Shell;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;

class UiHelpersTest {
    @Test
    void limitsTheWidth() {
        assertEquals(450, TerminalDock.limitWidth(0, 1000, 160, 200));
        assertEquals(300, TerminalDock.limitWidth(300, 1000, 160, 200));
        assertEquals(800, TerminalDock.limitWidth(5000, 1000, 160, 200));
        assertEquals(160, TerminalDock.limitWidth(20, 1000, 160, 200));
        assertEquals(160, TerminalDock.limitWidth(500, 100, 160, 200));
    }

    @Test
    void namesTheTabs() {
        assertEquals("\u2733 Claude Code", TerminalSession.tabTitle(" \u2733 Claude Code ", "PowerShell"));
        assertEquals("My Sketch", TerminalSession.tabTitle("me@pc: /home/me/My Sketch", "bash"));
        assertEquals("~", TerminalSession.tabTitle("me@my-pc:~", "bash"));
        assertEquals("me@pc: /", TerminalSession.tabTitle("me@pc: /", "bash"));
        assertEquals("ssh me@pc", TerminalSession.tabTitle("ssh me@pc", "bash"));
        assertEquals("PowerShell", TerminalSession.tabTitle("C:\\Windows\\System32\\WindowsPowerShell\\v1.0\\powershell.exe", "PowerShell"));
        assertEquals("bash", TerminalSession.tabTitle("", "bash"));
        assertEquals("bash", TerminalSession.tabTitle(null, "bash"));
    }

    @Test
    void separatesDroppedPaths() {
        Shell shell = new Shell("bash", "bash");
        assertEquals("plain.ino 'my file.txt'", FileDropHandler.paths(shell, Arrays.asList(new File("plain.ino"), new File("my file.txt"))));
        assertEquals("", FileDropHandler.paths(shell, Collections.emptyList()));
    }

    @Test
    void noticesChangedFiles(@TempDir final Path folder) throws Exception {
        String empty = ExternalEditsRefresher.stateOf(folder.toFile());
        Files.write(folder.resolve("a.ino"), new byte[] { 1 });
        String added = ExternalEditsRefresher.stateOf(folder.toFile());
        assertNotEquals(empty, added);
        assertEquals(added, ExternalEditsRefresher.stateOf(folder.toFile()));
        Files.write(folder.resolve("a.ino"), new byte[] { 1, 2 });
        assertNotEquals(added, ExternalEditsRefresher.stateOf(folder.toFile()));
        assertNull(ExternalEditsRefresher.stateOf(folder.resolve("missing").toFile()));
    }
}
