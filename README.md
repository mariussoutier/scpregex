# scpregex

A human-readable, programmable regular expression library for Scala. Ported from the Python [PRegEx](https://github.com/manoss96/pregex) library.

`scpregex` allows you to construct complex regular expressions using a fluent, type-safe API, making your patterns easier to read, write, and maintain.

**AI note:** This library was developed using coding agents. Most of the code was written with Google Gemini; Claude helped with the move to GitHub and publishing.

## Features

- **Human-Readable API**: Use English-like names for regex components instead of cryptic symbols.
- **Type-Safe**: Leverage Scala's type system to build patterns.
- **Composable**: Combine small patterns into larger ones using operators.
- **Cross-Compiled**: Supports Scala 2.13 and Scala 3.9+ (LTS). Both need JDK 17 or later.
- **No Dependencies**: Built on top of the standard `java.util.regex` engine.

## Installation

Add the following to your `build.sbt`:

```scala
libraryDependencies += "com.mariussoutier" %% "scpregex" % "2.1.0"
```

## Quick Start

The main entry point for the library is `com.mariussoutier.scpregex.core.Pregex`. To enable the DSL and implicit conversions (like `String` to `Pregex`), you should import:

```scala
import com.mariussoutier.scpregex.core._
import com.mariussoutier.scpregex.core.Pregex._
```

### Basic Example

```scala
// Define a pattern for an email address
val user = (AnyLetter | AnyDigit | AnyFrom("._%+-")).oneOrMore
val domain = (AnyLetter | AnyDigit | AnyFrom(".-")).oneOrMore
val tld = AnyLetter.atLeast(2)

val emailPattern = user + "@" + domain + "." + tld

val text = "Contact us at support@example.com"
val matches = emailPattern.findAllIn(text)
// matches: List("support@example.com")
```

## Cheat Sheet (Regex to scpregex)

| Category | Regex | scpregex | Description |
|----------|-------|----------|-------------|
| **Basics** | `.` | `Any` | Any character |
| | `abc` | `Literal("abc")` or `"abc"` | Literal string |
| | `a\|b` | `a \| b` or `Choice(a, b)` | Alternation (OR) |
| | `ab` | `a + b` | Concatenation |
| **Classes** | `\d` / `\D` | `AnyDigit` / `AnyButDigit` | Digits |
| | `\w` / `\W` | `AnyWordChar` / `AnyButWordChar` | Word characters |
| | `\s` / `\S` | `AnyWhitespace` / `AnyButWhitespace` | Whitespace |
| | `[a-z]` or `\p{Lower}` | `AnyLowercaseLetter` | Lowercase |
| | `[A-Z]` or `\p{Upper}` | `AnyUppercaseLetter` | Uppercase |
| | `[a-zA-Z]` or `\p{Alpha}` | `AnyLetter` | Any letter |
| | `[abc]` | `AnyFrom("abc")` | Character set |
| | `[^abc]` | `AnyButFrom("abc")` | Negated set |
| | `[a-f]` | `AnyBetween('a', 'f')` | Character range |
| | `[^a-f]` | `AnyButBetween('a', 'f')` | Negated range |
| | `[\d[a-f]]` | `AnyDigit \| AnyBetween('a', 'f')` | Union |
| | `[\w&&\D]` | `AnyWordChar.and(AnyButDigit)` | Intersection |
| | `[\w&&[^abc]]` | `AnyWordChar.except(AnyFrom("abc"))` | Difference |
| **Quantifiers** | `?` | `.optional` | 0 or 1 |
| | `+` | `.oneOrMore` | 1 or more |
| | `*` | `.zeroOrMore` | 0 or more |
| | `{n}` | `.exactly(n)` | Exactly n times |
| | `{n,}` | `.atLeast(n)` | At least n times |
| | `{n,m}` | `.atLeastAtMost(n, m)` | Between n and m times |
| **Groups** | `(...)` | `.capture` or `Capture(...)` | Capturing group |
| | `(?<n>...)` | `.capture("n")` | Named capture |
| | `(?:...)` | `.group` or `Group(...)` | Non-capturing group |
| | `\1` | `Backreference(1)` | Backreference |
| **Assertions**| `^` / `$` | `MatchStart` / `MatchEnd` | Line start/end |
| | `\A` / `\z` | `InputStart` / `InputEnd` | String start/end |
| | `\b` / `\B` | `WordBoundary` / `NonWordBoundary` | Word boundaries |
| | `(?=...)` | `.followedBy(...)` | Positive lookahead |
| | `(?!...)` | `.notFollowedBy(...)` | Negative lookahead |
| | `(?<=...)` | `.precededBy(...)` | Positive lookbehind |
| | `(?<!...)` | `.notPrecededBy(...)` | Negative lookbehind |
| **Modifiers** | `(?i:...)` | `pattern.ignoreCase` | Case-insensitive matching |
| | `(?m:...)` | `pattern.multiline` | Multiline mode |
| | `(?s:...)` | `pattern.dotall` | Dotall mode (single-line) |
| | `(?iu:...)` | `pattern.ignoreCase.unicodeCase` | Case-insensitive matching of all letters, such as `ü` |
| | `(?x:...)` | `pattern.comments` | Comments mode |
| | `(?U:...)` | `pattern.unicodeCharClass` | Unicode character class mode |
| | `(?d:...)` | `pattern.unixLines` | Unix lines mode |

## Documentation

### Core Concepts

The library provides classes that correspond to standard regex tokens. All core classes are located in `com.mariussoutier.scpregex.core`.

#### Character Classes

| Class | Regex | Description |
|-------|-------|-------------|
| `AnyDigit` | `\d` | Any numeric character |
| `AnyLetter` | `\p{Alpha}` | Any ASCII letter |
| `AnyLowercaseLetter` | `\p{Lower}` | Any lowercase ASCII letter |
| `AnyUppercaseLetter` | `\p{Upper}` | Any uppercase ASCII letter |
| `AnyWhitespace` | `\s` | Any whitespace character |
| `AnyFrom("abc")` | `[abc]` | Any character from the provided string |
| `AnyBetween('a', 'f')` | `[a-f]` | Any character from the first to the last one, including both |
| `Any` | `.` | Any character (except newline) |

All of them except `Any` have a negated version (e.g., `AnyButDigit`, `AnyButWhitespace`), also available as `.negate`.

The predefined classes only cover ASCII. Add `.unicodeCharClass` to include all of Unicode: `AnyLetter.unicodeCharClass` matches `ü`.

Combine character classes to define your own. The result is a character class again, so you can combine or negate it further:

```scala
val hexDigit = AnyDigit | AnyBetween('a', 'f') | AnyBetween('A', 'F')
val noHexDigit = hexDigit.negate
val consonant = AnyLetter.except(AnyFrom("aeiouAEIOU"))
val nonDigitWordChar = AnyWordChar.and(AnyButDigit)
```

A choice between character classes is merged into a single class: `AnyLetter | AnyDigit` becomes `[\p{Alpha}\d]`. This keeps repetitions such as `(AnyLetter | AnyDigit).oneOrMore` safe on long input.

`CharacterClass` is sealed, because merging only works if a class keeps its meaning inside `[...]`. The compiler can't check that for custom classes, and a violation would silently match the wrong text. For anything that the operations above don't cover, use a raw pattern such as `Pregex.raw("\\p{Sc}")`.

#### Quantifiers

You can apply quantifiers to any `Pregex` instance:

- `pattern.optional`: `?` (0 or 1)
- `pattern.oneOrMore`: `+` (1 or more)
- `pattern.zeroOrMore`: `*` (0 or more)
- `pattern.exactly(n)`: `{n}`
- `pattern.atLeast(n)`: `{n,}`
- `pattern.atMost(n)`: `{0,n}`
- `pattern.atLeastAtMost(n, m)`: `{n,m}`

Negative numbers, and a minimum greater than the maximum, throw an `IllegalArgumentException`.

> **Note:** Java repeats some patterns recursively, so they can throw a `StackOverflowError` on inputs of several thousand characters. This affects a repeated pattern that contains an alternation, such as `(Pregex("ab") | AnyDigit).oneOrMore`, or a part of variable length, such as `(AnyLetter.oneOrMore + ",").oneOrMore`.
>
> - Limit the input length if it is untrusted. `Try` and `NonFatal` don't catch a `StackOverflowError`.
> - Make the outer quantifier possessive if the pattern doesn't rely on backtracking: `(Pregex("ab") | AnyDigit).oneOrMore.possessive`. It never gives a repetition back, so `(Pregex("ab") | AnyDigit).oneOrMore.possessive + "ab"` never matches. `.atomic` doesn't prevent the overflow.
> - Choices that only consist of character classes are not affected. Raw patterns are not merged, so prefer `AnyBetween('a', 'f') | AnyDigit` to `Pregex.raw("[a-f]") | AnyDigit`.

Quantifiers are greedy by default. Change that directly after the quantifier:

- `quantifier.nonGreedy`: `?` (match as little as possible), e.g. `Any.zeroOrMore.nonGreedy` for `.*?`
- `quantifier.possessive`: `+` (match as much as possible, without backtracking), e.g. `Any.zeroOrMore.possessive` for `.*+`

Calling them on anything else, such as `Pregex("abc").nonGreedy`, doesn't compile.

#### Assertions

- `MatchStart`: `^`
- `MatchEnd`: `$`. Also matches before a line break at the end of the text, use `InputEnd` to avoid that.
- `WordBoundary`: `\b`. Only ASCII letters, digits and `_` belong to a word, unless you apply `.unicodeCharClass`. Before Java 19, other letters always do.
- `pattern.followedBy(assertion)`: `(?=...)` (Positive Lookahead)
- `pattern.notFollowedBy(assertion)`: `(?!...)` (Negative Lookahead)
- `pattern.precededBy(assertion)`: `(?<=...)` (Positive Lookbehind)
- `pattern.notPrecededBy(assertion)`: `(?<!...)` (Negative Lookbehind)

Groups in a lookbehind are numbered before those of the pattern, because the lookbehind comes first in the regex.

Java needs a maximum length for a lookbehind, so set a limit instead of using `oneOrMore`, `zeroOrMore` or `atLeast`:

```scala
Pregex("a").precededBy(Pregex("x") + AnyDigit.atLeastAtMost(1, 20)) // (?<=\Qx\E(?:\d){1,20})\Qa\E
```

> **Note:** The compiler can't check this:
>
> - Without a limit, Java usually throws a `PatternSyntaxException` when the pattern is first used. But it **silently misses matches** in some cases, such as `AnyDigit.oneOrMore + "x" + AnyDigit.oneOrMore` or `(AnyDigit.oneOrMore + "x") | "y"`.
> - You don't need repetitions at the start: `precededBy(AnyDigit)` finds the same matches as `precededBy(AnyDigit.oneOrMore)`, and is much faster on long text.
> - Java also rejects backreferences, and most repetitions of an alternation or of a part of variable length, such as `Pregex("x") + (Pregex("ab") | "c").atMost(3)`. Match the text before with a normal pattern instead, and capture the part you need.
> - Java counts an emoji, or any other character above `U+FFFF`, as two characters. If a character class or `Any` has to match one, `precededBy` can miss matches and `notPrecededBy` can find wrong ones. Add an emoji that is repeated zero times to avoid this: `precededBy(Pregex("x") + Any + Pregex("😀").exactly(0))`.

#### Groups

- `pattern.capture`: `(...)` (Capturing group)
- `pattern.group`: `(?:...)` (Non-capturing group)
- `Backreference(1)`: `\1` (the text of the first group)
- `NamedBackreference("n")`: `\k<n>` (the text of the group `n`)

The index of a `Backreference` counts all groups of the complete pattern, so it can refer to a different group after you combine the pattern with others. A named group doesn't have this problem:

```scala
val twice = AnyLetter.capture + Backreference(1)
twice.matches("aa")                       // true
(AnyDigit.capture + twice).matches("1aa") // false, because group 1 is now the digit

val named = AnyLetter.capture("letter") + NamedBackreference("letter")
(AnyDigit.capture + named).matches("1aa") // true
```

A `Backreference` to a group that doesn't exist throws an `IllegalArgumentException` when the complete pattern is used. So does an index from 10 if the group comes after the reference, because Java would read `\11` as group 1 followed by the text `1`.

### Operators and DSL

`scpregex` provides a DSL for combining patterns:

- `+`: Concatenate two patterns or a pattern and a string.
- `|`: Alternation (OR) between two patterns.

String literals are implicitly converted to `Literal` patterns, for example in `Choice("a", "b")`. Wrap all other strings in `Pregex(...)`, which works in every Scala version:

```scala
Choice(Pregex(config.separator), "-")
```

Without the wrapper, it depends on the Scala version:

| Argument | Scala 2.13 | Scala 3 |
|----------|------------|---------|
| Literal: `Choice("a", "b")` | compiles | compiles |
| Constant: `final val sep = "-"` in an object | compiles | compiles |
| Variable or parameter: `Choice(sep, "-")` | doesn't compile | compiles |
| Stable `val` member: `Choice(config.separator, "-")` | doesn't compile | compiles |
| `def` or computed string: `Choice(name.trim, "-")` | doesn't compile | doesn't compile |

To combine a long list, such as words from a file, use a single `Choice`:

```scala
Choice(words.map(Pregex(_))*)    // Scala 3, or Scala 2.13 with -Xsource:3
Choice(words.map(Pregex(_)): _*) // Scala 2.13
```

If the list is empty, the `Choice` never matches.

Combining the patterns one by one with `|` has the same result. Concatenating many thousands of patterns with `+` can throw a `StackOverflowError`, because Java matches them recursively.

Methods with a `String` overload, such as `pattern + sep` or `pattern.followedBy(sep)`, accept any string.

An empty string changes nothing when it is concatenated, but it is a branch of its own in an alternation:

```scala
Pregex("cat") + ""  // matches "cat"
Pregex("cat") | ""  // matches "cat" or nothing, like Choice("cat", "")
```

With an empty branch, `findAllIn` also returns empty matches: `(Pregex("cat") | "").findAllIn("a cat")` returns `List("", "", "cat", "")`. If a string can be empty at runtime, for example because it comes from a configuration, check it before using it with `|`. If you want "p or nothing", `p.optional` is clearer.

### Matching Methods

The `Pregex` class provides several methods for interacting with text:

- `findAllIn(text: String): List[String]`: Returns all matches in the text.
- `findCapturesIn(text: String): List[List[Option[String]]]`: Returns all captured groups for each match.
- `split(text: String): List[String]`: Splits the text by the pattern. Empty parts at the end are dropped.
- `split(text: String, limit: Int): List[String]`: Splits the text into at most `limit` parts. A negative limit returns all parts, including empty ones at the end.
- `replace(text: String, replacement: String): String`: Replaces all matches with the literal replacement.
- `replaceAll(text: String, replacement: String): String`: Replaces all matches. The replacement can refer to captured groups.
- `matches(text: String): Boolean`: Returns true if the entire text matches the pattern.
- `findIn(text: String): Option[String]`: Returns the first match found in the text.
- `as[A]: TypedPregex[A]`: Converts the matches to a type, see [Typed Matches](#typed-matches).
- `regex: String`: Returns the underlying regex string.

`replace` and `replaceAll` differ in the same way as in `java.lang.String`. Both replace every match, but only `replaceAll` gives `$` and `\` a special meaning:

```scala
Pregex("PRICE").replace("Total: PRICE", "$5")  // "Total: $5"

val pair = AnyLetter.capture + "-" + AnyDigit.capture
pair.replaceAll("a-1 b-2", "$2-$1")            // "1-a 2-b"
```

Use `replace` for text that is only known at runtime. With `replaceAll`, `"$5"` throws an exception if there is no group 5.

#### Typed Matches

`as` converts the captured groups of each match. A tuple needs one element for each group. The types below are only written out for illustration, the compiler infers them:

```scala
val number = AnyDigit.oneOrMore
val pattern: Pregex = Pregex("(") + number.capture + ", " + number.capture + ")"
val point: TypedPregex[(Int, Int)] = pattern.as[(Int, Int)]

val all: List[Either[DecodeError, (Int, Int)]] = point.findAllIn("(1, 2) and (3, 4)")
// List(Right((1, 2)), Right((3, 4)))

val first: Option[Either[DecodeError, (Int, Int)]] = point.findIn("(1, 99999999999)")
// Some(Left(DecodeError(2, "'99999999999' is not a valid Int")))

// The whole text must match, and all groups must be valid
val sum: Int = "(1, 2)" match {
  case point((x, y)) => x + y
  case _ => 0
}

// All errors and all values
val (errors, points) = all.partitionMap(identity) // List[DecodeError], List[(Int, Int)]
```

- A single type, such as `as[Int]`, needs a pattern with one group, or without groups to convert the whole match.
- If the type doesn't fit the number of groups, `as` throws an `IllegalArgumentException`.
- A group that doesn't always take part in the match, for example because it is optional, needs an `Option`. Otherwise, the match is a `Left`. An empty group is not `None`.
- Supported types are `String`, `Boolean`, all number types, `BigInt`, `BigDecimal`, `UUID`, `URI`, and `Instant`, `LocalDate`, `LocalTime`, `LocalDateTime`, `OffsetDateTime` and `ZonedDateTime` in ISO format.

This also validates what a regex can't:

```scala
Essentials.Date().as[LocalDate].findAllIn("2026-02-28, 2026-02-30")
// List(Right(2026-02-28), Left(DecodeError(0, "'2026-02-30' is not a valid LocalDate")))
```

For your own types, create a `GroupDecoder` for a single group, or a `MatchDecoder` for all of them. Use `emap` if the conversion can fail:

```scala
case class Port(value: Int)
implicit val portDecoder: GroupDecoder[Port] =
  GroupDecoder[Int].emap(n => if (n <= 65535) Right(Port(n)) else Left(s"$n is not a port"))

case class Point(x: Int, y: Int)
implicit val pointDecoder: MatchDecoder[Point] =
  MatchDecoder[(Int, Int)].map { case (x, y) => Point(x, y) }
```

#### Native Scala Regex & Option Flags

You can easily convert any `Pregex` pattern to a standard `scala.util.matching.Regex` or `java.util.regex.Pattern`:

```scala
val p = AnyDigit.oneOrMore

// 1. Convert to a Scala Regex
val scalaRegex: scala.util.matching.Regex = p.toRegex // or p.r

// 2. Set flags with the modifiers described below
val multiFlagRegex = p.ignoreCase.multiline.toRegex

// 3. Convert to java.util.regex.Pattern, optionally with Java flags
import java.util.regex.Pattern
val javaPattern = p.toPattern
val javaPatternWithFlags = p.toPattern(Pattern.CASE_INSENSITIVE, Pattern.MULTILINE)
```

`toRegex` and `r` don't take Java flags, because a Scala `Regex` can't support all of them. For `Pattern.LITERAL` and `Pattern.CANON_EQ`, which have no modifier, use `toPattern`. `LITERAL` is only useful for raw patterns, because it matches the text of the regex itself, which is `\Qa\E` for `Pregex("a")`.

### Regular Expression Flag Modifiers

By default, the core constructor `Pregex(String)` acts as a literal match (quoting all regex metacharacters using `Pattern.quote`). To enable regular expression option flags or write raw metacharacters, you can use the following options:

#### 1. Fluent Modifier Methods

You can apply modifier methods directly on any pattern to enable specific matching rules. Modifiers automatically chain and combine under the hood. They only affect the pattern they are called on, so use `(a + b).ignoreCase` to cover both parts:

- `pattern.ignoreCase`: case-insensitive matching of ASCII letters (`(?i:...)`)
- `pattern.multiline`: multiline mode (`(?m:...)`)
- `pattern.dotall`: dotall mode / single-line (`(?s:...)`)
- `pattern.unicodeCase`: extends `ignoreCase` to all letters, no effect on its own (`(?u:...)`)
- `pattern.comments`: comments mode (`(?x:...)`)
- `pattern.unicodeCharClass`: Unicode character class mode (`(?U:...)`)
- `pattern.unixLines`: Unix lines mode (`(?d:...)`)

```scala
// Matches "Account #", "account #", or "ACCOUNT #"
val pattern = Pregex("account").ignoreCase + AnyWhitespace.zeroOrMore + "#"

Pregex("münchen").ignoreCase.matches("MÜNCHEN")             // false, because of the Ü
Pregex("münchen").ignoreCase.unicodeCase.matches("MÜNCHEN") // true
```

#### 2. Raw / Escape-Free Constructors

To use an existing regex, or a regex feature the DSL doesn't cover, without escaping its metacharacters, use the escape-free constructors:

- `RawPregex(value)`
- `Pregex.raw(value)`

```scala
// Matches "Größe: 42"
val pattern = RawPregex("\\p{L}+") + ":" + AnyWhitespace.zeroOrMore + AnyDigit.oneOrMore
```

A raw pattern must be a **complete** regex. It is treated as one unit and grouped when combined with other patterns:

- `Pregex.raw("a|b") + "c"` matches `ac` or `bc`.
- Inline flags only apply within the raw pattern. `Pregex.raw("(?i)") + "abc"` stays case-sensitive, use `Pregex("abc").ignoreCase` instead.
- Fragments such as `Pregex.raw("(")` or `Pregex.raw("+")` throw a `PatternSyntaxException` immediately.
- It can refer to a named group outside of it, such as `Pregex.raw("\\k<name>")`. References with an index, such as `\1`, count all groups of the complete pattern and are not checked, so prefer names.
- Repeat a capture with `Pregex.raw("\\d").capture.oneOrMore` instead of `Pregex.raw("(\\d)").oneOrMore`, where Java can report the wrong repetition as captured.
- In comments mode, end the value with a line break if its last line has a comment: `Pregex.raw("(?x)a # note\n")`. Otherwise the comment also covers the parenthesis that closes the group, and the combined pattern throws a `PatternSyntaxException`.

### Custom Patterns

Only the library can extend `Pregex`, because the compiler can't check whether a custom regex keeps its meaning when it is combined with others. Use a raw pattern instead, which is grouped automatically:

```scala
val currency = Pregex.raw("EUR|USD")
val price = AnyDigit.oneOrMore + " " + currency
```

### Pattern Matching

`scpregex` integrates seamlessly with Scala's pattern matching.

#### Extracting from Strings

You can use any `Pregex` instance as an extractor to parse strings and extract capturing groups:

```scala
val loginPattern = Capture(AnyWordChar.oneOrMore) + ":" + Capture(AnyDigit.oneOrMore)

"myusername:1234" match {
  case loginPattern(user, password) => 
    println(s"User $user logged in with password $password")
  case _ => 
    println("Invalid login format")
}
```

> **Note:** When used as an extractor, the pattern must match the **entire** string (similar to Scala's built-in `Regex`).

> **Note:** A group that didn't take part in the match is `null`, as with Scala's `Regex`. This happens for optional groups and in alternations. Wrap it in `Option(...)`, or use `findCapturesIn`, which returns options.

#### Deconstructing Patterns

You can also pattern match on a `Pregex` instance itself to retrieve its underlying regex string:

```scala
val p = AnyDigit.oneOrMore
p match {
  case Pregex(re) => println(s"The regex is $re")
}
```

#### DSL Tip: Avoid `String + Pregex`

In Scala, `":" + pattern` is always a plain `String`, because `String` has its own `+`. Start with a `Pregex` instead:

```scala
val p1: Pregex = ":" + Capture(AnyDigit)         // doesn't compile
val p2: Pregex = Pregex(":") + Capture(AnyDigit) // correct
```

The compiler can't catch this where a method accepts a `String`. `AnyDigit + (":" + AnyDigit)`, `AnyDigit.followedBy(":" + AnyDigit)` and `Pregex(":" + AnyDigit)` compile, but treat the inner pattern as literal text.

## Meta Patterns

The library includes some pre-defined patterns in `com.mariussoutier.scpregex.meta.Essentials`:

- `IPv4()`: An IPv4 address with octets from 0 to 255, without leading zeros.
- `HttpUrl()`: A web URL with any top-level domain, and optionally a port from 1 to 65535, path, query and fragment. `captureDomain = true` captures the domain name.
- `Email()`: An email address with up to 64 characters before the `@`, which can include single dots, but not at the start or end.
- `HexColor()`: A color code such as `#abc` or `#AABBCC`.
- `Date()`: A date as `YYYY-MM-DD`. The length of the month is not checked, so `2026-02-30` matches. Use `.as[LocalDate]` to validate dates, see [Typed Matches](#typed-matches).
- `Time()`: A 24-hour time as `HH:MM`, or as `HH:MM:SS` with `includeSeconds = true`.
- `Uuid()`: A UUID.
- and more to come...

Use `matches` to validate a value, and `findIn` or `findAllIn` to search within a text. A search doesn't return parts of longer values:

```scala
Essentials.IPv4().matches("from 10.0.0.1.")   // false
Essentials.IPv4().findAllIn("from 10.0.0.1.") // List("10.0.0.1")
Essentials.IPv4().findAllIn("192.168.1.256")  // List()

// Only values on their own line
(MatchStart + Essentials.Date() + MatchEnd).multiline.findAllIn(text)
```

With `isExtensible = true`, a pattern doesn't check what is next to it. Use this to combine it with other patterns that directly continue the value, such as `Essentials.Date(isExtensible = true) + AnyDigit`. On its own, it also finds parts of invalid values, such as `192.168.1.25` in `192.168.1.256`.

> **Note:** When searching:
>
> - `HttpUrl` finds file names such as `build.sbt`, because the protocol is optional. A path extends to the next whitespace, so it includes punctuation after the URL, such as the dot in `see https://google.com/docs.`
> - `HttpUrl` and `Email` find nothing directly after a letter of any language, such as in Chinese text without spaces. Otherwise, they would find `nchen.de` in `münchen.de`.

## For Coding Agents

If you are an AI agent using this library, please keep the following in mind to avoid common pitfalls:

1. **Avoid Symbol Shadowing:** `Choice` has this name to avoid conflicts with `scala.util.Either`. Prefer using `Choice` or the `|` operator for alternation.
   - Example: `com.mariussoutier.scpregex.core.Choice("a", "b")`
2. **Required Imports:** Always include both core imports to enable the DSL:
   ```scala
   import com.mariussoutier.scpregex.core._
   import com.mariussoutier.scpregex.core.Pregex._
   ```
3. **Regex Conversion:** To bridge with standard Scala tools, use `.toRegex` or `.r`. For a `java.util.regex.Pattern`, use `.toPattern`.
4. **Empty Strings in Alternations:** `p | ""` matches `p` or nothing, it doesn't ignore the empty string. Use `p.optional` if that is intended, and check strings that can be empty at runtime before passing them to `|` or `Choice`.
5. **Replacing Matches:** `replace` inserts the replacement literally, `replaceAll` interprets `$1`, `${name}` and `\`, as in `java.lang.String`. Use `replace` for text that is only known at runtime, and `replaceAll` only to insert captured groups.
6. **Cheat Sheet:** Use the [Cheat Sheet](#cheat-sheet-regex-to-scpregex) above to quickly translate standard regex components to `scpregex`.

## Roadmap

See [ROADMAP.md](ROADMAP.md) for ideas and for features that were decided against.

## License

This project is licensed under the MIT License - see the LICENSE file for details. (Ported from PRegEx by Manos Souliadakis).
