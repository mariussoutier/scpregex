package com.mariussoutier.scpregex.core

import java.util.regex.{Matcher, Pattern}

/**
 * A regular expression that can be combined with others.
 *
 * Every `Pregex` is a complete pattern: it is valid on its own and keeps its meaning wherever it is placed.
 * If you implement this trait yourself, see [[regex]] for what that requires.
 */
trait Pregex {
  /**
   * The underlying regex string.
   *
   * Combinators such as `+` and `followedBy` insert this string next to other regex parts without grouping it,
   * because they can't know the structure of a custom implementation. Implementations must therefore:
   *
   *  - return a complete regex, not a fragment such as `"(a"` or `"+"`
   *  - wrap a top-level alternation in a group: `"(?:a|b)"` instead of `"a|b"`
   *  - limit inline flags to a group: `"(?i:a)"` instead of `"(?i)a"`
   *  - always return the same value, since the compiled pattern is cached
   *
   * To use an existing regex string, prefer [[RawPregex]], which is grouped automatically.
   */
  def regex: String

  /** The regex in a form that can safely be placed next to other regex parts. */
  private[core] def grouped: String = regex

  /** The regex in a form that can be followed by a quantifier. */
  private[core] def repeatable: String = s"(?:$regex)"

  def +(other: Pregex): Pregex = (this, other) match {
    case (Literal(a), Literal(b)) => Literal(a + b)
    case _ => Concatenate(this, other)
  }
  def +(other: String): Pregex = if (other.isEmpty) this else this + Literal(other)
  def |(other: Pregex): Pregex = Choice(this, other)
  /**
   * Matches this pattern or the string.
   *
   * An empty string is a branch as well: `p | ""` matches `p` or nothing, so `getMatches` also returns empty matches.
   * If that is intended, prefer [[optional]]. Otherwise, check strings that can be empty at runtime.
   */
  def |(other: String): Pregex = this | Literal(other)

  def optional: Quantifier = Optional(this)
  def oneOrMore: Quantifier = OneOrMore(this)
  def zeroOrMore: Quantifier = ZeroOrMore(this)
  def exactly(n: Int): Quantifier = Exactly(this, n)
  def atLeast(n: Int): Quantifier = AtLeast(this, n)
  def atMost(n: Int): Quantifier = AtMost(this, n)
  def atLeastAtMost(n: Int, m: Int): Quantifier = AtLeastAtMost(this, n, m)

  def followedBy(assertion: Pregex): Pregex = FollowedBy(this, assertion)
  def followedBy(assertion: String): Pregex = FollowedBy(this, Literal(assertion))
  def notFollowedBy(assertion: Pregex): Pregex = NotFollowedBy(this, assertion)
  def notFollowedBy(assertion: String): Pregex = NotFollowedBy(this, Literal(assertion))
  def precededBy(assertion: Pregex): Pregex = PrecededBy(this, assertion)
  def precededBy(assertion: String): Pregex = PrecededBy(this, Literal(assertion))
  def notPrecededBy(assertion: Pregex): Pregex = NotPrecededBy(this, assertion)
  def notPrecededBy(assertion: String): Pregex = NotPrecededBy(this, Literal(assertion))

  def capture: Pregex = Capture(this)
  def capture(name: String): Pregex = NamedCapture(this, name)
  def group: Pregex = Group(this)
  def atomic: Pregex = AtomicGroup(this)

  def backref(index: Int): Pregex = Concatenate(this, Backreference(index))
  def backref(name: String): Pregex = Concatenate(this, NamedBackreference(name))

  /** Ignores the case of ASCII letters only. For all letters, such as `ü`, add [[unicodeCase]]. */
  def ignoreCase: Pregex = InlineFlag(this, "i")
  def multiline: Pregex = InlineFlag(this, "m")
  def dotall: Pregex = InlineFlag(this, "s")
  /** Extends [[ignoreCase]] to all letters. It has no effect without it. */
  def unicodeCase: Pregex = InlineFlag(this, "u")
  def comments: Pregex = InlineFlag(this, "x")
  def unicodeCharClass: Pregex = InlineFlag(this, "U")
  def unixLines: Pregex = InlineFlag(this, "d")

  /** Converts to a Scala `Regex`. To set flags, use the modifiers, e.g. `pattern.ignoreCase.multiline.toRegex`. */
  def toRegex: scala.util.matching.Regex = new scala.util.matching.Regex(compiledPattern.pattern)
  /** Same as [[toRegex]]. */
  def r: scala.util.matching.Regex = toRegex

  def toPattern: java.util.regex.Pattern = compiledPattern
  /** Compiles with Java flags, including `LITERAL` and `CANON_EQ`, which have no modifier. */
  def toPattern(flags: Int*): java.util.regex.Pattern = {
    val compiled = Pattern.compile(regex, flags.foldLeft(0)(_ | _))
    if (flags.contains(Pattern.LITERAL)) compiled else withValidReferences(compiled)
  }

  private lazy val compiledPattern: Pattern = withValidReferences(Pattern.compile(regex))

  /** Java accepts an index without a group: it never matches, or is read as a shorter index followed by digits. */
  private def withValidReferences(compiled: Pattern): Pattern = {
    val index = Backreference.highestIndex(this)
    val groupCount = compiled.matcher("").groupCount()
    require(index <= groupCount, s"Group $index doesn't exist, the number of groups is $groupCount: $regex")
    compiled
  }

  def getMatches(text: String): List[String] = {
    val matcher = compiledPattern.matcher(text)
    Iterator.continually(matcher.find()).takeWhile(identity).map(_ => matcher.group()).toList
  }

  def getCaptures(text: String): List[List[Option[String]]] = {
    val matcher = compiledPattern.matcher(text)
    Iterator.continually(matcher.find()).takeWhile(identity).map { _ =>
      (1 to matcher.groupCount()).map(i => Option(matcher.group(i))).toList
    }.toList
  }

  def split(text: String): List[String] = {
    compiledPattern.split(text).toList
  }

  /**
   * Replaces all matches with the literal replacement, so `$` and `\` have no special meaning.
   *
   * To insert captured groups, use [[replaceAll]]. The two differ in the same way as in `java.lang.String`.
   */
  def replace(text: String, replacement: String): String = {
    compiledPattern.matcher(text).replaceAll(Matcher.quoteReplacement(replacement))
  }

  /**
   * Replaces all matches with a replacement that can refer to captured groups, like Java's `Matcher.replaceAll`.
   *
   * A dollar sign followed by an index, or by a name in curly braces, inserts that group. Index 0 is the whole match.
   * A backslash makes the next character literal. An invalid reference throws an exception as soon as there is a match,
   * so use [[replace]] for text that is only known at runtime.
   */
  def replaceAll(text: String, replacement: String): String = {
    compiledPattern.matcher(text).replaceAll(replacement)
  }

  def matches(text: String): Boolean = {
    compiledPattern.matcher(text).matches()
  }

  def findIn(text: String): Option[String] = {
    val matcher = compiledPattern.matcher(text)
    if (matcher.find()) Some(matcher.group()) else None
  }

  /**
   * Extracts the captured groups if the whole text matches: `case pattern(a, b) => ...`.
   *
   * A group that didn't take part in the match is `null`, as in `scala.util.matching.Regex`. This happens for optional
   * groups and in alternations. Wrap it in `Option(...)`, or use [[getCaptures]], which returns options.
   */
  def unapplySeq(text: String): Option[List[String]] = {
    val matcher = compiledPattern.matcher(text)
    if (matcher.matches()) {
      Some((1 to matcher.groupCount()).map(i => matcher.group(i)).toList)
    } else {
      None
    }
  }

  override def toString: String = regex
}

case class Literal(value: String) extends Pregex {
  override def regex: String = {
    if (value.isEmpty) ""
    else Pattern.quote(value)
  }
}

/**
 * Applies one or more flags to the given pattern only, not to patterns that are added afterwards.
 *
 * The supported flags are `i`, `d`, `m`, `s`, `u`, `x` and `U`.
 */
case class InlineFlag(pattern: Pregex, flag: String) extends Pregex {
  require(flag.matches("[idmsuxU]+"), s"Invalid flags: '$flag'")

  override def regex: String = {
    val (flags, inner) = flattened
    scoped(flags.distinct, inner)
  }

  /** All directly nested flags, innermost first, and the pattern they apply to. */
  private def flattened: (String, Pregex) = pattern match {
    case nested: InlineFlag =>
      val (flags, inner) = nested.flattened
      (flags + flag, inner)
    case _ => (flag, pattern)
  }

  private def scoped(flags: String, p: Pregex): String = {
    // In comments mode, a trailing comment would otherwise swallow the closing parenthesis
    val end = if (flags.contains('x')) "\n)" else ")"
    s"(?$flags:${p.regex}$end"
  }
}

/**
 * An existing regex string that is used without escaping.
 *
 * The value must be a complete regex. It is treated as one unit and grouped when combined with other patterns,
 * so fragments such as `"(a"` or `"+"` don't work, and an inline flag such as `"(?i)"` only applies within the value.
 *
 * In comments mode, end the value with a line break if its last line has a comment: `"(?x)a # note\n"`. Otherwise the
 * comment also covers the parenthesis that closes the group, and the combined pattern doesn't compile.
 */
case class RawPregex(value: String) extends Pregex {
  override def regex: String = value
  override private[core] def grouped: String = s"(?:$value)"
}

case class Concatenate(left: Pregex, right: Pregex) extends Pregex {
  override def regex: String = left.grouped + right.grouped
}

/** Matches any one of the patterns. Without any patterns, it never matches, like an empty [[AnyFrom]]. */
case class Choice(patterns: Pregex*) extends Pregex {
  override def regex: String = patterns match {
    case Seq() => AnyFrom("").regex
    case Seq(single) => single.regex
    case _ =>
      characterClasses match {
        case Some(classes) => classes.map(_.regex).mkString("[", "", "]")
        case None => patterns.map(p => s"(?:${p.regex})").mkString("|")
      }
  }

  /** The branches, including those of nested choices, if all of them are character classes. */
  private def characterClasses: Option[Seq[CharacterClass]] =
    if (patterns.isEmpty) None
    else patterns.foldLeft(Option(Seq.empty[CharacterClass])) {
      case (Some(classes), c: CharacterClass) => Some(classes :+ c)
      case (Some(classes), c: Choice) => c.characterClasses.map(classes ++ _)
      case _ => None
    }

  override private[core] def grouped: String = s"(?:$regex)"
}

object Pregex {
  def apply(pattern: String): Pregex = Literal(pattern)
  /** Uses an existing, complete regex without escaping it, see [[RawPregex]]. */
  def raw(pattern: String): Pregex = RawPregex(pattern)

  def unapply(p: Pregex): Option[String] = Some(p.regex)

  /**
   * Converts string literals, so that `Choice("a", "b")` works.
   *
   * Computed strings are not converted, because `":" + AnyDigit` is a plain `String` in Scala
   * and would silently become literal text. Use `Pregex(s)` for those, and `Pregex(":") + AnyDigit`.
   */
  implicit def stringToPregex[S <: String & Singleton](s: S): Pregex = Literal(s)
}
