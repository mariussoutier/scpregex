package com.mariussoutier.scpregex.core

case class Optional(pattern: Pregex) extends Pregex {
  override def regex: String = s"(?:${pattern.regex})?"
}

case class OneOrMore(pattern: Pregex) extends Pregex {
  override def regex: String = s"(?:${pattern.regex})+"
}

case class ZeroOrMore(pattern: Pregex) extends Pregex {
  override def regex: String = s"(?:${pattern.regex})*"
}

case class AtLeast(pattern: Pregex, n: Int) extends Pregex {
  override def regex: String = s"(?:${pattern.regex}){$n,}"
}

case class AtMost(pattern: Pregex, n: Int) extends Pregex {
  override def regex: String = s"(?:${pattern.regex}){0,$n}"
}

case class AtLeastAtMost(pattern: Pregex, n: Int, m: Int) extends Pregex {
  override def regex: String = s"(?:${pattern.regex}){$n,$m}"
}

case class Exactly(pattern: Pregex, n: Int) extends Pregex {
  override def regex: String = s"(?:${pattern.regex}){$n}"
}

case class NonGreedy(pattern: Pregex) extends Pregex {
  override def regex: String = s"${pattern.regex}?"
}

case class Possessive(pattern: Pregex) extends Pregex {
  override def regex: String = s"${pattern.regex}+"
}
