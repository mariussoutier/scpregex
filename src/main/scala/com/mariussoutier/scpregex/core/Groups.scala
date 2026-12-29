package com.mariussoutier.scpregex.core

import scala.annotation.tailrec

case class Capture(pattern: Pregex) extends Pregex {
  override def regex: String = s"(${pattern.regex})"
  // Without another group around it: in `(?:(a))+`, Java can report the wrong repetition as captured
  override private[core] def repeatable: String = regex
}

/** The name must start with an ASCII letter, followed by ASCII letters and digits only. */
case class NamedCapture(pattern: Pregex, name: String) extends Pregex {
  GroupName.requireValid(name)
  override def regex: String = s"(?<$name>${pattern.regex})"
  override private[core] def repeatable: String = regex
}

case class Group(pattern: Pregex) extends Pregex {
  override def regex: String = s"(?:${pattern.regex})"
}

case class AtomicGroup(pattern: Pregex) extends Pregex {
  override def regex: String = s"(?>${pattern.regex})"
}

/**
 * Refers to a captured group. The first group has the index 1.
 *
 * The index counts all groups of the complete pattern, so it can refer to a different group after the pattern is
 * combined with others. A [[NamedBackreference]] always refers to the same group. If the group doesn't exist, using
 * the complete pattern throws an `IllegalArgumentException`.
 */
case class Backreference(index: Int) extends Pregex {
  require(index >= 1, s"Group index must be at least 1, but was $index")
  override def regex: String = s"\\$index"
}

object Backreference {
  /** The highest index that is used anywhere in the pattern, or 0. */
  private[core] def highestIndex(pattern: Pregex): Int = {
    // Not recursive in the pattern, because it can be deeply nested
    @tailrec
    def search(remaining: List[Pregex], highest: Int): Int = remaining match {
      case Nil => highest
      case Backreference(index) :: rest => search(rest, highest.max(index))
      case Choice(patterns @ _*) :: rest => search(patterns.toList ::: rest, highest)
      case (parent: Product) :: rest =>
        search(parent.productIterator.collect { case child: Pregex => child }.toList ::: rest, highest)
      case _ :: rest => search(rest, highest)
    }
    search(List(pattern), 0)
  }
}

/** Refers to a [[NamedCapture]], with the same rules for the name. */
case class NamedBackreference(name: String) extends Pregex {
  GroupName.requireValid(name)
  override def regex: String = s"\\k<$name>"
}

private object GroupName {
  /** The name is not escaped in the regex, so any other character could change the pattern. */
  def requireValid(name: String): Unit =
    require(name.matches("[a-zA-Z][a-zA-Z0-9]*"), s"Invalid group name: '$name'")
}
