package com.mariussoutier.scpregex.core

case class FollowedBy(pattern: Pregex, assertion: Pregex) extends Pregex {
  override def regex: String = s"${pattern.grouped}(?=${assertion.regex})"
}

case class NotFollowedBy(pattern: Pregex, assertion: Pregex) extends Pregex {
  override def regex: String = s"${pattern.grouped}(?!${assertion.regex})"
}

case class PrecededBy(pattern: Pregex, assertion: Pregex) extends Pregex {
  override def regex: String = s"(?<=${assertion.regex})${pattern.grouped}"
}

case class NotPrecededBy(pattern: Pregex, assertion: Pregex) extends Pregex {
  override def regex: String = s"(?<!${assertion.regex})${pattern.grouped}"
}

case object MatchStart extends Pregex {
  override def regex: String = "^"
}

case object MatchEnd extends Pregex {
  override def regex: String = "$"
}

case object WordBoundary extends Pregex {
  override def regex: String = "\\b"
}

case object NonWordBoundary extends Pregex {
  override def regex: String = "\\B"
}

case object InputStart extends Pregex {
  override def regex: String = "\\A"
}

case object InputEnd extends Pregex {
  override def regex: String = "\\z"
}

case object InputEndBeforeNewline extends Pregex {
  override def regex: String = "\\Z"
}
