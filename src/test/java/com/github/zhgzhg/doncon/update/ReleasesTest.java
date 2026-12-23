package com.github.zhgzhg.doncon.update;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

class ReleasesTest {
    private FakeGitHub gitHub;

    @BeforeEach
    void start() throws IOException {
        this.gitHub = new FakeGitHub();
    }

    @AfterEach
    void stop() {
        this.gitHub.close();
    }

    @Test
    void findsAndDownloadsTheLatestRelease(@TempDir final Path folder) throws IOException {
        byte[] zip = new byte[100_000];
        Arrays.fill(zip, (byte) 7);
        this.gitHub.release("0.2.0", zip);

        Releases.Release latest = this.gitHub.releases().latest();
        assertEquals("0.2.0", latest.version);
        assertEquals(this.gitHub.project() + "/releases/tag/0.2.0", latest.page);

        Path file = folder.resolve("release.zip");
        this.gitHub.releases().download(latest, file);
        assertArrayEquals(zip, Files.readAllBytes(file));
    }

    @Test
    void findsNothingWhenThereAreNoReleases() throws IOException {
        assertNull(this.gitHub.releases().latest());
    }

    @Test
    void reportsErrors(@TempDir final Path folder) throws IOException {
        this.gitHub.release("0.2.0", new byte[100_000]);
        Releases.Release latest = this.gitHub.releases().latest();

        this.gitHub.interruptDownloads(1);
        assertThrows(IOException.class, () -> this.gitHub.releases().download(latest, folder.resolve("release.zip")));

        this.gitHub.failWith(503);
        IOException error = assertThrows(IOException.class, () -> this.gitHub.releases().latest());
        assertEquals("localhost answered with status 503", error.getMessage());
    }
}
