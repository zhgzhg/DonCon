package com.github.zhgzhg.doncon.update;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

/**
 * Starts {@link AfterExitHelper}. The same way Drizzle does these things.
 */
final class AfterExit {
    private final List<String> lines = new ArrayList<>();

    /**
     * @param update the folder with the content of the new version; gets deleted once it's installed
     * @param jar the installed jar
     * @param failureFile where to describe why it couldn't be installed
     */
    AfterExit install(final Path update, final Path jar, final Path failureFile) {
        add(AfterExitHelper.UPDATE, update.toString());
        add(AfterExitHelper.JAR, jar.toString());
        add(AfterExitHelper.FAILURE_FILE, failureFile.toString());
        return this;
    }

    AfterExit run(final IdeCommand command) {
        add(AfterExitHelper.FOLDER, command.folder.toString());
        for (String argument : command.command) {
            add(AfterExitHelper.RUN, argument);
        }
        return this;
    }

    private void add(final String key, final String value) {
        if (value.indexOf('\n') >= 0 || value.indexOf('\r') >= 0) throw new IllegalArgumentException("A line break in " + value);
        this.lines.add(key + "\t" + value);
    }

    /**
     * @param folder where the helper runs from. If that was DonCon's jar, the helper itself would keep it locked.
     */
    Process start(final Path javaHome, final Path folder, final Path log) throws IOException {
        String resource = AfterExitHelper.class.getName().replace('.', '/') + ".class";
        Path classFile = folder.resolve(resource);
        Files.createDirectories(classFile.getParent());
        try (InputStream in = AfterExitHelper.class.getClassLoader().getResourceAsStream(resource)) {
            Files.copy(in, classFile, StandardCopyOption.REPLACE_EXISTING);
        }

        Path java = javaHome.resolve("bin").resolve("javaw.exe");
        if (!Files.isRegularFile(java)) java = javaHome.resolve("bin").resolve("java");
        Process process = new ProcessBuilder(java.toString(), "-Xmx32m", "-cp", ".", AfterExitHelper.class.getName())
                .directory(folder.toFile())
                .redirectErrorStream(true)
                .redirectOutput(log.toFile())
                .start();

        // stays open: the helper takes its end for the end of this process
        Writer input = new BufferedWriter(new OutputStreamWriter(process.getOutputStream(), StandardCharsets.UTF_8));
        for (String line : this.lines) {
            input.write(line + "\n");
        }
        input.write(AfterExitHelper.GO + "\n");
        input.flush();
        return process;
    }
}
