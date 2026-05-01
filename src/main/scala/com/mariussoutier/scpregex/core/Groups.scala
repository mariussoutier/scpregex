package com.mariussoutier.scpregex.core

case class Capture(pattern: Pregex) extends Pregex {
  override def regex: String = s"(${pattern.regex})"
}

case class NamedCapture(pattern: Pregex, name: String) extends Pregex {
  override def regex: String = s"(?<$name>${pattern.regex})"
}

case class Group(pattern: Pregex) extends Pregex {
  override def regex: String = s"(?:${pattern.regex})"
}

case class AtomicGroup(pattern: Pregex) extends Pregex {
  override def regex: String = s"(?>${pattern.regex})"
}

case class Backreference(index: Int) extends Pregex {
  override def regex: String = s"\\$index"
}

case class NamedBackreference(name: String) extends Pregex {
  override def regex: String = s"\\k<$name>"
}
