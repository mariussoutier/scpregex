package com.mariussoutier.scpregex.core

/**
 * A pattern that is repeated. Quantifiers are greedy unless changed with [[nonGreedy]] or [[possessive]].
 *
 * Only quantifiers have these methods, because `?` and `+` are quantifiers themselves after any other pattern.
 * Call them right after the quantifier: `AnyDigit.oneOrMore.nonGreedy.capture`.
 */
sealed trait Quantifier extends Pregex {
  /** Matches as few repetitions as possible. */
  def nonGreedy: Pregex = NonGreedy(this)
  /** Matches as many repetitions as possible and never gives any back. */
  def possessive: Pregex = Possessive(this)
}

case class Optional(pattern: Pregex) extends Quantifier {
  override def regex: String = s"${pattern.repeatable}?"
}

case class OneOrMore(pattern: Pregex) extends Quantifier {
  override def regex: String = s"${pattern.repeatable}+"
}

case class ZeroOrMore(pattern: Pregex) extends Quantifier {
  override def regex: String = s"${pattern.repeatable}*"
}

case class AtLeast(pattern: Pregex, n: Int) extends Quantifier {
  Repetitions.requireValid(n)
  override def regex: String = s"${pattern.repeatable}{$n,}"
}

case class AtMost(pattern: Pregex, n: Int) extends Quantifier {
  Repetitions.requireValid(n)
  override def regex: String = s"${pattern.repeatable}{0,$n}"
}

case class AtLeastAtMost(pattern: Pregex, n: Int, m: Int) extends Quantifier {
  Repetitions.requireValid(n)
  require(n <= m, s"The minimum number of repetitions ($n) must not be greater than the maximum ($m)")
  override def regex: String = s"${pattern.repeatable}{$n,$m}"
}

case class Exactly(pattern: Pregex, n: Int) extends Quantifier {
  Repetitions.requireValid(n)
  override def regex: String = s"${pattern.repeatable}{$n}"
}

case class NonGreedy(pattern: Quantifier) extends Pregex {
  override def regex: String = s"${pattern.regex}?"
}

case class Possessive(pattern: Quantifier) extends Pregex {
  override def regex: String = s"${pattern.regex}+"
}

private object Repetitions {
  def requireValid(n: Int): Unit = require(n >= 0, s"The number of repetitions must not be negative, but was $n")
}
