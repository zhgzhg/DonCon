package com.github.zhgzhg.doncon.launch;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;

class ChildFirstClassLoaderTest {
    private static final URL OWN_CLASSES = ChildFirstClassLoader.class.getProtectionDomain().getCodeSource().getLocation();

    @Test
    void prefersOwnClassesToTheSameOnesOfTheParent() throws Exception {
        try (ChildFirstClassLoader loader = new ChildFirstClassLoader(new URL[] { OWN_CLASSES }, getClass().getClassLoader())) {
            Class<?> own = loader.loadClass(TerminalLauncher.class.getName());
            assertSame(loader, own.getClassLoader());
            assertNotSame(TerminalLauncher.class, own);
            assertSame(own, loader.loadClass(TerminalLauncher.class.getName()));
        }
    }

    @Test
    void getsTheRestFromTheParent() throws Exception {
        try (ChildFirstClassLoader loader = new ChildFirstClassLoader(new URL[] { OWN_CLASSES }, getClass().getClassLoader())) {
            assertSame(Test.class, loader.loadClass(Test.class.getName()));
            assertSame(String.class, loader.loadClass("java.lang.String"));
            assertThrows(ClassNotFoundException.class, () -> loader.loadClass("no.such.Type"));
        }
    }

    @Test
    void doesNotMixOwnResourcesWithTheParents(@TempDir final Path parentFolder, @TempDir final Path ownFolder) throws Exception {
        write(parentFolder, "shared.txt", "parent's");
        write(ownFolder, "shared.txt", "own");
        write(parentFolder, "only-parent.txt", "parent's");

        try (ChildFirstClassLoader parent = new ChildFirstClassLoader(new URL[] { parentFolder.toUri().toURL() }, null);
                ChildFirstClassLoader loader = new ChildFirstClassLoader(new URL[] { ownFolder.toUri().toURL() }, parent)) {

            URL own = ownFolder.resolve("shared.txt").toUri().toURL();
            assertEquals(own, loader.getResource("shared.txt"));
            assertEquals(Collections.singletonList(own), Collections.list(loader.getResources("shared.txt")));
            assertNotNull(loader.getResource("only-parent.txt"));
            assertEquals(1, Collections.list(loader.getResources("only-parent.txt")).size());
        }
    }

    private static void write(final Path folder, final String name, final String text) throws IOException {
        Files.write(folder.resolve(name), text.getBytes());
    }
}
