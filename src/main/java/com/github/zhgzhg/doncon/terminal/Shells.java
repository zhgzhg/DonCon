package com.github.zhgzhg.doncon.terminal;

import com.sun.jna.platform.win32.Advapi32Util;
import com.sun.jna.platform.win32.WinReg;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Finds the shells installed on this computer.
 */
public final class Shells {
    private static final String POWERSHELL_7 = "PowerShell 7";
    private static final String POWERSHELL = "PowerShell";
    private static final String COMMAND_PROMPT = "Command Prompt";
    private static final String GIT_BASH = "Git Bash";
    private static final String WSL = "WSL";
    private static final List<String> NAMES_ON_WINDOWS = Arrays.asList(POWERSHELL_7, POWERSHELL, COMMAND_PROMPT, GIT_BASH, WSL);

    private final Os os;
    private final Map<String, String> environment;
    private final Predicate<File> exists;

    public Shells() {
        this(Os.CURRENT, System.getenv(), File::isFile);
    }

    Shells(final Os os, final Map<String, String> environment, final Predicate<File> exists) {
        this.os = os;
        this.environment = environment;
        this.exists = exists;
    }

    /**
     * @return the installed shells; the first one is the most suitable default. Never empty.
     */
    public List<Shell> installed() {
        return this.os == Os.WINDOWS ? onWindows() : onUnix();
    }

    /**
     * @param preference the name of an installed shell, or a command line; may be null or empty
     */
    public Shell preferred(final String preference) {
        List<Shell> installed = installed();
        if (preference == null || preference.trim().isEmpty()) return installed.get(0);

        for (Shell shell : installed) {
            if (shell.name().equalsIgnoreCase(preference.trim())) return shell;
        }
        // it's one of ours that has been uninstalled. As a command, e.g. "PowerShell 7" would run PowerShell to print a 7
        if (this.os == Os.WINDOWS && NAMES_ON_WINDOWS.stream().anyMatch(preference.trim()::equalsIgnoreCase)) {
            return installed.get(0);
        }

        Shell custom = Shell.fromCommandLine(preference);
        return custom != null ? custom : installed.get(0);
    }

    private List<Shell> onWindows() {
        List<Shell> shells = new ArrayList<>();
        File system = windowsSystemFolder();

        File powerShell7 = firstExisting(onPath("pwsh.exe"), in(programFiles(), "PowerShell\\7\\pwsh.exe"));
        if (powerShell7 != null) shells.add(new Shell(POWERSHELL_7, powerShell7.getPath(), "-NoLogo"));

        File powerShell = firstExisting(new File(system, "WindowsPowerShell\\v1.0\\powershell.exe"));
        if (powerShell != null) shells.add(new Shell(POWERSHELL, powerShell.getPath(), "-NoLogo"));

        shells.add(new Shell(COMMAND_PROMPT, new File(system, "cmd.exe").getPath()));

        // git.exe is in Git's cmd folder. bash.exe on its own could be WSL's
        File git = onPath("git.exe");
        File gitFolder = git != null && git.getParentFile() != null ? git.getParentFile().getParentFile() : null;
        File gitBash = firstExisting(in(programFiles(), "Git\\bin\\bash.exe"),
                in(this.environment.get("LOCALAPPDATA"), "Programs\\Git\\bin\\bash.exe"),
                gitFolder != null ? new File(gitFolder, "bin\\bash.exe") : null);
        if (gitBash != null) shells.add(new Shell(GIT_BASH, gitBash.getPath(), "--login", "-i"));

        File wsl = firstExisting(new File(system, "wsl.exe"));
        if (wsl != null && hasWslDistribution()) shells.add(new Shell(WSL, wsl.getPath()));

        return shells;
    }

    /**
     * The IDE comes with 32-bit Java, for which 64-bit Windows replaces System32 with a folder of 32-bit programs, but
     * offers the real one under the name of Sysnative.
     */
    private File windowsSystemFolder() {
        String windows = this.environment.getOrDefault("SystemRoot", "C:\\Windows");
        return new File(windows, this.environment.containsKey("PROCESSOR_ARCHITEW6432") ? "Sysnative" : "System32");
    }

    private String programFiles() {
        String native64 = this.environment.get("ProgramW6432");
        return native64 != null ? native64 : this.environment.get("ProgramFiles");
    }

    private static boolean hasWslDistribution() {
        try {
            return Advapi32Util.registryKeyExists(WinReg.HKEY_CURRENT_USER, "Software\\Microsoft\\Windows\\CurrentVersion\\Lxss");
        } catch (RuntimeException | LinkageError e) {
            return false;
        }
    }

    private List<Shell> onUnix() {
        Map<String, Shell> shells = new LinkedHashMap<>(); // by name: /bin/bash and /usr/bin/bash are usually the same
        List<String> paths = new ArrayList<>();
        if (this.environment.get("SHELL") != null) paths.add(this.environment.get("SHELL"));
        if (this.os == Os.MACOS) paths.add("/bin/zsh");
        paths.add("/bin/bash");
        paths.addAll(listedInEtcShells());

        for (String path : paths) {
            File file = new File(path);
            String name = file.getName();
            if (!name.isEmpty() && !shells.containsKey(name) && this.exists.test(file)) shells.put(name, unixShell(name, path));
        }
        if (shells.isEmpty()) shells.put("sh", unixShell("sh", "/bin/sh"));
        return new ArrayList<>(shells.values());
    }

    private Shell unixShell(final String name, final String path) {
        // applications started from macOS' Finder don't get the user's PATH; login shells set it up
        return this.os == Os.MACOS ? new Shell(name, path, "-l") : new Shell(name, path);
    }

    private List<String> listedInEtcShells() {
        List<String> paths = new ArrayList<>();
        File list = new File("/etc/shells");
        if (!this.exists.test(list)) return paths;
        try {
            for (String line : Files.readAllLines(list.toPath(), StandardCharsets.UTF_8)) {
                String path = line.trim();
                // terminal multiplexers and restricted shells are listed there too
                if (path.startsWith("/") && !path.endsWith("/tmux") && !path.endsWith("/screen") && !path.endsWith("/rbash")) {
                    paths.add(path);
                }
            }
        } catch (IOException e) {
            return Collections.emptyList();
        }
        return paths;
    }

    private File onPath(final String program) {
        String path = this.environment.get("PATH");
        if (path == null) path = this.environment.get("Path");
        if (path == null) return null;

        for (String folder : path.split(this.os == Os.WINDOWS ? ";" : ":")) {
            if (folder.trim().isEmpty()) continue;
            File file = new File(folder.trim().replace("\"", ""), program);
            if (this.exists.test(file)) return file;
        }
        return null;
    }

    private static File in(final String folder, final String path) {
        return folder != null ? new File(folder, path) : null;
    }

    private File firstExisting(final File... files) {
        for (File file : files) {
            if (file != null && this.exists.test(file)) return file;
        }
        return null;
    }
}
