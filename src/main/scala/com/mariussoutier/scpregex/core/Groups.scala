package com.mariussoutier.scpregex.core

import java.util.regex.Pattern
import scala.annotation.tailrec

/** A group that captures its text. */
sealed trait CapturingGroup extends Pregex {
  /** The same group with a changed content. */
  private[core] def mapContent(f: Pregex => Pregex): CapturingGroup

  override private[core] def asCapture: Option[CapturingGroup] = Some(this)
}

case class Capture(pattern: Pregex) extends CapturingGroup {
  override def regex: String = s"(${pattern.regex})"
  override private[core] def mapContent(f: Pregex => Pregex): CapturingGroup = Capture(f(pattern))
}

/** The name must start with an ASCII letter, followed by ASCII letters and digits only. */
case class NamedCapture(pattern: Pregex, name: String) extends CapturingGroup {
  GroupName.requireValid(name)
  override def regex: String = s"(?<$name>${pattern.regex})"
  override private[core] def mapContent(f: Pregex => Pregex): CapturingGroup = NamedCapture(f(pattern), name)
}

case class Group(pattern: Pregex) extends Pregex {
  override def regex: String = s"(?:${pattern.regex})"
  override private[core] def asCapture: Option[CapturingGroup] = pattern.asCapture
}

case class AtomicGroup(pattern: Pregex) extends Pregex {
  override def regex: String = s"(?>${pattern.regex})"
  override private[core] def asCapture: Option[CapturingGroup] = pattern.asCapture.map(_.mapContent(AtomicGroup(_)))
}

/**
 * Refers to a captured group. The first group has the index 1.
 *
 * The index counts all groups of the complete pattern, so it can refer to a different group after the pattern is
 * combined with others. A [[NamedBackreference]] always refers to the same group. If the group doesn't exist, using
 * the complete pattern throws an `IllegalArgumentException`.
 *
 * From index 10, the group must also come before the reference, because Java would read `\11` as group 1 followed by
 * the text `1`. Otherwise, using the complete pattern throws the same exception.
 */
case class Backreference(index: Int) extends Pregex {
  require(index >= 1, s"Group index must be at least 1, but was $index")
  override def regex: String = s"\\$index"
}

object Backreference {
  /** A reference, and a regex with only the groups that are opened before it. */
  private case class Position(index: Int, groupsBefore: Vector[String])

  /**
   * Checks all references in the pattern.
   *
   * Java accepts an index without a group, which never matches. An index with several digits must refer to a group that
   * is opened before the reference. Otherwise, Java reads it as a shorter index followed by digits.
   *
   * @param compiled the complete pattern
   */
  private[core] def requireValid(pattern: Pregex, compiled: Pattern): Unit = {
    val groupCount = compiled.matcher("").groupCount()
    positions(pattern).foreach { case Position(index, groupsBefore) =>
      require(
        index <= groupCount,
        s"Group $index doesn't exist, the number of groups is $groupCount: ${compiled.pattern}"
      )
      require(
        index < 10 || index <= Pattern.compile(groupsBefore.mkString, compiled.flags).matcher("").groupCount(),
        s"Group $index comes after the reference to it, which Java only supports up to group 9: ${compiled.pattern}"
      )
    }
  }

  private def positions(pattern: Pregex): List[Position] = {
    // Not recursive in the pattern, because it can be deeply nested. Visits the parts in the order of the regex, each
    // with the flags that apply to it.
    @tailrec
    def search(remaining: List[(Pregex, String)], groups: Vector[String], found: List[Position]): List[Position] =
      remaining match {
        case Nil => found
        case (current, flags) :: rest =>
          def withFlags(patterns: Pregex*): List[(Pregex, String)] = patterns.map(_ -> flags).toList ::: rest
          current match {
            case Backreference(index) => search(rest, groups, Position(index, groups) :: found)
            case Capture(p) => search(withFlags(p), groups :+ "()", found)
            case NamedCapture(p, name) => search(withFlags(p), groups :+ s"(?<$name>)", found)
            // Only Java knows which groups it contains. In comments mode, a parenthesis can be part of a comment.
            case raw: RawPregex =>
              val regex = if (flags.isEmpty) raw.grouped else InlineFlag(raw, flags).regex
              search(rest, groups :+ regex, found)
            case InlineFlag(p, flag) => search((p, flags + flag) :: rest, groups, found)
            case PrecededBy(p, assertion) => search(withFlags(assertion, p), groups, found)
            case NotPrecededBy(p, assertion) => search(withFlags(assertion, p), groups, found)
            case Choice(patterns @ _*) => search(withFlags(patterns*), groups, found)
            case parent: Product =>
              val children = parent.productIterator.collect { case child: Pregex => child }.toList
              search(withFlags(children*), groups, found)
            case _ => search(rest, groups, found)
          }
      }
    search(List(pattern -> ""), Vector.empty, Nil)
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
