JediTerm for Java 8
===================

The sources of the `core` and `ui` modules of [JediTerm](https://github.com/JetBrains/jediterm) 3.76, commit
`1b354a63f9845aee3474b0749af0a62e406f0076`. JediTerm is the terminal emulator of JetBrains' IDEs. It's dual-licensed under
LGPL 3 and Apache License 2.0, and is used here under the latter; see `THIRD-PARTY.txt`.

Why are the sources here?
-------------------------

Arduino IDE 1.x comes with Java 8, while JediTerm's releases need Java 11 or newer. The last ones entirely built for
Java 8 are from 2021, and lack a lot of what today's terminal programs, such as Claude Code, rely on. The code itself
needs very little from the newer Java, though.

What is changed
---------------

* `com/jediterm/core/compatibility/Java8.java` is added. It stands in for the few newer library methods in use: `List.of`,
  `Map.entry`, `Map.ofEntries`, `Objects.requireNonNullElse`, `String.repeat` and `String.stripTrailing`.
* The calls to these methods go to `Java8`, `var` is replaced with the actual types, and
  `@Deprecated(forRemoval = true)` with `@Deprecated`.
* `TerminalPanel.java`: underlines are drawn inside their own row, as with some fonts the next row used to cover them. Pasting
  has a method of its own, `paste`, and two methods are `protected`, so that DonCon can use them. All of these are marked
  with a `DonCon:` comment.

Nothing else differs, except for some line ends.

How to update
-------------

1. Find what's changed here by comparing with the commit above.
2. Replace the sources with the ones in the new version's `core/src` and `ui/src`, and repeat the changes. The compiler of
   JDK 8 points out every place needing one.
3. Run JediTerm's own tests (`core/tests` and `ui/tests`) on the result. They have to be compiled together with these
   sources, because they use Kotlin's `internal` members. All the 263 tests of version 3.76 pass.
4. Update the version and the commit here, and in `THIRD-PARTY.txt`.
