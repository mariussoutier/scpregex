package com.mariussoutier.scpregex.core

import java.util.regex.Pattern

trait Pregex {
  def regex: String

  def +(other: Pregex): Pregex = (this, other) match {
    case (Literal(a), Literal(b)) => Literal(a + b)
    case _ => Concatenate(this, other)
  }
  def +(other: String): Pregex = if (other.isEmpty) this else this + Literal(other)
  def |(other: Pregex): Pregex = Either(this, other)
  def |(other: String): Pregex = if (other.isEmpty) this else Either(this, Literal(other))

  def optional: Pregex = Optional(this)
  def oneOrMore: Pregex = OneOrMore(this)
  def zeroOrMore: Pregex = ZeroOrMore(this)
  def exactly(n: Int): Pregex = Exactly(this, n)
  def atLeast(n: Int): Pregex = AtLeast(this, n)
  def atMost(n: Int): Pregex = AtMost(this, n)
  def atLeastAtMost(n: Int, m: Int): Pregex = AtLeastAtMost(this, n, m)

  def nonGreedy: Pregex = NonGreedy(this)
  def possessive: Pregex = Possessive(this)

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

case class Concatenate(left: Pregex, right: Pregex) extends Pregex {
  override def regex: String = {
    def wrap(p: Pregex): String = p match {
      case _: Either => s"(?:${p.regex})"
      case _ => p.regex
    }
    wrap(left) + wrap(right)
  }
}

/*
 Might consider a different name to avoid clashes with scala.util.Either. Candidates:
 - Or (already used in "oneOrMore" etc.)
 - EitherOr
 - Alternative
 */
case class Either(patterns: Pregex*) extends Pregex {
  override def regex: String = {
    if (patterns.isEmpty) ""
    else if (patterns.size == 1) patterns.head.regex
    else patterns.map(p => s"(?:${p.regex})").mkString("|")
  }
}

object Pregex {
  def apply(pattern: String): Pregex = Literal(pattern)

  def unapply(p: Pregex): Option[String] = Some(p.regex)

  import scala.language.implicitConversions

  implicit def stringToPregex(s: String): Pregex = Literal(s)

  implicit class PregexStringOps(private val s: String) extends AnyVal {
    def +(other: Pregex): Pregex = Literal(s) + other
    def |(other: Pregex): Pregex = Literal(s) | other
  }
}
