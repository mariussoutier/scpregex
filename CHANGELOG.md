# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Upgrading to 3.0
- JDK 17 is now the minimum for Scala 2.13 as well, not only for Scala 3. The library is compiled with `-release:17`, and CI runs the tests on JDK 17 and 21.
- Rename `getMatches` to `findAllIn` and `getCaptures` to `findCapturesIn`.
- Replace `Pregex.Either(...)` with `Choice(...)`.
- Invalid group names, group indexes, inline flags and numbers of repetitions now throw an `IllegalArgumentException` when the pattern is created. This matters if they come from user input.
- Incomplete raw patterns such as `Pregex.raw("(")` now throw a `PatternSyntaxException` when they are created.
- Replace your own implementations of `Pregex` with `Pregex.raw("...")`.
- Using a pattern with a `Backreference` to a group that doesn't exist now throws an `IllegalArgumentException`.
- An empty `Choice()` no longer matches anything. This matters if you build it from a list that can be empty.
- `Essentials.Email` no longer matches addresses with more than 64 characters before the `@`, or with a dot at its start or end or next to another dot.
- `Essentials.HttpUrl` no longer matches ports above 65535 or with leading zeros.
- `Essentials` now also find values within a longer text. If you use `findIn`, `findAllIn`, `split` or `replace` to check the whole input, use `matches` instead.
- `AnyLetter`, `AnyLowercaseLetter` and `AnyUppercaseLetter` now match all Unicode letters if `unicodeCharClass` is applied to them.

### Added
- **Character ranges**: `AnyBetween('a', 'f')` matches `[a-f]`, and `AnyButBetween('a', 'f')` matches `[^a-f]`. The first character must not come after the last one.
- **Operations on character classes**: `and` matches characters that are in both classes, and `except` those that are only in the first one, e.g. `AnyLetter.except(AnyFrom("aeiou"))`.
- **Typed matches**: `pattern.as[(Int, Option[String])]` converts the captured groups of each match, with `findIn`, `findAllIn` and as an extractor. A match that can't be converted is returned as a `DecodeError`. A type that doesn't fit the number of groups throws an `IllegalArgumentException` as soon as `as` is called. Use `GroupDecoder` and `MatchDecoder` for your own types.
- **Decoders for numbers, `Boolean`, `java.time`, `UUID` and `URI`**: For example, `Essentials.Date(isExtensible = true).as[LocalDate]` finds `2026-02-30`, but reports it as invalid.
- **`split` with a limit**: `split(text, -1)` keeps empty parts at the end, which `split(text)` drops. A positive limit is the maximum number of parts.
- **Strict compiler flags**: sbt-tpolecat enables more warnings and turns them into errors on both Scala versions.
- **Scalafmt**: `sbt "scalafmtAll; scalafmtSbt"` formats the code. CI checks the formatting.
- **Scalafix**: `sbt "scalafixAll --check"` rejects `var`, `null`, `return`, `while`, casts, mutable collections, getters, skipped tests, suppressed warnings, unfinished code and public members without an explicit type. It also runs in CI.

### Changed
- **`getMatches` and `getCaptures` are now called `findAllIn` and `findCapturesIn`**, to match `findIn`. They work as before.
- **`Essentials` find values within a text**: `Essentials.IPv4().findAllIn("from 10.0.0.1.")` now returns `10.0.0.1`. Previously the default patterns only matched the whole input, and with `isExtensible = true` they also find parts of invalid values, such as `192.168.1.25` in `192.168.1.256`. The default patterns now check the characters next to a match instead. `matches` and `isExtensible = true` work as before.
- **`Pregex` can't be extended outside of the library**: It is now an abstract class with a private constructor. Previously a custom pattern such as `EUR|USD` without a group compiled, but changed its meaning when it was combined with others. Use `Pregex.raw("EUR|USD")`, which is grouped automatically.
- **`Backreference` must refer to an existing group**: Otherwise, using the pattern throws an `IllegalArgumentException`. Previously `Backreference(2)` never matched if there was only one group, and `Backreference(11)` matched group 1 followed by the text `1`.
- **An empty `Choice()` never matches**, like `AnyFrom("")`. Previously it matched the empty text, so `Pregex("id=") + Choice(words.map(Pregex(_))*)` matched `id=` everywhere if there were no words.
- **`Essentials.Email` limits the part before the `@` to 64 characters**, as defined in RFC 5321. With `isExtensible = true`, only the last 64 characters of a longer one are matched.
- **Group names, group indexes and inline flags are validated**: `capture(name)`, `backref`, `NamedCapture`, `Backreference`, `NamedBackreference` and `InlineFlag` now throw an `IllegalArgumentException` for invalid values. Previously a name such as `"a>.*)|(?<b"` changed the pattern, and `Backreference(-1)` matched the text `-1`.
- **Raw patterns are validated**: `Pregex.raw` and `RawPregex` now throw a `PatternSyntaxException` if the value isn't a complete regex. Previously they failed on first use, or not at all: `Pregex.raw("a)(?:b") + "c"` matched `abc`.
- **Numbers of repetitions are validated**: `exactly`, `atLeast`, `atMost` and `atLeastAtMost` now throw an `IllegalArgumentException` for negative numbers, or if the minimum is greater than the maximum. Previously they threw a `PatternSyntaxException`, but only when the pattern was first used.
- **`unicodeCharClass` applies to letters**: `AnyLetter`, `AnyLowercaseLetter`, `AnyUppercaseLetter` and their negated versions now compile to `\p{Alpha}`, `\p{Lower}` and `\p{Upper}`. By default, they still only cover ASCII. Previously `AnyLetter.unicodeCharClass` didn't match `ü`, although `AnyWordChar.unicodeCharClass` did.
- **`|` between two character classes returns a `CharacterClass`** instead of a `Pregex`, so the result can be negated: `(AnyDigit | AnyFrom("ab")).negate`. The regex stays the same.
- **`|` adds branches to an existing `Choice`** instead of nesting it: `a | b | c` is now the same as `Choice(a, b, c)`.
- **`Essentials.HttpUrl` only matches ports from 1 to 65535**, without leading zeros.
- **`Essentials.Email` only matches single dots before the `@`**, and not at the start or end. Previously `..@example.com` matched.
- Documented the behavior of `MatchStart`, `MatchEnd` and `WordBoundary` at line breaks and non-ASCII letters, the numbering of groups in a lookbehind, and `Pattern.LITERAL`.
- Documented that groups which didn't take part in a match are `null` when a pattern is used as an extractor.
- Documented which repeated patterns can overflow the stack on long input and how to avoid it, and how to build a `Choice` from many words.

### Removed
- **`Pregex.Either`**: Use `Choice`, which does the same. It was deprecated since `1.1.0`.

### Fixed
- **Reference to a later group with several digits**: `Pregex("a").capture + Backreference(11)`, followed by ten more groups, now throws an `IllegalArgumentException`. Java read it as group 1 followed by the text `1`.
- **`toPattern` with combined flags**: `Backreference(1).toPattern(Pattern.LITERAL | Pattern.CASE_INSENSITIVE)` no longer throws an exception.
- **Stack overflow with many `|`**: Thousands of patterns can now be combined one by one with `|`.
- **Case of protocol and domain**: `Essentials.HttpUrl` ignores the case of `http://` and `www.`, and like `Essentials.Email` that of `xn--`. Previously `captureDomain = true` captured `WWW.google` in `https://WWW.google.com`.
- **Slow search in `Essentials.Email`**: Searching a long text without an `@` with `isExtensible = true` no longer takes quadratic time. Previously 50,000 letters took about 11 seconds.
- **Wrong text for a repeated capture**: `(AnyDigit.capture.oneOrMore + AnyDigit).findCapturesIn("12")` now returns `1` instead of `2`. The regex contained an extra group, `(?:(\d))+`, which Java doesn't handle correctly. This also works with `group`, `atomic`, flags or a `Choice` with a single branch around the capture. It can still report the wrong text if a capture is only a part of what is repeated, as in `(AnyDigit.capture + ",").oneOrMore`, or if it is in a raw pattern.

---

## [2.1.0] - 2026-12-28

### Added
- **Property-based tests**: ScalaCheck generates random patterns and texts, and compares the results with a simple reference matcher that doesn't use regular expressions.
- **Mutation testing**: `sbt stryker` runs Stryker4s, which changes the code in small ways and checks that a test fails. It also runs in CI, which fails if fewer than 90% of the changes are detected.

### Changed
- Upgraded Scala 3 from `3.3.9` to `3.9.0`, the current LTS version. Scala 3 projects now need Scala 3.9 and JDK 17 or later. Scala 2.13 projects are not affected.

---

## [2.0.0] - 2026-12-27

### Added
- **`replaceAll`**: Replaces all matches with a replacement that can refer to captured groups, such as `$1` or `${name}`.
- **Scala Steward**: A weekly GitHub Actions workflow opens pull requests for dependency updates. Scala 3 is pinned to the 3.3 LTS line.
- **CI**: A GitHub Actions workflow runs the tests for both Scala versions on pull requests and on pushes to `main`.
- **Dependabot**: Opens weekly pull requests for new versions of the GitHub Actions used in the workflows.

### Changed
- Upgraded `sbt` from `1.12.15` to `2.1.4` and `sbt-pgp` from `2.3.1` to `2.4.0`.
- Upgraded Scala 3 from `3.3.7` to `3.3.9`.
- **`nonGreedy` and `possessive` are only available on quantifiers**: `optional`, `oneOrMore`, `exactly` etc. now return the new type `Quantifier`, which has these methods. Calls on other patterns no longer compile. Previously `Pregex("abc").nonGreedy` made the `c` optional.
  - Call them directly after the quantifier: `AnyDigit.oneOrMore.nonGreedy.capture` instead of `AnyDigit.oneOrMore.capture.nonGreedy`.
  - For raw patterns, write the modifier into the regex: `Pregex.raw("a+?")`.
  - This breaks source and binary compatibility.
- **Only string literals are implicitly converted to `Pregex`**: This way `val p: Pregex = ":" + AnyDigit`, which is a plain `String` in Scala, no longer compiles. Previously it silently became literal text. Use `Pregex(":") + AnyDigit`.
  - Wrap other strings explicitly: `Choice(Pregex(separator), "-")`. Scala 3 also accepts variables and stable `val`s without the wrapper, Scala 2.13 doesn't.
- **`CharacterClass` is sealed**: A choice of character classes is now merged into one class, which requires every class to keep its meaning inside `[...]`. The compiler can't check that for custom implementations. Use `AnyFrom`, `Pregex.raw("[a-f]")` or implement `Pregex` instead.
- **`Any` is no longer a `CharacterClass`**: `.` is a literal dot inside `[...]`. `Any.negate`, which always threw an exception, no longer compiles.
- **Raw patterns are complete patterns**: `RawPregex` and `Pregex.raw` are now always grouped when combined with other patterns. This can affect existing code:
  - An inline flag only applies within the raw pattern. `Pregex.raw("(?i)") + "abc"` is now case-sensitive, use `Pregex("abc").ignoreCase` instead.
  - Fragments such as `Pregex.raw("(")` or `Pregex.raw("+")` can no longer be assembled into a regex.
  - In comments mode, a raw pattern whose last line has a comment must end with a line break: `Pregex.raw("(?x)a # note\n")`.
- **Flag modifiers are scoped**: `ignoreCase`, `multiline`, `dotall` and the other flag modifiers now compile to `(?i:...)` instead of `(?i)...`. Code that relied on a flag carrying over to later patterns needs to apply it to the whole pattern: `(a + b).ignoreCase` instead of `a.ignoreCase + b`.
  - Chained modifiers are combined into one group, such as `(?ims:...)`.
- **Stricter `Essentials`**:
  - `IPv4` only accepts octets from 0 to 255 without leading zeros.
  - `Date` and `Time` reject values that are out of range, such as `2026-13-01` or `24:00`. The length of the month is not checked.
  - `HttpUrl` and `Email` reject malformed domains such as `a..b.com` or `a-.com`, and domain parts longer than 63 characters, including the top-level domain.
  - The patterns always match the whole input, so `.multiline` no longer makes them match line by line. Use `isExtensible = true` with `MatchStart` and `MatchEnd` for that.
- **`Essentials.HttpUrl` accepts more URLs**: Any top-level domain, domain names with fewer than three characters, and an optional port, path, query and fragment.
- **`replace` inserts the replacement literally**: `$` and `\` no longer have a special meaning, as in `String.replace`. Previously `"$5"` threw an exception and backslashes were removed. Use the new `replaceAll` to insert captured groups: with `replace`, `$1` is now inserted as text.
- Documented what custom `Pregex` implementations must return from `regex`.

### Removed
- **`toRegex(flags)` and `r(flags)`**: Use the flag modifiers instead, e.g. `p.ignoreCase.multiline.toRegex`. The methods silently ignored `Pattern.LITERAL` and `Pattern.CANON_EQ`, which are still supported by `toPattern(flags)`.
- **`RegexLiteral`**: Use `RawPregex` or `Pregex.raw`, which do the same. The name suggested escaped text like `Literal`.
- `PregexStringOps`: Its `+` was never used, because `String` has its own.

### Fixed
- **Empty branch in `|`**: `p | ""` now matches `p` or nothing, like `Choice(p, "")`. Previously the empty branch was silently dropped.
- **Trailing newline in `Essentials`**: `findIn`, `getMatches` etc. no longer accept a line break after the value.
- **Stack overflow on long input**: A choice of character classes, such as `AnyLetter | AnyDigit`, now compiles to a single class. Previously, repeating it threw a `StackOverflowError` on long input, for example in `Essentials.Email` with several thousand characters.
- **Special characters in `AnyFrom` and `AnyButFrom`**: `&&` is now matched literally instead of as a set intersection, and whitespace and `#` work together with `.comments`.
- **Empty character sets**: `AnyFrom("")` now never matches and `AnyButFrom("")` matches every character, including line breaks. Previously both threw a `PatternSyntaxException`.
- **String literal `|` pattern**: `"a" | AnyDigit` now compiles on Scala 2.13. Previously the conversion was ambiguous.
- **Leaking flags**: Flag modifiers no longer affect patterns that are added afterwards. Previously `Pregex("a").ignoreCase + "b"` also matched `aB`.
- **Flags on a `Choice`**: `(a | b).ignoreCase + "c"` now requires `c` after either branch. Previously it also matched `a` alone.
- **Alternations in raw patterns**: `Pregex.raw("a|b") + "c"` now matches `ac` or `bc`. Previously it matched `a` or `bc`. Lookarounds on raw alternations are fixed as well.
- **Lookarounds on a `Choice`**: `followedBy`, `notFollowedBy`, `precededBy` and `notPrecededBy` now apply to every branch. Previously `(a | b).followedBy(x)` only checked the last branch, and `(a | b).precededBy(x)` only the first.

---

## [1.1.2] - 2026-12-23

### Changed
- **Moved to GitHub**: The repository is now hosted at https://github.com/mariussoutier/scpregex. Updated the project metadata and the dependency instructions in `README.md`.
- **Agent Instructions**: Moved to a tool-neutral `AGENTS.md` in the project root, replacing `.junie/AGENTS.md` and the `GEMINI.md` symlink.
- **Maven Central**: Releases are now published to Maven Central, so no extra resolver or credentials are needed.
- Upgraded `sbt` from `1.12.13` to `1.12.15`.

---

## [1.1.1] - 2026-07-31

### Changed
- First version published to GitHub Packages. No library code changes since 1.1.0.

---

## [1.1.0] - 2026-07-01

### Added
- **Fluent Inline Flag Modifiers**: Support for fluent modifier methods directly on any `Pregex` instance:
  - `ignoreCase` (`(?i)`)
  - `multiline` (`(?m)`)
  - `dotall` (`(?s)`)
  - `unicodeCase` (`(?u)`)
  - `comments` (`(?x)`)
  - `unicodeCharClass` (`(?U)`)
  - `unixLines` (`(?d)`)
  - *Smart combination*: Multiple/nested flag modifiers are combined and optimized into a single block (e.g., `.ignoreCase.multiline` compiles to `(?im)`).
- **Raw & Escape-Free Regex Constructors**: Added `RawPregex`, `RegexLiteral`, and the `Pregex.raw` companion helper to allow embedding of raw metacharacters or pre-existing regex strings without safe character escaping.
- **Regex Compilation with JVM Flags**: Added overloaded `.toRegex(...)`, `.r(...)`, and `.toPattern(...)` methods that accept `java.util.regex.Pattern` flags as varargs (e.g., `Pattern.CASE_INSENSITIVE`), dynamically mapping them into inline flags or passing them directly to JVM compilation.

### Changed
- Upgraded `sbt` build tool version from `1.12.9` to `1.12.13`.

---

## [1.0.1] - 2026-06-02

### Added
- **Scala Pattern Matching Support**: Implemented `unapplySeq` on the `Pregex` trait, allowing seamless regex group extraction inside native Scala `match` expressions.
- **AI/Agent Integration Guidance**: Added a dedicated "For Coding Agents" section in the documentation detailing common pitfalls, symbol shadowing, and library imports.
- **Cheat Sheet**: Integrated a comprehensive regex-to-scpregex cheat sheet within the `README.md` for rapid DSL referencing.

### Changed
- **DSL Safety (Renamed Either to Choice)**: Renamed the internal `Either` class/constructor to `Choice` to eliminate naming collisions and symbol shadowing with Scala's native standard library `scala.util.Either`.
- **Dependency Publishing**: Updated repository and dependency instructions in `README.md` to reference the Codeberg Maven repository for version `1.0.1`.

### Deprecated
- `Pregex.Either` is now officially deprecated in favor of `Choice`.

---

## [1.0.0] - 2026-05-01

### Added
- **Initial Release**: Port of PRegEx to Scala, cross-compiled for **Scala 2.13** and **Scala 3**.
- **Type-Safe Composable DSL**: Composable builders for regular expressions via classes and mathematical operators (`+` for concatenation, `|` for alternation).
- **Predefined Character Classes**: Built-in support for standard character classes including `AnyDigit`, `AnyWordChar`, `AnyLetter`, `AnyLowercaseLetter`, `AnyUppercaseLetter`, `AnyWhitespace`, and custom character matching via `AnyFrom(...)` / `AnyButFrom(...)`.
- **Boundary & Assertion Support**: Predefined boundaries (`MatchStart`/`MatchEnd`, `InputStart`/`InputEnd`, `WordBoundary`/`NonWordBoundary`) and lookaheads/lookbehinds (`followedBy`, `notFollowedBy`, `precededBy`, `notPrecededBy`).
- **Capturing Groups & References**: Support for named/unnamed capturing groups (`capture`/`group`/`atomic`) and backreferences (`backref`).
- **Standard Library Interoperability**: Seamless conversions to standard `java.util.regex.Pattern` or `scala.util.matching.Regex`.
- **Predefined Essentials Utilities**: Standard regular expressions ready out-of-the-box (in `com.mariussoutier.scpregex.meta.Essentials`) covering `IPv4`, `HttpUrl`, `Email`, `HexColor`, `Date`, `Time`, and `Uuid`.
