package com.github.zhgzhg.doncon.terminal;

import org.junit.jupiter.api.Test;

import java.io.File;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class ShellsTest {
    private final Map<String, String> environment = new HashMap<>();
    private final Set<File> files = new HashSet<>();

    @Test
    void splitsCommandLines() {
        assertEquals(Arrays.asList("a", "b c", "", "d'e"), Shell.split("  a \"b c\"   '' \"d'e\" "));
        assertEquals(Arrays.asList("C:\\Program Files\\x.exe", "-i"), Shell.split("\"C:\\Program Files\\x.exe\" -i"));
        assertNull(Shell.fromCommandLine("  "));
        assertEquals("bash.exe", Shell.fromCommandLine("\"C:\\Program Files\\Git\\bin\\bash.exe\" -i").name());
        assertEquals("fish", Shell.fromCommandLine("/usr/bin/fish").name());
    }

    @Test
    void uses64BitShellsFrom32BitJava() {
        environment.put("SystemRoot", "C:\\Windows");
        environment.put("PROCESSOR_ARCHITEW6432", "AMD64");
        existing("C:\\Windows/Sysnative/WindowsPowerShell\\v1.0\\powershell.exe");
        List<Shell> shells = shells(Os.WINDOWS).installed();

        assertEquals("PowerShell", shells.get(0).name());
        assertTrue(shells.stream().allMatch(shell -> shell.command().get(0).contains("Sysnative")), shells::toString);
    }

    @Test
    void usesTheSystemFolderFromNativeJava() {
        environment.put("SystemRoot", "C:\\Windows");
        assertEquals(Collections.singletonList("Command Prompt"), names(shells(Os.WINDOWS).installed()));
        assertEquals(new File("C:\\Windows/System32/cmd.exe").getPath(), shells(Os.WINDOWS).installed().get(0).command().get(0));
    }

    @Test
    void prefersTheUsersShellOnUnix() {
        environment.put("SHELL", "/usr/bin/fish");
        existing("/usr/bin/fish");
        existing("/bin/bash");
        assertEquals(Arrays.asList("fish", "bash"), names(shells(Os.UNIX).installed()));
        assertEquals(Collections.singletonList("/usr/bin/fish"), shells(Os.UNIX).installed().get(0).command());
        assertEquals(Arrays.asList("/usr/bin/fish", "-l"), shells(Os.MACOS).installed().get(0).command());
    }

    @Test
    void alwaysOffersAShellOnUnix() {
        assertEquals(Collections.singletonList("sh"), names(shells(Os.UNIX).installed()));
    }

    @Test
    void respectsThePreference() {
        existing("/bin/bash");
        existing("/bin/zsh");
        environment.put("SHELL", "/bin/zsh");
        Shells shells = shells(Os.UNIX);

        assertEquals("zsh", shells.preferred(null).name());
        assertEquals("zsh", shells.preferred(" ").name());
        assertEquals("bash", shells.preferred("Bash").name());
        assertEquals(Arrays.asList("/opt/my shell", "-x"), shells.preferred("'/opt/my shell' -x").command());
    }

    @Test
    void doesNotRunTheNameOfAnUninstalledShell() {
        environment.put("SystemRoot", "C:\\Windows");
        Shells shells = shells(Os.WINDOWS);
        assertEquals("Command Prompt", shells.preferred("PowerShell 7").name());
        assertEquals("Command Prompt", shells.preferred(" git bash").name());
        assertEquals(Arrays.asList("PowerShell", "-NoProfile"), shells.preferred("PowerShell -NoProfile").command());
    }

    @Test
    void writesPathsTheWayTheShellReadsThem() {
        Shell cmd = new Shell("", "C:\\Windows\\System32\\cmd.exe");
        Shell powerShell = new Shell("", "C:\\Program Files\\PowerShell\\7\\pwsh.exe", "-NoLogo");
        Shell gitBash = new Shell("", "C:\\Program Files\\Git\\bin\\bash.exe", "--login", "-i");
        Shell wsl = new Shell("", "C:\\Windows\\Sysnative\\wsl.exe");
        Shell zsh = new Shell("", "/bin/zsh", "-l");

        String plain = "C:\\Users\\me\\file.txt";
        assertEquals(plain, cmd.argument(plain));
        assertEquals(plain, powerShell.argument(plain));
        assertEquals("C:/Users/me/file.txt", gitBash.argument(plain));
        assertEquals("/mnt/c/Users/me/file.txt", wsl.argument(plain));

        String special = "D:\\it's $5 & more.txt";
        assertEquals("\"D:\\it's $5 & more.txt\"", cmd.argument(special));
        assertEquals("'D:\\it''s $5 & more.txt'", powerShell.argument(special));
        assertEquals("\"D:\\my file.txt\"", powerShell.argument("D:\\my file.txt"));
        assertEquals("'D:/it'\\''s $5 & more.txt'", gitBash.argument(special));
        assertEquals("'/mnt/d/it'\\''s $5 & more.txt'", wsl.argument(special));

        String inWsl = "\\\\wsl.localhost\\Ubuntu-24.04\\home\\me\\a.txt";
        assertEquals("/home/me/a.txt", wsl.argument(inWsl));
        assertEquals("//wsl.localhost/Ubuntu-24.04/home/me/a.txt", gitBash.argument(inWsl));

        assertEquals("/home/me/file.txt", zsh.argument("/home/me/file.txt"));
        assertEquals("'/home/me/it'\\''s a\\b.txt'", zsh.argument("/home/me/it's a\\b.txt"));
    }

    private void existing(final String path) {
        this.files.add(new File(path));
    }

    private Shells shells(final Os os) {
        return new Shells(os, this.environment, this.files::contains);
    }

    private static List<String> names(final List<Shell> shells) {
        // whether WSL is offered depends on the actual computer
        return shells.stream().map(Shell::name).filter(name -> !"WSL".equals(name)).collect(Collectors.toList());
    }
}
