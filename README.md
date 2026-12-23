<h1>DonCon</h1>
<img alt="DonCon" src="https://raw.githubusercontent.com/zhgzhg/DonCon/master/doncon-logo.svg?sanitize=true" />

> *The integrated terminal plugin for Arduino IDE [v1.8.x](https://github.com/arduino/Arduino)*

DonCon adds a terminal to the right side of Arduino IDE's code editor. Build tools, Git, or coding agents like
[Claude Code](https://claude.com/claude-code) and [OpenCode](https://opencode.ai) can run right next to the sketch they
work on, without leaving the IDE.

The name is a blend of the Italian _don_ and _console_: the boss of the consoles.

![Build Distribution Jar](https://github.com/zhgzhg/DonCon/workflows/Build%20Distribution%20Jar/badge.svg)

* __Real terminals__: full-screen programs, 24-bit colors, Unicode, mouse, clickable web links.
* __Tabs__: as many terminals as needed, in every editor window. They start in the sketch's folder.
* __Hiding isn't closing__: the programs keep running while the panel is hidden.
* __Resizable__: drag the left edge of the panel. Double click it to get the default width back.
* __Updates itself__: tells when there's a newer version, and installs it if you agree.
* __Independent of "Use external editor"__: the terminal works the same way whether the option is on or off.

<img alt="DonCon UI Screenshot" src="https://raw.githubusercontent.com/zhgzhg/doncon/master/doncon-sample-usage.png" />

How to Install
--------------

1. Download the "-dist" ZIP file from the [Releases](https://github.com/zhgzhg/DonCon/releases)' assets.
2. Unzip it inside **Arduino's installation directory** / **tools**, so that there is a **tools/DonCon/tool** directory with
   a JAR file inside. **tools/doncon/tool** works too, but no other name does.
3. Restart Arduino IDE

With [Drizzle](https://github.com/zhgzhg/Drizzle) a sketch can ask for DonCon by itself:

```
@ArduinoTool DonCon::(<0.1.0)::https://github.com/zhgzhg/DonCon/releases/download/0.1.0/doncon-0.1.0-dist.zip
```


How to Update
-------------

When there's a newer version, DonCon tells about it above the terminal, and with a dot on the __Terminal__ stripe while the
panel is hidden. __Install__ downloads it, and it replaces the old version once Arduino IDE closes, so nothing running in the
terminals gets interrupted. __Restart now__ does that right away.

DonCon asks GitHub about new versions at most once a day, when the IDE starts. To turn that off, set `doncon.update.check` to
`false`, or turn off __File → Preferences → Check for updates on startup__, which applies to the IDE's own updates too.
__Tools → DonCon → Check for Updates__ works in any case.

To update by hand, close the IDE, remove the old **tools/DonCon** directory, and install the new version as described above.


How to Use
----------

Click the __Terminal__ stripe at the right edge of the window, press `Alt+F12`, or use __Tools → DonCon__.

| Action                                  | Windows and Linux                        | macOS             |
|-------------------------------------------|------------------------------------------|-------------------|
| Go to the terminal / hide it            | `Alt+F12` or ``Ctrl+` ``                 | same              |
| New tab / close tab                     | `Ctrl+Shift+T` / `Ctrl+Shift+W`          | same              |
| Previous / next tab                     | `Ctrl+PgUp` / `Ctrl+PgDn`                | same              |
| Copy                                    | `Ctrl+Shift+C`, or `Ctrl+C` on Windows   | `Cmd+C`           |
| Paste                                   | `Ctrl+Shift+V`, or `Ctrl+V` on Windows   | `Cmd+V`           |
| Find                                    | `Ctrl+Shift+F`                           | `Cmd+F`           |
| Clear                                   | `Ctrl+Shift+K`                           | `Cmd+K`           |
| New line without submitting, _for agents_ | `Shift+Enter`                            | same              |

`Ctrl+C` copies only when there is selected text, and otherwise interrupts the running program as usual. All the other keys go
to the terminal while it has the focus, so for instance `Ctrl+W` won't close the editor's window.

The arrow button next to the tabs lists the installed shells, and changes the default one and the colors. Files dropped on
the terminal get their paths typed in.


Working with Coding Agents
--------------------------

Turn on __File → Preferences → Use external editor__ when a program in the terminal edits the sketch. Arduino IDE then
treats the files on the disk as the source of truth, and DonCon shows every change in the editor within a second or two.

> __Watch out:__ with the option turned off the IDE keeps its own copy of the opened sketch. It doesn't notice changes made by
> other programs, and __overwrites them__ the next time it saves the sketch, which __Verify / Upload__ may do too.


Settings
--------

They are in Arduino IDE's __preferences.txt__. Edit it only while the IDE isn't running.

| Preference            | Meaning                                                                                                          |
|-----------------------|------------------------------------------------------------------------------------------------------------------|
| `doncon.shell`        | The name of an installed shell, e.g. `Git Bash`, or a command line, e.g. `C:\msys64\usr\bin\bash.exe --login -i` |
| `doncon.font`         | Name, style and size, e.g. `JetBrains Mono,plain,13`. The size is the code editor's one by default               |
| `doncon.theme`        | `dark` or `light`                                                                                                |
| `doncon.width`        | The width of the panel in pixels; `0` for the default one                                                        |
| `doncon.visible`      | `true` to show the terminal when the IDE starts                                                                  |
| `doncon.bell`         | `true` to enable the terminal's bell                                                                             |
| `doncon.update.check` | `false` to stop checking for newer versions automatically                                                        |


Supported Systems
-----------------

Arduino IDE 1.8.x with the Java 8 it comes with. Arduino IDE 2.x has a different kind of plugins.

* __Windows__ 10 version 1809 or newer. The older ones work through a compatibility layer with fewer colors and symbols.
* __Linux__. If some symbols appear as boxes, there's no installed font having them. On Debian and Ubuntu
  `sudo apt install fonts-noto-core` adds the ones Claude Code uses, and `fonts-noto-cjk` the Chinese, Japanese and Korean
  characters.
* __macOS__ is supported by everything DonCon is built on, but hasn't been tried with the IDE yet. Reports are welcome.


How to Build
------------

JDK 8 is needed. The first command downloads Arduino IDE's libraries, and it's enough to run it once.

```
./mvnw com.googlecode.maven-download-plugin:download-maven-plugin:wget@install-arduino-libs
./mvnw package
```

The result is __target/doncon-*-with-deps.jar__. Put it in Arduino IDE's __tools/DonCon/tool__ directory.

Starting the IDE with `-Ddoncon.debug=true` in the `JAVA_TOOL_OPTIONS` environment variable shows the terminal's log
in the console.


Credits
-------

DonCon is based on [JediTerm](https://github.com/JetBrains/jediterm) and [pty4j](https://github.com/JetBrains/pty4j), the
terminal emulator and the pseudo terminal library of JetBrains' IDEs. JediTerm's sources are
[adapted to Java 8](src/jediterm/README.md). [THIRD-PARTY.txt](THIRD-PARTY.txt) lists all the libraries and their licenses.
