package com.github.zhgzhg.doncon.terminal;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A program to run in a terminal.
 */
public final class Shell {
    private static final Pattern WINDOWS_PATH = Pattern.compile("(?s)(?:[A-Za-z]:\\\\|\\\\\\\\).*");
    private static final Pattern WSL_PATH = Pattern.compile("(?is)\\\\\\\\wsl(?:\\.localhost|\\$)\\\\[^\\\\]+(\\\\.*)");
    private static final Pattern UNIX_SHELL = Pattern.compile("(?:ba|z|da|k|fi|a|c|tc)?sh");

    private final String name;
    private final List<String> command;

    public Shell(final String name, final String... command) {
        this(name, Arrays.asList(command));
    }

    public Shell(final String name, final List<String> command) {
        if (command.isEmpty()) throw new IllegalArgumentException("No command for " + name);
        this.name = name;
        this.command = Collections.unmodifiableList(new ArrayList<>(command));
    }

    /**
     * @param commandLine the program and its arguments, separated by spaces. The ones with spaces have to be quoted.
     * @return null if there's nothing to run
     */
    public static Shell fromCommandLine(final String commandLine) {
        List<String> command = split(commandLine);
        if (command.isEmpty()) return null;

        String name = fileName(command.get(0));
        return new Shell(name.isEmpty() ? command.get(0) : name, command);
    }

    private static String fileName(final String path) {
        return path.substring(Math.max(path.lastIndexOf('/'), path.lastIndexOf('\\')) + 1);
    }

    /**
     * @param path a full one
     * @return the path as it has to be typed in this shell
     */
    public String argument(final String path) {
        String program = fileName(this.command.get(0)).toLowerCase(Locale.ROOT).replaceFirst("\\.exe$", "");
        if (program.equals("powershell") || program.equals("pwsh")) {
            if (path.matches("[\\w:./\\\\-]+")) return path;
            return path.matches("(?s).*[$`\"].*") ? "'" + path.replace("'", "''") + "'" : '"' + path + '"';
        }

        String unixPath = path;
        if (WINDOWS_PATH.matcher(path).matches()) {
            boolean isWsl = program.equals("wsl");
            if (!isWsl && !UNIX_SHELL.matcher(program).matches()) return path.matches("[\\w:.\\\\-]+") ? path : '"' + path + '"';

            Matcher wslPath = WSL_PATH.matcher(path);
            if (isWsl && wslPath.matches()) unixPath = wslPath.group(1);
            else if (isWsl && path.charAt(1) == ':') unixPath = "/mnt/" + Character.toLowerCase(path.charAt(0)) + path.substring(2);
            unixPath = unixPath.replace('\\', '/');
        }
        return unixPath.matches("[\\w:./-]+") ? unixPath : "'" + unixPath.replace("'", "'\\''") + "'";
    }

    static List<String> split(final String commandLine) {
        List<String> parts = new ArrayList<>();
        StringBuilder part = new StringBuilder();
        char quote = 0;
        boolean started = false;

        for (char c : commandLine.toCharArray()) {
            if (quote != 0) {
                if (c == quote) quote = 0;
                else part.append(c);
            } else if (c == '"' || c == '\'') {
                quote = c;
                started = true;
            } else if (Character.isWhitespace(c)) {
                if (started) parts.add(part.toString());
                part.setLength(0);
                started = false;
            } else {
                part.append(c);
                started = true;
            }
        }
        if (started) parts.add(part.toString());
        return parts;
    }

    public String name() {
        return this.name;
    }

    public List<String> command() {
        return this.command;
    }

    @Override
    public String toString() {
        return this.name + " " + this.command;
    }
}
