package com.github.zhgzhg.doncon.update;

import com.github.zhgzhg.doncon.DonCon;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.jar.Attributes;
import java.util.jar.JarFile;
import java.util.jar.Manifest;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * A downloaded and verified update that waits for the IDE to exit. It's kept on the disk, so if it can't be installed then,
 * there is another attempt the next time.
 */
final class StagedUpdate {
    private static final String TOOL_FOLDER = "DonCon/"; // in the ZIP file
    private static final String READY_FOLDER = "ready";

    final Path folder;
    final Path jar;
    final String version;

    private StagedUpdate(final Path folder) throws IOException {
        this.folder = folder;
        this.jar = onlyJarIn(folder.resolve("tool"));
        this.version = versionOf(this.jar);
    }

    /**
     * @return null if there is none
     */
    static StagedUpdate find(final Path updateFolder) {
        Path ready = updateFolder.resolve(READY_FOLDER);
        if (!Files.isDirectory(ready)) return null;
        try {
            return new StagedUpdate(ready);
        } catch (IOException e) {
            return null;
        }
    }

    /**
     * Unpacks a release's ZIP file, and makes sure it's what it should be.
     *
     * @param version a valid one
     */
    static StagedUpdate create(final Path zip, final String version, final Path updateFolder) throws IOException {
        Files.createDirectories(updateFolder);
        Path unpacked = Files.createTempDirectory(updateFolder, "unpacked-");
        try {
            unpack(zip, unpacked);
            StagedUpdate update = new StagedUpdate(unpacked);
            if (!Version.parse(version).equals(Version.parse(update.version))) { // the tag may have a "v"
                throw new IOException("the release contains version " + update.version + " instead of " + version);
            }
            discard(updateFolder);
            Files.move(unpacked, updateFolder.resolve(READY_FOLDER));
            return new StagedUpdate(updateFolder.resolve(READY_FOLDER));
        } catch (IOException | RuntimeException e) {
            delete(unpacked);
            throw e;
        }
    }

    static void discard(final Path updateFolder) throws IOException {
        delete(updateFolder.resolve(READY_FOLDER));
    }

    private static void unpack(final Path zip, final Path target) throws IOException {
        // unlike ZipFile it verifies the checksums
        try (ZipInputStream in = new ZipInputStream(Files.newInputStream(zip))) {
            ZipEntry entry;
            while ((entry = in.getNextEntry()) != null) {
                if (entry.isDirectory() || !entry.getName().startsWith(TOOL_FOLDER)) continue;

                Path file = target.resolve(entry.getName().substring(TOOL_FOLDER.length())).normalize();
                if (!file.startsWith(target)) throw new IOException("the release has an invalid file name: " + entry.getName());
                Files.createDirectories(file.getParent());
                Files.copy(in, file);
            }
        }
    }

    private static Path onlyJarIn(final Path toolFolder) throws IOException {
        if (Files.isDirectory(toolFolder)) {
            try (DirectoryStream<Path> jars = Files.newDirectoryStream(toolFolder, "*.jar")) {
                List<Path> found = new ArrayList<>();
                jars.forEach(found::add);
                if (found.size() == 1) return found.get(0);
            }
        }
        throw new IOException("the release doesn't contain DonCon");
    }

    private static String versionOf(final Path jar) throws IOException {
        try (JarFile file = new JarFile(jar.toFile())) {
            Manifest manifest = file.getManifest();
            String version = manifest != null ? manifest.getMainAttributes().getValue(Attributes.Name.IMPLEMENTATION_VERSION) : null;
            if (version == null || file.getEntry(DonCon.class.getName().replace('.', '/') + ".class") == null) {
                throw new IOException("the release doesn't contain DonCon");
            }
            return version;
        }
    }

    static void delete(final Path folder) throws IOException {
        if (!Files.exists(folder)) return;

        List<Path> all;
        try (Stream<Path> files = Files.walk(folder)) {
            all = files.sorted(Comparator.reverseOrder()).collect(Collectors.toList());
        }
        for (Path file : all) {
            Files.deleteIfExists(file);
        }
    }
}
