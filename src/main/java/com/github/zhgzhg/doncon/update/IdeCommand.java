package com.github.zhgzhg.doncon.update;

import com.github.zhgzhg.doncon.terminal.Os;
import processing.app.Base;

import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * How to start the IDE again: with its launcher if possible, or else with the same Java command.
 */
final class IdeCommand {
    final List<String> command;
    final Path folder;

    private IdeCommand(final List<String> command, final Path folder) {
        this.command = command;
        this.folder = folder;
    }

    static IdeCommand ofThisIde() {
        return of(Os.CURRENT, ideFolder(), System.console() != null, javaCommand());
    }

    /**
     * @param ideFolder the one with the IDE's lib folder
     * @param hasConsole whether it was started by arduino_debug.exe
     * @param javaCommand to use when there is no launcher
     */
    static IdeCommand of(final Os os, final Path ideFolder, final boolean hasConsole, final List<String> javaCommand) {
        switch (os) {
            case WINDOWS:
                Path exe = ideFolder.resolve(hasConsole ? "arduino_debug.exe" : "arduino.exe");
                // "start" gives arduino_debug.exe a console window, as when it's double-clicked. The quotes are for
                // paths with characters like &
                if (Files.isRegularFile(exe)) {
                    return new IdeCommand(Arrays.asList("cmd.exe", "/c", "start", "\"\"", "\"" + exe + "\""), ideFolder);
                }
                break;
            case MACOS:
                // Arduino.app/Contents/Java
                Path contents = ideFolder.getParent();
                Path app = contents != null ? contents.getParent() : null;
                if (app != null && app.toString().endsWith(".app")) {
                    return new IdeCommand(Arrays.asList("/usr/bin/open", app.toString()), app.getParent());
                }
                break;
            default:
                Path script = ideFolder.resolve("arduino");
                if (Files.isExecutable(script)) return new IdeCommand(Collections.singletonList(script.toString()), ideFolder);
        }
        return new IdeCommand(javaCommand, ideFolder);
    }

    private static Path ideFolder() {
        try {
            return Paths.get(Base.class.getProtectionDomain().getCodeSource().getLocation().toURI()).getParent().getParent();
        } catch (Exception e) {
            return Paths.get(System.getProperty("APP_DIR", System.getProperty("user.dir")));
        }
    }

    private static List<String> javaCommand() {
        List<String> command = new ArrayList<>();
        command.add(Paths.get(System.getProperty("java.home"), "bin", "java").toString());
        command.addAll(ManagementFactory.getRuntimeMXBean().getInputArguments());
        command.add("-cp");
        command.add(System.getProperty("java.class.path"));
        command.add(Base.class.getName());
        return command;
    }
}
