package com.github.zhgzhg.doncon.terminal;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The environment variables of the programs in the terminal: the IDE's, without what is specific to the IDE itself.
 */
public final class TerminalEnvironment {
    private TerminalEnvironment() {}

    /**
     * @param ideHome the IDE's installation folder; null if unknown
     */
    public static Map<String, String> create(final Map<String, String> ideEnvironment, final File ideHome, final Os os,
            final String version) {

        Map<String, String> environment = new HashMap<>(ideEnvironment);
        if (os == Os.UNIX && ideHome != null) {
            // set by the IDE's launcher script; its Java would replace the user's one in the terminal
            for (String variable : new String[] { "PATH", "LD_LIBRARY_PATH", "CLASSPATH" }) {
                removePathsWithin(ideHome, variable, environment);
            }
            if ("".equals(environment.get("JAVA_TOOL_OPTIONS"))) environment.remove("JAVA_TOOL_OPTIONS");
        }
        if (os == Os.MACOS && !environment.containsKey("LANG") && !environment.containsKey("LC_ALL")) {
            environment.putIfAbsent("LC_CTYPE", "UTF-8"); // applications started from Finder have no locale
        }

        // set when Claude Code has started the IDE. In the terminal it would refuse to run "inside of another session"
        environment.remove("CLAUDECODE");

        environment.put("TERM", "xterm-256color");
        environment.put("COLORTERM", "truecolor");
        environment.put("TERM_PROGRAM", "doncon");
        environment.put("TERM_PROGRAM_VERSION", version);
        return environment;
    }

    private static void removePathsWithin(final File folder, final String variable, final Map<String, String> environment) {
        String value = environment.get(variable);
        if (value == null) return;

        String prefix = folder.getPath() + '/';
        List<String> kept = new ArrayList<>();
        for (String path : value.split(":")) {
            if (!path.isEmpty() && !path.startsWith(prefix)) kept.add(path);
        }
        if (kept.isEmpty()) environment.remove(variable);
        else environment.put(variable, String.join(":", kept));
    }
}
