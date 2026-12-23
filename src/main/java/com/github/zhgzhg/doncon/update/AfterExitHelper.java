package com.github.zhgzhg.doncon.update;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;

/**
 * A program of its own that waits for the IDE to exit, then puts an update in place and may start the IDE again. That's
 * needed on Windows, where the jar is locked as long as the IDE runs.
 * <p>
 * It has to stay a single class using nothing but the JDK, as only its class file gets copied to where it runs from.
 */
public final class AfterExitHelper {
    static final String UPDATE = "update";
    static final String JAR = "jar";
    static final String FAILURE_FILE = "failure";
    static final String FOLDER = "folder";
    static final String RUN = "run";
    static final String GO = "go";

    private static final long LOCK_TIMEOUT_MS = Long.getLong("doncon.update.lockTimeout", 10_000);
    private static final long RETRY_MS = 200;

    private Path update;
    private Path jar;
    private Path failureFile;
    private File folder;
    private final List<String> command = new ArrayList<>();

    private AfterExitHelper() {}

    /**
     * Gets what to do as lines on the standard input, since Java 8 on Windows spoils some characters in the arguments.
     */
    public static void main(final String[] args) throws Exception {
        AfterExitHelper helper = new AfterExitHelper();
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        boolean complete = false;
        String line;
        // the input ends when the IDE's process does
        while ((line = in.readLine()) != null) {
            if (GO.equals(line)) complete = true;
            else helper.add(line);
        }
        if (!complete) return;

        if (helper.update != null) helper.install();
        if (!helper.command.isEmpty()) helper.run();
    }

    private void add(final String line) {
        int tab = line.indexOf('\t');
        String key = line.substring(0, tab);
        String value = line.substring(tab + 1);
        if (UPDATE.equals(key)) this.update = Paths.get(value);
        else if (JAR.equals(key)) this.jar = Paths.get(value);
        else if (FAILURE_FILE.equals(key)) this.failureFile = Paths.get(value);
        else if (FOLDER.equals(key)) this.folder = new File(value);
        else if (RUN.equals(key)) this.command.add(value);
    }

    /**
     * Never fails, as the IDE may have to be started afterwards.
     */
    private void install() {
        try {
            if (Files.isDirectory(this.update) && replaceJar()) {
                copyOtherFiles(this.update, this.jar.getParent().getParent());
                log("updated " + this.jar.getParent());
            }
            deleteFolder(this.update);
            Files.deleteIfExists(this.failureFile);
        } catch (IOException | RuntimeException e) {
            log("failed: " + e);
            try {
                Files.write(this.failureFile, Collections.singletonList(describe(e)), StandardCharsets.UTF_8);
            } catch (IOException e2) {
                log("couldn't write the reason: " + e2); // e.g. the disk is full
            }
        }
    }

    private static String describe(final Exception e) {
        String reason = e instanceof FileSystemException ? ((FileSystemException) e).getReason() : null;
        if (reason == null) return e.toString();
        reason = reason.trim();
        return reason.endsWith(".") ? reason.substring(0, reason.length() - 1) : reason;
    }

    /**
     * At any moment there is either the old jar or the new one, except for the instant between two renames.
     *
     * @return false if there is nothing to replace: another IDE that ran at the same time has already done it
     */
    private boolean replaceJar() throws IOException {
        Path toolFolder = this.jar.getParent();
        Path newJar = null;
        try (DirectoryStream<Path> jars = Files.newDirectoryStream(this.update.resolve("tool"), "*.jar")) {
            for (Path found : jars) {
                newJar = found;
            }
        }
        if (newJar == null) return false;

        // the IDE loads just the files ending with .jar or .zip
        Path prepared = Files.createTempFile(toolFolder, "doncon", ".new");
        try {
            Files.copy(newJar, prepared, StandardCopyOption.REPLACE_EXISTING);
            makeReadable(prepared);
            Path old = this.jar.resolveSibling(this.jar.getFileName() + ".old");
            if (!moveOnceUnlocked(this.jar, old)) return false;
            try {
                Files.move(prepared, toolFolder.resolve(newJar.getFileName()), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException e) {
                Files.move(old, this.jar);
                throw e;
            }
            old.toFile().delete();
            return true;
        } finally {
            Files.deleteIfExists(prepared);
        }
    }

    private static boolean moveOnceUnlocked(final Path from, final Path to) throws IOException {
        long deadline = System.currentTimeMillis() + LOCK_TIMEOUT_MS;
        while (true) {
            if (!Files.exists(from)) return false;
            try {
                Files.move(from, to, StandardCopyOption.REPLACE_EXISTING);
                return true;
            } catch (IOException e) {
                if (System.currentTimeMillis() > deadline) throw e;
            }
            try {
                Thread.sleep(RETRY_MS);
            } catch (InterruptedException e) {
                throw new IOException(e);
            }
        }
    }

    /** Temporary files are for their owner only, but the IDE may have several users */
    private static void makeReadable(final Path file) {
        if (File.separatorChar == '/') file.toFile().setReadable(true, false);
    }

    private static void copyOtherFiles(final Path from, final Path to) throws IOException {
        try (DirectoryStream<Path> files = Files.newDirectoryStream(from)) {
            for (Path file : files) {
                if (Files.isRegularFile(file)) {
                    Files.copy(file, to.resolve(file.getFileName()), StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
    }

    private static void deleteFolder(final Path folder) throws IOException {
        if (!Files.isDirectory(folder)) return;
        try (DirectoryStream<Path> files = Files.newDirectoryStream(folder)) {
            for (Path file : files) {
                if (Files.isDirectory(file)) deleteFolder(file);
                else Files.deleteIfExists(file);
            }
        }
        Files.deleteIfExists(folder);
    }

    private void run() throws IOException {
        log("starting " + this.command);
        File nowhere = new File(File.separatorChar == '\\' ? "NUL" : "/dev/null");
        ProcessBuilder builder = new ProcessBuilder(this.command).redirectErrorStream(true)
                .redirectInput(nowhere).redirectOutput(nowhere);
        if (this.folder != null && this.folder.isDirectory()) builder.directory(this.folder);
        builder.start();
    }

    private static void log(final String text) {
        System.out.println(new Date() + " " + text);
    }
}
