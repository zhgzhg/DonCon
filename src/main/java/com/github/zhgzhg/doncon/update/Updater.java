package com.github.zhgzhg.doncon.update;

import com.github.zhgzhg.doncon.terminal.Preferences;

import javax.swing.SwingUtilities;
import java.io.IOException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Finds, downloads and installs newer versions. Nothing gets downloaded before the user agrees, and the new version
 * replaces the running one only after the IDE has exited.
 */
public final class Updater {
    private static final long AUTOMATIC_CHECK_DELAY_MS = Long.getLong("doncon.update.delay", 5000);
    private static final long AUTOMATIC_CHECK_INTERVAL_MS = TimeUnit.DAYS.toMillis(1);

    public enum Status { IDLE, CHECKING, UP_TO_DATE, AVAILABLE, DOWNLOADING, READY, FAILED }

    /** What to tell the user */
    public static final class State {
        public final Status status;
        /** The new version. Null if it isn't known */
        public final String version;
        /** Why it failed, or can't be installed. Null if there's no problem */
        public final String problem;
        /** Where to read about the new version, and download it from */
        public final String page;

        private State(final Status status, final String version, final String problem, final String page) {
            this.status = status;
            this.version = version;
            this.problem = problem;
            this.page = page;
        }
    }

    private final String currentVersion;
    private final Path jar;
    private final Path folder;
    private final Path log;
    private final Path failureFile;
    private final Releases releases;
    private final List<Consumer<State>> listeners = new CopyOnWriteArrayList<>();

    private State state;
    private Releases.Release found;
    private boolean started;
    private volatile IdeCommand restart;
    // referenced until the very end, as the helper waits for its input to be closed
    private volatile Process helper;

    /**
     * @param jar DonCon's one, or null if it doesn't run from a jar
     * @param settingsFolder DonCon's own one
     */
    Updater(final String currentVersion, final Path jar, final Path settingsFolder, final Releases releases) {
        this.currentVersion = currentVersion;
        this.jar = jar;
        this.folder = settingsFolder.resolve("update");
        this.log = settingsFolder.resolve("update.log");
        this.failureFile = this.folder.resolve("failure.txt");
        this.releases = releases;
        this.state = new State(Status.IDLE, null, null, releases.page());
    }

    public static Updater create(final String currentVersion, final Path settingsFolder) {
        Path jar = null;
        try {
            Path location = Paths.get(Updater.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            if (Files.isRegularFile(location)) jar = location;
        } catch (Exception e) {
            // can't update
        }
        String project = System.getProperty("doncon.update.url", "https://github.com/zhgzhg/DonCon");
        return new Updater(currentVersion, jar, settingsFolder, new Releases(project, Preferences::proxyFor));
    }

    /**
     * Called for each window, but only the first call matters.
     */
    public synchronized void start() {
        if (this.started) return;
        this.started = true;

        Runtime.getRuntime().addShutdownHook(new Thread(this::beforeExit, "doncon-update-exit"));
        inBackground(() -> {
            if (resumeStaged() || !isAutomaticCheckDue()) return;
            try {
                Thread.sleep(AUTOMATIC_CHECK_DELAY_MS); // the IDE is busy when it starts
            } catch (InterruptedException e) {
                return;
            }
            look(false);
        });
    }

    /**
     * @param listener is called on the event dispatch thread
     */
    public void addListener(final Consumer<State> listener) {
        this.listeners.add(listener);
        SwingUtilities.invokeLater(() -> listener.accept(state()));
    }

    public void removeListener(final Consumer<State> listener) {
        this.listeners.remove(listener);
    }

    public synchronized State state() {
        return this.state;
    }

    private void setState(final Status status, final String version, final String problem, final String page) {
        synchronized (this) {
            this.state = new State(status, version, problem, page);
        }
        SwingUtilities.invokeLater(() -> {
            State current = state();
            this.listeners.forEach(listener -> listener.accept(current));
        });
    }

    /**
     * Checks for a newer version, and tells the result whatever it is.
     */
    public void check() {
        synchronized (this) {
            if (isBusy()) return;
            setState(Status.CHECKING, null, null, this.releases.page());
        }
        inBackground(() -> look(true));
    }

    /**
     * Downloads the found version.
     */
    public void install() {
        Releases.Release release;
        synchronized (this) {
            release = this.found;
            if (isBusy() || release == null) return;
            setState(Status.DOWNLOADING, release.version, null, release.page);
        }
        inBackground(() -> download(release));
    }

    /**
     * Repeats what has failed.
     */
    public void retry() {
        boolean isFound;
        synchronized (this) {
            isFound = this.found != null;
        }
        if (isFound) install();
        else check();
    }

    /**
     * Stops telling about the current state. A downloaded version still gets installed.
     */
    public void dismiss() {
        synchronized (this) {
            if (isBusy()) return;
        }
        setState(Status.IDLE, null, null, this.releases.page());
    }

    /**
     * Starts the IDE again after it has quit.
     *
     * @param quit returns false if the user has cancelled quitting. It may also not return at all.
     */
    public void restart(final BooleanSupplier quit) {
        this.restart = IdeCommand.ofThisIde();
        try {
            if (quit.getAsBoolean()) System.exit(0);
        } finally {
            this.restart = null;
        }
    }

    private boolean isBusy() {
        return this.state.status == Status.CHECKING || this.state.status == Status.DOWNLOADING;
    }

    private static void inBackground(final Runnable task) {
        Thread thread = new Thread(task, "doncon-update");
        thread.setDaemon(true);
        thread.start();
    }

    private boolean isAutomaticCheckDue() {
        if (!Preferences.isUpdateCheckEnabled() || Version.parse(this.currentVersion) == null) return false;
        long passed = System.currentTimeMillis() - Preferences.lastUpdateCheck();
        return passed < 0 || passed >= AUTOMATIC_CHECK_INTERVAL_MS;
    }

    void look(final boolean byUser) {
        try {
            Releases.Release latest = this.releases.latest();
            Preferences.setLastUpdateCheck(System.currentTimeMillis());
            if (!byUser && state().status != Status.IDLE) return; // the user was faster

            StagedUpdate staged = staged();
            if (latest != null && Version.isNewer(latest.version, staged != null ? staged.version : this.currentVersion)) {
                synchronized (this) {
                    this.found = latest;
                }
                setState(Status.AVAILABLE, latest.version, whyNotInstallable(), latest.page);
            } else if (staged != null) {
                setState(Status.READY, staged.version, null, this.releases.page());
            } else if (byUser) {
                setState(Status.UP_TO_DATE, null, null, this.releases.page());
            }
        } catch (IOException | RuntimeException e) {
            if (!byUser) return; // probably there's just no connection
            synchronized (this) {
                this.found = null;
            }
            setState(Status.FAILED, null, describe(e), this.releases.page());
        }
    }

    void download(final Releases.Release release) {
        Path zip = null;
        try {
            zip = Files.createTempFile("doncon", ".zip");
            this.releases.download(release, zip);
            StagedUpdate.create(zip, release.version, this.folder);
            Files.deleteIfExists(this.failureFile);
            setState(Status.READY, release.version, null, release.page);
        } catch (IOException | RuntimeException e) {
            setState(Status.FAILED, release.version, describe(e), release.page);
        } finally {
            if (zip != null) zip.toFile().delete();
        }
    }

    /**
     * @return the downloaded version if it's newer than the running one, otherwise null
     */
    private StagedUpdate staged() {
        StagedUpdate staged = StagedUpdate.find(this.folder);
        return staged != null && Version.isNewer(staged.version, this.currentVersion) ? staged : null;
    }

    /**
     * Continues what an earlier run of the IDE hasn't completed.
     *
     * @return whether there is a downloaded version
     */
    boolean resumeStaged() {
        try {
            StagedUpdate staged = staged();
            if (staged != null) {
                String problem = Files.isRegularFile(this.failureFile)
                        ? String.join(" ", Files.readAllLines(this.failureFile, StandardCharsets.UTF_8)) : null;
                setState(Status.READY, staged.version, problem, this.releases.page());
                return true;
            }
            deleteLeftovers();
        } catch (IOException e) {
            // the next time
        }
        return false;
    }

    private void deleteLeftovers() throws IOException {
        if (!Files.isDirectory(this.folder)) return;
        Files.deleteIfExists(this.failureFile);
        try (DirectoryStream<Path> folders = Files.newDirectoryStream(this.folder)) {
            for (Path leftover : folders) {
                // another running IDE may be using the recent ones
                long age = System.currentTimeMillis() - Files.getLastModifiedTime(leftover).toMillis();
                if (age > TimeUnit.HOURS.toMillis(1)) StagedUpdate.delete(leftover);
            }
        }
    }

    /**
     * @return null if it is
     */
    private String whyNotInstallable() {
        if (this.jar == null) return "DonCon doesn't run from a JAR file";
        Path toolFolder = this.jar.getParent();
        try {
            // more reliable than Files.isWritable() on Windows
            Files.delete(Files.createTempFile(toolFolder, "doncon", ".tmp"));
            return null;
        } catch (IOException e) {
            return "Its folder " + toolFolder + " can't be changed by the current user";
        }
    }

    private void beforeExit() {
        // looked up on the disk, as another IDE running at the same time could have downloaded it
        StagedUpdate staged = this.jar != null ? staged() : null;
        IdeCommand command = this.restart;
        if (staged == null && command == null) return;

        AfterExit afterExit = new AfterExit();
        if (staged != null) afterExit.install(staged.folder, this.jar, this.failureFile);
        if (command != null) afterExit.run(command);
        try {
            this.helper = afterExit.start(Paths.get(System.getProperty("java.home")), this.folder.resolve("helper"), this.log);
        } catch (IOException | RuntimeException e) {
            // too late to tell; a downloaded version gets another attempt the next time
        }
    }

    private static String describe(final Exception e) {
        if (e instanceof UnknownHostException) return "no connection to " + e.getMessage();
        if (e instanceof SocketTimeoutException) return "the connection timed out";
        return e.getMessage() != null ? e.getMessage() : e.toString();
    }
}
