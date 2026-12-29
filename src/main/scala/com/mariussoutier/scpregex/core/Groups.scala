package com.mariussoutier.scpregex.core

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

/** Refers to a captured group. The first group has the index 1. */
case class Backreference(index: Int) extends Pregex {
  require(index >= 1, s"Group index must be at least 1, but was $index")
  override def regex: String = s"\\$index"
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
