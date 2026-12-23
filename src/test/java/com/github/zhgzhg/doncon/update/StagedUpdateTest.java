package com.github.zhgzhg.doncon.update;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import static com.github.zhgzhg.doncon.update.FakeGitHub.jar;
import static com.github.zhgzhg.doncon.update.FakeGitHub.releaseZip;
import static com.github.zhgzhg.doncon.update.FakeGitHub.zip;
import static org.junit.jupiter.api.Assertions.*;

class StagedUpdateTest {
    private static final String DONCON = "com.github.zhgzhg.doncon.DonCon";

    @TempDir
    Path folder;

    @Test
    void keepsTheUnpackedReleaseUntilItIsDiscarded() throws IOException {
        assertNull(StagedUpdate.find(updates()));
        create(releaseZip("0.2.0"), "v0.2.0");

        StagedUpdate found = StagedUpdate.find(updates());
        assertEquals("0.2.0", found.version);
        assertTrue(Files.isRegularFile(found.jar));
        assertTrue(Files.isRegularFile(found.folder.resolve("README.md")));

        StagedUpdate.discard(updates());
        assertNull(StagedUpdate.find(updates()));
    }

    @Test
    void replacesTheEarlierOne() throws IOException {
        create(releaseZip("0.2.0"), "0.2.0");
        create(releaseZip("0.3.0"), "0.3.0");
        assertEquals("0.3.0", StagedUpdate.find(updates()).version);
    }

    @Test
    void refusesWhatIsNotTheExpectedRelease() throws IOException {
        create(releaseZip("0.2.0"), "0.2.0");

        assertRefused("instead of 0.3.0", releaseZip("0.2.0"));
        assertRefused("doesn't contain DonCon", zip("DonCon/README.md", new byte[1]));
        assertRefused("doesn't contain DonCon", zip("DonCon/tool/other.jar", jar("0.3.0", "some.other.Tool")));
        assertRefused("doesn't contain DonCon",
                zip("DonCon/tool/a.jar", jar("0.3.0", DONCON), "DonCon/tool/b.jar", jar("0.3.0", DONCON)));
        assertRefused("doesn't contain DonCon", "<html>Not a ZIP file</html>".getBytes(StandardCharsets.UTF_8));
        assertRefused("invalid file name", zip("DonCon/tool/../../../escaped.txt", new byte[1]));

        byte[] damaged = releaseZip("0.3.0");
        damaged[damaged.length / 2] ^= 0x55;
        assertThrows(IOException.class, () -> create(damaged, "0.3.0"));

        assertFalse(Files.exists(this.folder.resolve("escaped.txt")));
        assertEquals("0.2.0", StagedUpdate.find(updates()).version, "the earlier one stays");
        try (Stream<Path> files = Files.list(updates())) {
            assertEquals(1, files.count(), "there are leftovers");
        }
    }

    private void assertRefused(final String reason, final byte[] zip) {
        IOException error = assertThrows(IOException.class, () -> create(zip, "0.3.0"));
        assertTrue(error.getMessage().contains(reason), error.getMessage());
    }

    private void create(final byte[] zip, final String version) throws IOException {
        Path file = this.folder.resolve("release.zip");
        Files.write(file, zip);
        StagedUpdate.create(file, version, updates());
    }

    private Path updates() {
        return this.folder.resolve("update");
    }
}
