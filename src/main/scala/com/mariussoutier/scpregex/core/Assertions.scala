package com.mariussoutier.scpregex.core

case class FollowedBy(pattern: Pregex, assertion: Pregex) extends Pregex {
  override def regex: String = s"${pattern.grouped}(?=${assertion.regex})"
}

case class NotFollowedBy(pattern: Pregex, assertion: Pregex) extends Pregex {
  override def regex: String = s"${pattern.grouped}(?!${assertion.regex})"
}

/** The groups of the assertion are numbered before those of the pattern. */
case class PrecededBy(pattern: Pregex, assertion: Pregex) extends Pregex {
  override def regex: String = s"(?<=${assertion.regex})${pattern.grouped}"
}

/** The groups of the assertion are numbered before those of the pattern. */
case class NotPrecededBy(pattern: Pregex, assertion: Pregex) extends Pregex {
  override def regex: String = s"(?<!${assertion.regex})${pattern.grouped}"
}

/**
 * The start of the text, or of each line with `multiline`.
 *
 * With `multiline`, Java never matches it at the end of the text. This includes an empty text, so
 * `MatchStart.multiline.matches("")` is false.
 */
case object MatchStart extends Pregex {
  override def regex: String = "^"
}

/**
 * The end of the text, or of each line with `multiline`.
 *
 * Without `multiline`, it also matches before a line break at the end of the text: `AnyDigit + MatchEnd` finds `1` in
 * `"1\n"`. Use [[InputEnd]] to only match at the very end.
 */
case object MatchEnd extends Pregex {
  override def regex: String = "$"
}

/**
 * The start or end of a word.
 *
 * Only ASCII letters, digits and `_` belong to a word (before Java 19, also other letters). To always include letters
 * such as `ü`, apply `unicodeCharClass` to the whole pattern.
 */
case object WordBoundary extends Pregex {
  override def regex: String = "\\b"
}

/** Any position that is not a [[WordBoundary]]. */
case object NonWordBoundary extends Pregex {
  override def regex: String = "\\B"
}

/** The start of the text, even with `multiline`. */
case object InputStart extends Pregex {
  override def regex: String = "\\A"
}

/** The very end of the text, even with `multiline`. */
case object InputEnd extends Pregex {
  override def regex: String = "\\z"
}

/** The end of the text, or before a line break at the end, even with `multiline`. */
case object InputEndBeforeNewline extends Pregex {
  override def regex: String = "\\Z"
}
