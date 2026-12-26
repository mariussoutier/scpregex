package com.mariussoutier.scpregex.core

import java.util.regex.Pattern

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

  def +(other: Pregex): Pregex = (this, other) match {
    case (Literal(a), Literal(b)) => Literal(a + b)
    case _ => Concatenate(this, other)
  }
  def +(other: String): Pregex = if (other.isEmpty) this else this + Literal(other)
  def |(other: Pregex): Pregex = Choice(this, other)
  def |(other: String): Pregex = if (other.isEmpty) this else Choice(this, Literal(other))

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

  def ignoreCase: Pregex = InlineFlag(this, "i")
  def multiline: Pregex = InlineFlag(this, "m")
  def dotall: Pregex = InlineFlag(this, "s")
  def unicodeCase: Pregex = InlineFlag(this, "u")
  def comments: Pregex = InlineFlag(this, "x")
  def unicodeCharClass: Pregex = InlineFlag(this, "U")
  def unixLines: Pregex = InlineFlag(this, "d")

  private def flagsToInline(flags: Int): String = {
    val sb = new java.lang.StringBuilder
    if ((flags & Pattern.CASE_INSENSITIVE) != 0) sb.append('i')
    if ((flags & Pattern.MULTILINE) != 0) sb.append('m')
    if ((flags & Pattern.DOTALL) != 0) sb.append('s')
    if ((flags & Pattern.UNICODE_CASE) != 0) sb.append('u')
    if ((flags & Pattern.COMMENTS) != 0) sb.append('x')
    if ((flags & Pattern.UNICODE_CHARACTER_CLASS) != 0) sb.append('U')
    if ((flags & Pattern.UNIX_LINES) != 0) sb.append('d')
    sb.toString()
  }

  def toRegex: scala.util.matching.Regex = new scala.util.matching.Regex(regex)
  def toRegex(flags: Int*): scala.util.matching.Regex = {
    val combinedFlags = flags.foldLeft(0)(_ | _)
    val inline = flagsToInline(combinedFlags)
    if (inline.isEmpty) new scala.util.matching.Regex(regex)
    else new scala.util.matching.Regex(s"(?$inline)$regex")
  }
  def r: scala.util.matching.Regex = toRegex
  def r(flags: Int*): scala.util.matching.Regex = toRegex(flags: _*)

  def toPattern: java.util.regex.Pattern = compiledPattern
  def toPattern(flags: Int*): java.util.regex.Pattern = {
    Pattern.compile(regex, flags.foldLeft(0)(_ | _))
  }

  private lazy val compiledPattern: Pattern = Pattern.compile(regex)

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

  def replace(text: String, replacement: String): String = {
    compiledPattern.matcher(text).replaceAll(replacement)
  }

  def matches(text: String): Boolean = {
    compiledPattern.matcher(text).matches()
  }

  def findIn(text: String): Option[String] = {
    val matcher = compiledPattern.matcher(text)
    if (matcher.find()) Some(matcher.group()) else None
  }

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

/** Applies one or more flags to the given pattern only, not to patterns that are added afterwards. */
case class InlineFlag(pattern: Pregex, flag: String) extends Pregex {
  override def regex: String = pattern match {
    case InlineFlag(inner, otherFlags) => scoped((otherFlags + flag).distinct, inner)
    case _ => scoped(flag, pattern)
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
 */
case class RawPregex(value: String) extends Pregex {
  override def regex: String = value
  override private[core] def grouped: String = s"(?:$value)"
}

/** Same as [[RawPregex]]. */
case class RegexLiteral(value: String) extends Pregex {
  override def regex: String = value
  override private[core] def grouped: String = s"(?:$value)"
}

case class Concatenate(left: Pregex, right: Pregex) extends Pregex {
  override def regex: String = left.grouped + right.grouped
}

case class Choice(patterns: Pregex*) extends Pregex {
  override def regex: String = {
    if (patterns.isEmpty) ""
    else if (patterns.size == 1) patterns.head.regex
    else characterClasses match {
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

  @deprecated("Use Choice instead to avoid conflicts with scala.util.Either", "1.1.0")
  def Either(patterns: Pregex*): Choice = Choice(patterns: _*)

  import scala.language.implicitConversions

  /**
   * Converts string literals, so that `Choice("a", "b")` works.
   *
   * Computed strings are not converted, because `":" + AnyDigit` is a plain `String` in Scala
   * and would silently become literal text. Use `Pregex(s)` for those, and `Pregex(":") + AnyDigit`.
   */
  implicit def stringToPregex[S <: String with Singleton](s: S): Pregex = Literal(s)
}
