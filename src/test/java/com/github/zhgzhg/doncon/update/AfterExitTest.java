package com.github.zhgzhg.doncon.update;

import com.github.zhgzhg.doncon.terminal.Os;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.AnnotatedElementContext;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.io.TempDirFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.jar.JarFile;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class AfterExitTest {
    private static final Path JAVA_HOME = Paths.get(System.getProperty("java.home"));

    // characters which Java 8 can't pass as arguments on Windows with most system languages
    @TempDir(factory = OddlyNamedFolder.class)
    Path folder;

    static final class OddlyNamedFolder implements TempDirFactory {
        @Override
        public Path createTempDirectory(final AnnotatedElementContext element,
                final ExtensionContext context) throws IOException {
            boolean isUnicode = Os.CURRENT == Os.WINDOWS || !"ANSI_X3.4-1968".equals(System.getProperty("sun.jnu.encoding"));
            return Files.createTempDirectory(isUnicode ? "doncon & \u0416\u4e2d" : "doncon & ");
        }
    }

    @Test
    void replacesTheJarAfterTheExit() throws Exception {
        Path jar = installed("0.1.0");
        StagedUpdate update = staged("0.2.0");
        Files.write(failureFile(), Collections.singletonList("an earlier failure"));

        Process helper = new AfterExit().install(update.folder, jar, failureFile()).start(JAVA_HOME, helperFolder(), log());
        assertFalse(helper.waitFor(700, TimeUnit.MILLISECONDS), "didn't wait for the exit");
        assertTrue(Files.exists(jar));

        exit(helper);
        assertEquals(Collections.singletonList("doncon-0.2.0-with-deps.jar"), names(jar.getParent()), readLog());
        assertEquals("The new README", new String(Files.readAllBytes(toolFolder().resolve("README.md"))));
        assertFalse(Files.exists(update.folder));
        assertFalse(Files.exists(failureFile()));
    }

    @Test
    void waitsForTheJarToGetUnlocked() throws Exception {
        assumeTrue(Os.CURRENT == Os.WINDOWS);
        Path jar = installed("0.1.0");
        Process helper = new AfterExit().install(staged("0.2.0").folder, jar, failureFile())
                .start(JAVA_HOME, helperFolder(), log());
        try (JarFile locked = new JarFile(jar.toFile())) {
            helper.getOutputStream().close();
            assertFalse(helper.waitFor(1, TimeUnit.SECONDS), readLog());
            assertTrue(Files.exists(jar));
        }
        exit(helper);
        assertEquals(Collections.singletonList("doncon-0.2.0-with-deps.jar"), names(jar.getParent()));
    }

    @Test
    void leavesEverythingAsItWasWhenTheJarStaysLocked() throws Exception {
        assumeTrue(Os.CURRENT == Os.WINDOWS);
        Path jar = installed("0.1.0");
        StagedUpdate update = staged("0.2.0");
        String classes = Paths.get(AfterExitHelper.class.getProtectionDomain().getCodeSource().getLocation().toURI()).toString();
        Process helper = new ProcessBuilder(JAVA_HOME.resolve("bin/java").toString(), "-Ddoncon.update.lockTimeout=300", "-cp", classes,
                AfterExitHelper.class.getName()).redirectErrorStream(true).redirectOutput(log().toFile()).start();
        try (JarFile locked = new JarFile(jar.toFile())) {
            String plan = "update\t" + update.folder + "\njar\t" + jar + "\nfailure\t" + failureFile() + "\ngo\n";
            helper.getOutputStream().write(plan.getBytes(StandardCharsets.UTF_8));
            exit(helper);
        }
        assertEquals(Collections.singletonList(jar.getFileName().toString()), names(jar.getParent()));
        assertEquals("The old README", new String(Files.readAllBytes(toolFolder().resolve("README.md"))));
        assertEquals("0.2.0", StagedUpdate.find(this.folder.resolve("update")).version, "there should be another attempt");
        String failure = new String(Files.readAllBytes(failureFile()), StandardCharsets.UTF_8);
        assertFalse(failure.trim().isEmpty() || failure.contains("Exception"), failure);
    }

    @Test
    void doesNothingWhenAnotherIdeHasAlreadyInstalledIt() throws Exception {
        Path jar = installed("0.1.0");
        StagedUpdate update = staged("0.2.0");
        Process first = new AfterExit().install(update.folder, jar, failureFile()).start(JAVA_HOME, helperFolder(), log());
        Process second = new AfterExit().install(update.folder, jar, failureFile())
                .start(JAVA_HOME, this.folder.resolve("helper2"), this.folder.resolve("log2"));
        exit(first);
        exit(second);
        assertEquals(Collections.singletonList("doncon-0.2.0-with-deps.jar"), names(jar.getParent()));
        assertFalse(Files.exists(failureFile()));
    }

    @Test
    void startsTheIdeAgain(@TempDir final Path ide) throws Exception { // cmd.exe can't run batch files from folders with "&"
        assertIdeStarts(new AfterExit(), ide);
    }

    @Test
    void startsTheIdeAgainEvenIfNothingCanBeWritten(@TempDir final Path ide) throws Exception {
        Path jar = installed("0.1.0");
        Path incomplete = Files.createDirectories(this.folder.resolve("incomplete"));
        Files.createDirectory(failureFile()); // can't be written either
        assertIdeStarts(new AfterExit().install(incomplete, jar, failureFile()), ide);
        assertTrue(readLog().contains("couldn't write the reason"), readLog());
        assertTrue(Files.exists(jar));
    }

    private void assertIdeStarts(final AfterExit afterExit, final Path ide) throws Exception {
        Path started = ide.resolve("started.txt");
        if (Os.CURRENT == Os.WINDOWS) {
            // "start" runs a batch file the same way as a program
            Path script = Files.write(ide.resolve("run.cmd"), Collections.singletonList("@cd > started.txt & exit"));
            IdeCommand real = commandWithLauncher(ide);
            real.command.set(real.command.size() - 1, "\"" + script + "\"");
            exit(afterExit.run(real).start(JAVA_HOME, helperFolder(), log()));
        } else {
            Path script = Files.write(ide.resolve("arduino"), Arrays.asList("#!/bin/sh", "pwd > started.txt"));
            assertTrue(script.toFile().setExecutable(true));
            exit(afterExit.run(IdeCommand.of(Os.UNIX, ide, false, null)).start(JAVA_HOME, helperFolder(), log()));
        }
        for (int i = 0; i < 100 && (!Files.exists(started) || Files.size(started) == 0); ++i) {
            Thread.sleep(50);
        }
        assertTrue(Files.exists(started), readLog());
    }

    @Test
    void picksTheLauncherOfTheSystem() throws IOException {
        Path ide = Files.createDirectories(this.folder.resolve("ide"));
        List<String> java = Collections.singletonList("java");
        assertEquals(java, IdeCommand.of(Os.WINDOWS, ide, false, java).command);
        assertEquals(java, IdeCommand.of(Os.MACOS, ide, false, java).command);

        assertEquals("\"" + ide.resolve("arduino.exe") + "\"", commandWithLauncher(ide).command.get(4));
        assertEquals(java, IdeCommand.of(Os.WINDOWS, ide, true, java).command, "only arduino.exe exists");

        Path app = this.folder.resolve("Arduino.app");
        assertEquals(app.toString(), IdeCommand.of(Os.MACOS, app.resolve("Contents").resolve("Java"), false, java).command.get(1));
    }

    private static IdeCommand commandWithLauncher(final Path ide) throws IOException {
        Files.write(ide.resolve("arduino.exe"), new byte[1]);
        return IdeCommand.of(Os.WINDOWS, ide, false, null);
    }

    private Path installed(final String version) throws IOException {
        Path jar = toolFolder().resolve("tool").resolve("doncon-" + version + "-with-deps.jar");
        Files.createDirectories(jar.getParent());
        Files.write(jar, FakeGitHub.jar(version, "com.github.zhgzhg.doncon.DonCon"));
        Files.write(toolFolder().resolve("README.md"), "The old README".getBytes());
        return jar;
    }

    private StagedUpdate staged(final String version) throws IOException {
        Path zip = this.folder.resolve("release.zip");
        Files.write(zip, FakeGitHub.releaseZip(version));
        return StagedUpdate.create(zip, version, this.folder.resolve("update"));
    }

    private void exit(final Process helper) throws Exception {
        helper.getOutputStream().close();
        assertTrue(helper.waitFor(20, TimeUnit.SECONDS), "still runs");
        assertEquals(0, helper.exitValue(), readLog());
    }

    private String readLog() throws IOException {
        return new String(Files.readAllBytes(log()));
    }

    private Path toolFolder() {
        return this.folder.resolve("tools").resolve("DonCon");
    }

    private Path helperFolder() {
        return this.folder.resolve("helper");
    }

    private Path failureFile() {
        return this.folder.resolve("failure.txt");
    }

    private Path log() {
        return this.folder.resolve("update.log");
    }

    private static List<String> names(final Path folder) throws IOException {
        try (Stream<Path> files = Files.list(folder)) {
            return files.map(file -> file.getFileName().toString()).collect(Collectors.toList());
        }
    }
}
