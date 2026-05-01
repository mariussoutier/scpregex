# scpregex

A human-readable, programmable regular expression library for Scala. Ported from the Python [PRegEx](https://github.com/manoss96/pregex) library.

`scpregex` allows you to construct complex regular expressions using a fluent, type-safe API, making your patterns easier to read, write, and maintain.

**AI note:** This library was developed using coding agents.

## Features

- **Human-Readable API**: Use English-like names for regex components instead of cryptic symbols.
- **Type-Safe**: Leverage Scala's type system to build patterns.
- **Composable**: Easily combine small patterns into larger ones using operators.
- **Cross-Compiled**: Supports Scala 2.13 and Scala 3.3+ (LTS).
- **No Dependencies**: Built on top of the standard `java.util.regex` engine.

## Installation

Add the following to your `build.sbt`:

```scala
resolvers += "Codeberg Maven" at "https://codeberg.org/api/packages/mariussoutier/maven"
libraryDependencies += "com.mariussoutier.mariussoutier" %% "scpregex" % "1.0.0"
```

## Quick Start

```scala
import com.mariussoutier.scpregex.core._
import com.mariussoutier.scpregex.core.Pregex._

// Define a pattern for an email address
val user = (AnyLetter() | AnyDigit() | AnyFrom("._%+-")).oneOrMore
val domain = (AnyLetter() | AnyDigit() | AnyFrom(".-")).oneOrMore
val tld = AnyLetter().atLeast(2)

val emailPattern = user + "@" + domain + "." + tld

val text = "Contact us at support@example.com"
val matches = emailPattern.getMatches(text)
// matches: List("support@example.com")
```

## Documentation

### Core Concepts

The library provides classes that correspond to standard regex tokens.

#### Character Classes

| Class | Regex | Description |
|-------|-------|-------------|
| `AnyDigit()` | `\d` | Any numeric character |
| `AnyLetter()` | `[a-zA-Z]` | Any alphabetic character |
| `AnyLowercaseLetter()` | `[a-z]` | Any lowercase letter |
| `AnyUppercaseLetter()` | `[A-Z]` | Any uppercase letter |
| `AnyWhitespace()` | `\s` | Any whitespace character |
| `AnyFrom("abc")` | `[abc]` | Any character from the provided string |
| `Any()` | `.` | Any character (except newline) |

Most character classes have a negated version (e.g., `AnyButDigit()`, `AnyButWhitespace()`).

#### Quantifiers

You can apply quantifiers to any `Pregex` instance:

- `pattern.optional`: `?` (0 or 1)
- `pattern.oneOrMore`: `+` (1 or more)
- `pattern.zeroOrMore`: `*` (0 or more)
- `pattern.exactly(n)`: `{n}`
- `pattern.atLeast(n)`: `{n,}`
- `pattern.atMost(n)`: `{,n}`
- `pattern.atLeastAtMost(n, m)`: `{n,m}`

#### Assertions

- `MatchStart()`: `^`
- `MatchEnd()`: `$`
- `WordBoundary()`: `\b`
- `pattern.followedBy(assertion)`: `(?=...)` (Positive Lookahead)
- `pattern.notFollowedBy(assertion)`: `(?!...)` (Negative Lookahead)
- `pattern.precededBy(assertion)`: `(?<=...)` (Positive Lookbehind)
- `pattern.notPrecededBy(assertion)`: `(?<!...)` (Negative Lookbehind)

#### Groups

- `pattern.capture`: `(...)` (Capturing group)
- `pattern.group`: `(?:...)` (Non-capturing group)

### Operators and DSL

`scpregex` provides a DSL for combining patterns:

- `+`: Concatenate two patterns or a pattern and a string.
- `|`: Alternation (OR) between two patterns.

Implicit conversions from `String` to `Literal` patterns are provided in the `Pregex` companion object.

### Matching Methods

The `Pregex` trait provides several methods for interacting with text:

- `getMatches(text: String): List[String]`: Returns all matches in the text.
- `getCaptures(text: String): List[List[Option[String]]]`: Returns all captured groups for each match.
- `split(text: String): List[String]`: Splits the text by the pattern.
- `replace(text: String, replacement: String): String`: Replaces all occurrences of the pattern.
- `matches(text: String): Boolean`: Returns true if the entire text matches the pattern.
- `findIn(text: String): Option[String]`: Returns the first match found in the text.
- `getPattern: String`: Returns the underlying regex string.

## Meta Patterns

The library includes some pre-defined patterns in `com.mariussoutier.scpregex.meta.Essentials`:

- `IPv4()`: Matches an IPv4 address.
- `HttpUrl()`: Matches a web URL.
- and more...

## License

This project is licensed under the MIT License - see the LICENSE file for details. (Ported from PRegEx by Manos Souliadakis).
