package com.mariussoutier.scpregex.core

import java.util.regex.{Matcher, Pattern}

/**
 * A regular expression that can be combined with others.
 *
 * Every `Pregex` is a complete pattern: it is valid on its own and keeps its meaning wherever it is placed. The compiler
 * can't check this for other implementations, so only this library can extend the class. Use [[Pregex.raw]] for a regex
 * that the library doesn't cover.
 */
abstract class Pregex private[core] () {
  /** The underlying regex string. */
  def regex: String

  /** The regex in a form that can safely be placed next to other regex parts. */
  private[core] def grouped: String = regex

  /** The regex in a form that can be followed by a quantifier. */
  private[core] def repeatable: String = asCapture().fold(s"(?:$regex)")(_.regex)

  /**
   * An equivalent pattern with the capture on the outside, if only groups and flags surround it. This way it can be
   * repeated directly: in `(?:(a))+`, Java can report the wrong repetition as captured.
   *
   * @param wrap adds the atomic groups and flags around this pattern to the content of the capture
   */
  private[core] def asCapture(wrap: Pregex => Pregex = identity): Option[Pregex] = None

  /** The patterns that this one adds to a [[Choice]]. */
  private[core] def branches: Vector[Pregex] = Vector(this)

  def +(other: Pregex): Pregex = (this, other) match {
    case (Literal(a), Literal(b)) => Literal(a + b)
    case _ => Concatenate(this, other)
  }
  def +(other: String): Pregex = if (other.isEmpty) this else this + Literal(other)
  /** Matches this pattern or the other one. The branches of a [[Choice]] are added to the new one, not nested. */
  def |(other: Pregex): Pregex = Choice((branches ++ other.branches)*)
  /**
   * Matches this pattern or the string.
   *
   * An empty string is a branch as well: `p | ""` matches `p` or nothing, so `findAllIn` also returns empty matches.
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
  /**
   * Matches this pattern only directly after the assertion.
   *
   * The assertion comes first in the regex, so its groups are numbered before those of this pattern. This also applies
   * to [[notPrecededBy]].
   *
   * Java needs a maximum length for the assertion. Set a limit with [[atMost]] or [[atLeastAtMost]] instead of using
   * [[oneOrMore]], [[zeroOrMore]] or [[atLeast]]. Otherwise, Java usually throws a `PatternSyntaxException` when the
   * pattern is first used, but it can also silently miss matches, such as with `(?<=\d+x\d+)`.
   */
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
  /**
   * Extends the predefined character classes, such as [[AnyLetter]], [[AnyDigit]] and [[AnyWordChar]], and
   * [[WordBoundary]] from ASCII to all of Unicode. Includes [[unicodeCase]].
   */
  def unicodeCharClass: Pregex = InlineFlag(this, "U")
  def unixLines: Pregex = InlineFlag(this, "d")

  /** Converts to a Scala `Regex`. To set flags, use the modifiers, e.g. `pattern.ignoreCase.multiline.toRegex`. */
  def toRegex: scala.util.matching.Regex = new scala.util.matching.Regex(compiledPattern.pattern)
  /** Same as [[toRegex]]. */
  def r: scala.util.matching.Regex = toRegex

  def toPattern: java.util.regex.Pattern = compiledPattern
  /**
   * Compiles with Java flags, including `LITERAL` and `CANON_EQ`, which have no modifier.
   *
   * `LITERAL` matches the text of [[regex]] itself, so it is only useful for a [[RawPregex]]. `Pregex("a")` already
   * matches literally. Its regex is `\Qa\E`, and with `LITERAL` it would only match that text.
   */
  def toPattern(flags: Int*): java.util.regex.Pattern = {
    val combined = flags.foldLeft(0)(_ | _)
    val compiled = Pattern.compile(regex, combined)
    if ((combined & Pattern.LITERAL) != 0) compiled else withValidReferences(compiled)
  }

  private lazy val compiledPattern: Pattern = withValidReferences(Pattern.compile(regex))

  private def withValidReferences(compiled: Pattern): Pattern = {
    Backreference.requireValid(this, compiled)
    compiled
  }

  def findAllIn(text: String): List[String] = {
    val matcher = compiledPattern.matcher(text)
    Iterator.continually(matcher.find()).takeWhile(identity).map(_ => matcher.group()).toList
  }

  def findCapturesIn(text: String): List[List[Option[String]]] = {
    val matcher = compiledPattern.matcher(text)
    Iterator.continually(matcher.find()).takeWhile(identity).map { _ =>
      (1 to matcher.groupCount()).map(i => Option(matcher.group(i))).toList
    }.toList
  }

  /**
   * Converts the captured groups of each match: `pattern.as[(Int, Option[String])].findAllIn(text)`.
   *
   * A tuple needs one element for each group. Any other type needs a pattern with a single group, or without groups to
   * convert the whole match. Otherwise, this method throws an `IllegalArgumentException`. Groups that don't always take
   * part in the match need an `Option`. For your own types, see [[GroupDecoder]] and [[MatchDecoder]].
   */
  def as[A](implicit decoder: MatchDecoder[A]): TypedPregex[A] = new TypedPregex(this, decoder)

  /**
   * Splits the text at each match, like Java's `Pattern.split`.
   *
   * Empty parts at the end are dropped, but not those at the start: splitting `,a,,` at each comma returns `""` and
   * `"a"`. To keep them, use a negative limit: `split(text, -1)`.
   */
  def split(text: String): List[String] = split(text, 0)

  /**
   * Splits the text at each match, like Java's `Pattern.split`.
   *
   * @param limit the maximum number of parts if positive, the last one contains the rest of the text. With a negative
   *              limit, all parts are returned. With 0, empty parts at the end are dropped.
   */
  def split(text: String, limit: Int): List[String] = {
    compiledPattern.split(text, limit).toList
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
   * groups and in alternations. Wrap it in `Option(...)`, or use [[findCapturesIn]], which returns options.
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

  override private[core] def asCapture(wrap: Pregex => Pregex): Option[Pregex] =
    pattern.asCapture(p => wrap(InlineFlag(p, flag)))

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
 * so fragments such as `"(a"` or `"+"` throw a `PatternSyntaxException`, which is an `IllegalArgumentException`. An
 * inline flag such as `"(?i)"` only applies within the value.
 *
 * The value can refer to a named group outside of it. References with an index, such as `\1`, count all groups of the
 * complete pattern and are not checked, so prefer named groups. If the value starts and ends with a capture and is
 * repeated, Java can report the wrong repetition as captured. Use [[Pregex.capture]] instead.
 *
 * In comments mode, end the value with a line break if its last line has a comment: `"(?x)a # note\n"`. Otherwise the
 * comment also covers the parenthesis that closes the group, and the combined pattern doesn't compile.
 */
case class RawPregex(value: String) extends Pregex {
  RawPregex.requireComplete(value)
  override def regex: String = value
  override private[core] def grouped: String = s"(?:$value)"
}

object RawPregex {
  private val namedReference = "\\\\k<([a-zA-Z][a-zA-Z0-9]*)>".r

  private def requireComplete(value: String): Unit = {
    // Java rejects references to unknown names, but the group can be in another part of the complete pattern
    val outerGroups = namedReference.findAllMatchIn(value).map(_.group(1)).toList.distinct
      .filterNot(name => value.contains(s"(?<$name>"))
      .map(name => s"(?<$name>)")
    val _ = Pattern.compile(outerGroups.mkString + value)
  }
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
        case Some(classes) => Union(classes).regex
        case None => patterns.map(p => s"(?:${p.regex})").mkString("|")
      }
  }

  /** The branches, including those of nested choices, if all of them are character classes. */
  private def characterClasses: Option[Vector[CharacterClass]] =
    if (patterns.isEmpty) None
    else patterns.foldLeft(Option(Vector.empty[CharacterClass])) {
      case (Some(classes), c: CharacterClass) => Some(classes ++ c.members)
      case (Some(classes), c: Choice) => c.characterClasses.map(classes ++ _)
      case _ => None
    }

  override private[core] def grouped: String = s"(?:$regex)"
  override private[core] def asCapture(wrap: Pregex => Pregex): Option[Pregex] = patterns match {
    case Seq(single) => single.asCapture(wrap)
    case _ => None
  }
  override private[core] def branches: Vector[Pregex] = patterns.toVector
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
