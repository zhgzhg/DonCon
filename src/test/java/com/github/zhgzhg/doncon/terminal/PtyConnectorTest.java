package com.github.zhgzhg.doncon.terminal;

import com.jediterm.core.util.TermSize;
import com.sun.jna.Function;
import com.sun.jna.Pointer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.io.File;
import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Runs the actual shell of the operating system in an actual pseudo terminal.
 */
@Timeout(30)
class PtyConnectorTest {
    private static final boolean IS_WINDOWS = Os.CURRENT == Os.WINDOWS;

    private final StringBuilder output = new StringBuilder();

    @Test
    void runsAShellAndReportsItsExitCode() throws Exception {
        PtyConnector connector = start();
        read(connector);
        connector.write((IS_WINDOWS ? "set /a 6*7" : "echo $((6*7))") + "\r");
        await("42");
        connector.write("exit 3\r");
        assertEquals(3, connector.waitFor());
        assertFalse(connector.isConnected());
        connector.resize(new TermSize(50, 10)); // too late, but shouldn't fail
    }

    @Test
    void passesUnicodeAndTheSize() throws Exception {
        PtyConnector connector = start();
        read(connector);
        connector.resize(new TermSize(111, 33));
        connector.write((IS_WINDOWS ? "mode con & echo \u0411\u044a\u043b\u0433\u0430\u0440\u0438\u044f" : "stty size; echo \u0411\u044a\u043b\u0433\u0430\u0440\u0438\u044f") + "\r");
        await("111");
        await("33");
        await("\u0411\u044a\u043b\u0433\u0430\u0440\u0438\u044f");
        connector.close();
    }

    @Test
    void ctrlCInterruptsWhatRuns() throws Exception {
        if (IS_WINDOWS) {
            // as if the IDE was started by a program ignoring it
            Function.getFunction("kernel32", "SetConsoleCtrlHandler", Function.ALT_CONVENTION).invokeInt(new Object[] { Pointer.NULL, 1 });
        }
        PtyConnector connector = start();
        read(connector);
        connector.write(IS_WINDOWS ? "ping -t 127.0.0.1\r" : "echo started; sleep 60\r");
        await(IS_WINDOWS ? "TTL" : "started\r\n");
        Thread.sleep(300);
        connector.write("\u0003");
        connector.write((IS_WINDOWS ? "set /a 6*7" : "echo $((6*7))") + "\r");
        await("42");
        connector.close();
    }

    @Test
    void closingEndsTheShell() throws Exception {
        PtyConnector connector = start();
        read(connector);
        connector.write("echo ready\r");
        await("ready");
        connector.close();
        connector.waitFor();
        assertFalse(connector.isConnected());
    }

    @Test
    void failsForAMissingProgram() {
        assertThrows(IOException.class, () -> {
            PtyConnector connector = start(new Shell("none", new File("no-such-program").getAbsolutePath()));
            // on Unix it's the already started child process that fails
            if (connector.waitFor() != 0) throw new IOException("exited");
        });
    }

    private static PtyConnector start() throws IOException {
        List<Shell> shells = new Shells().installed();
        Shell shell = IS_WINDOWS ? shells.stream().filter(s -> s.name().equals("Command Prompt")).findFirst().get() : new Shell("sh", "/bin/sh");
        return start(shell);
    }

    private static PtyConnector start(final Shell shell) throws IOException {
        return PtyConnector.start(shell, new File("").getAbsoluteFile(),
                TerminalEnvironment.create(System.getenv(), null, Os.CURRENT, "test"), new TermSize(80, 25));
    }

    private void read(final PtyConnector connector) {
        Thread reader = new Thread(() -> {
            char[] buffer = new char[1000];
            try {
                int count;
                while ((count = connector.read(buffer, 0, buffer.length)) >= 0) {
                    synchronized (this.output) {
                        this.output.append(buffer, 0, count);
                    }
                }
            } catch (IOException e) {
                // closed
            }
        });
        reader.setDaemon(true);
        reader.start();
    }

    private void await(final String text) throws InterruptedException {
        long deadline = System.nanoTime() + 15_000_000_000L;
        while (System.nanoTime() < deadline) {
            synchronized (this.output) {
                if (this.output.indexOf(text) >= 0) return;
            }
            Thread.sleep(20);
        }
        fail("No '" + text + "' in: " + this.output);
    }
}
