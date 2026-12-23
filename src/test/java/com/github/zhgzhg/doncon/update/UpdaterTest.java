package com.github.zhgzhg.doncon.update;

import com.github.zhgzhg.doncon.terminal.Preferences;
import com.github.zhgzhg.doncon.update.Updater.Status;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;

class UpdaterTest {
    @TempDir
    Path folder;

    private FakeGitHub gitHub;
    private Path jar;

    @BeforeEach
    void start() throws IOException {
        this.gitHub = new FakeGitHub();
        this.jar = Files.createFile(Files.createDirectory(this.folder.resolve("tool")).resolve("doncon.jar"));
        Preferences.setLastUpdateCheck(0);
    }

    @AfterEach
    void stop() {
        this.gitHub.close();
    }

    @Test
    void findsAndDownloadsANewerVersion() throws IOException {
        this.gitHub.release("0.2.0", FakeGitHub.releaseZip("0.2.0"));
        Updater updater = updater("0.1.0");
        updater.look(false);
        assertState(updater, Status.AVAILABLE, "0.2.0", null);
        assertTrue(Preferences.lastUpdateCheck() > 0);

        updater.download(this.gitHub.releases().latest());
        assertState(updater, Status.READY, "0.2.0", null);

        // after another start
        updater = updater("0.1.0");
        assertTrue(updater.resumeStaged());
        assertState(updater, Status.READY, "0.2.0", null);

        // an even newer one replaces it
        this.gitHub.release("0.3.0", FakeGitHub.releaseZip("0.3.0"));
        updater.look(true);
        assertState(updater, Status.AVAILABLE, "0.3.0", null);
    }

    @Test
    void tellsThereIsNothingNewOnlyWhenAsked() {
        this.gitHub.release("0.1.0", new byte[0]);
        Updater updater = updater("0.1.0");
        updater.look(false);
        assertState(updater, Status.IDLE, null, null);
        updater.look(true);
        assertState(updater, Status.UP_TO_DATE, null, null);
    }

    @Test
    void tellsAboutFailedChecksOnlyWhenAsked() {
        this.gitHub.failWith(500);
        Updater updater = updater("0.1.0");
        updater.look(false);
        assertState(updater, Status.IDLE, null, null);
        assertEquals(0, Preferences.lastUpdateCheck(), "there should be another attempt soon");
        updater.look(true);
        assertState(updater, Status.FAILED, null, "localhost answered with status 500");
    }

    @Test
    void reportsFailedDownloads() throws IOException {
        this.gitHub.release("0.2.0", FakeGitHub.releaseZip("0.1.9"));
        Updater updater = updater("0.1.0");
        updater.download(this.gitHub.releases().latest());
        assertState(updater, Status.FAILED, "0.2.0", "the release contains version 0.1.9 instead of 0.2.0");
    }

    @Test
    void doesNotOfferToInstallWhatItCannot() {
        this.gitHub.release("0.2.0", new byte[0]);
        this.jar = null;
        Updater updater = updater("0.1.0");
        updater.look(true);
        assertState(updater, Status.AVAILABLE, "0.2.0", "DonCon doesn't run from a JAR file");
    }

    @Test
    void remembersWhyTheInstallationFailed() throws IOException {
        this.gitHub.release("0.2.0", FakeGitHub.releaseZip("0.2.0"));
        updater("0.1.0").download(this.gitHub.releases().latest());
        Files.write(this.folder.resolve("doncon/update/failure.txt"), Collections.singletonList("Access is denied"));

        Updater updater = updater("0.1.0");
        assertTrue(updater.resumeStaged());
        assertState(updater, Status.READY, "0.2.0", "Access is denied");

        updater = updater("0.2.0"); // installed by hand meanwhile
        assertFalse(updater.resumeStaged());
        assertState(updater, Status.IDLE, null, null);
        assertFalse(Files.exists(this.folder.resolve("doncon/update/failure.txt")));
    }

    private Updater updater(final String version) {
        return new Updater(version, this.jar, this.folder.resolve("doncon"), this.gitHub.releases());
    }

    private static void assertState(final Updater updater, final Status status, final String version, final String problem) {
        Updater.State state = updater.state();
        assertEquals(status, state.status, state.problem);
        assertEquals(version, state.version);
        assertEquals(problem, state.problem);
    }
}
