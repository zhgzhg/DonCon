package com.github.zhgzhg.doncon.terminal;

import com.jediterm.core.util.TermSize;
import com.jediterm.terminal.ProcessTtyConnector;
import com.pty4j.PtyProcess;
import com.pty4j.PtyProcessBuilder;
import com.pty4j.WinSize;
import com.pty4j.unix.UnixPtyProcess;
import com.sun.jna.Function;
import com.sun.jna.Pointer;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * Connects a terminal to a program running in a pseudo terminal of the operating system.
 */
public final class PtyConnector extends ProcessTtyConnector {
    private static final int KILL_TIMEOUT_SECONDS = 3;

    private static final Set<PtyConnector> RUNNING = ConcurrentHashMap.newKeySet();

    static {
        Runtime.getRuntime().addShutdownHook(new Thread(() -> RUNNING.forEach(PtyConnector::terminate), "doncon-shutdown"));
    }

    private final PtyProcess process;

    private PtyConnector(final PtyProcess process, final Shell shell) {
        super(process, StandardCharsets.UTF_8, shell.command());
        this.process = process;
    }

    /**
     * Takes a while; don't call on the event dispatch thread.
     */
    public static PtyConnector start(final Shell shell, final File folder, final Map<String, String> environment, final TermSize size)
            throws IOException {

        if (Os.CURRENT == Os.WINDOWS) enableCtrlC();

        PtyProcess process = new PtyProcessBuilder(shell.command().toArray(new String[0]))
                .setEnvironment(environment)
                .setDirectory(folder.getPath())
                .setInitialColumns(size.getColumns())
                .setInitialRows(size.getRows())
                .setUseWinConPty(true) // falls back to winpty where Windows is too old to have it
                .setRedirectErrorStream(true)
                .start();
        PtyConnector connector = new PtyConnector(process, shell);
        RUNNING.add(connector);
        return connector;
    }

    /**
     * Programs inherit whether to ignore Ctrl+C from the one that starts them, and so does the IDE. Without this, nothing in the
     * terminal could be interrupted if the IDE itself was started, for example, by a script running in the background.
     */
    private static void enableCtrlC() {
        Function.getFunction("kernel32", "SetConsoleCtrlHandler", Function.ALT_CONVENTION).invokeInt(new Object[] { Pointer.NULL, 0 });
    }

    @Override
    public void resize(final TermSize size) {
        try {
            if (isConnected()) this.process.setWinSize(new WinSize(size.getColumns(), size.getRows()));
        } catch (RuntimeException e) {
            if (isConnected()) throw e; // otherwise it has just exited
        }
    }

    @Override
    public String getName() {
        return "Local";
    }

    @Override
    public int waitFor() throws InterruptedException {
        int exitCode = super.waitFor();
        RUNNING.remove(this);
        return exitCode;
    }

    @Override
    public void close() {
        terminate();
        super.close();
        if (!isConnected()) return;

        Thread killer = new Thread(() -> {
            try {
                if (!this.process.waitFor(KILL_TIMEOUT_SECONDS, TimeUnit.SECONDS)) this.process.destroyForcibly();
            } catch (InterruptedException e) {
                this.process.destroyForcibly();
            }
        }, "doncon-kill");
        killer.setDaemon(true);
        killer.start();
    }

    private void terminate() {
        if (!isConnected()) return;

        if (this.process instanceof UnixPtyProcess) {
            // what closing a terminal's window does; interactive shells ignore SIGTERM, which destroy() sends
            ((UnixPtyProcess) this.process).hangup();
        } else {
            this.process.destroy();
        }
    }
}
