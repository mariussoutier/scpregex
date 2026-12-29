package com.mariussoutier.scpregex.core

/**
 * Matches exactly one character out of a set.
 *
 * A [[Choice]] between character classes is merged into a single class: `AnyDigit | AnyFrom("ab")` becomes
 * `[\d[ab]]`. Repeating a single class is a loop in Java, while repeating an alternation is recursive and
 * overflows the stack on long input.
 *
 * This only works if the regex of every character class keeps its meaning inside `[...]`. For example, `.` does not,
 * because it is a literal dot there. That's why this trait is sealed. For your own classes, use [[AnyFrom]] or
 * `Pregex.raw("[a-f]")`.
 */
sealed trait CharacterClass extends Pregex {
  def negate: CharacterClass
}

case object AnyDigit extends CharacterClass {
  override def regex: String = "\\d"
  override def negate: CharacterClass = AnyButDigit
}

case object AnyButDigit extends CharacterClass {
  override def regex: String = "\\D"
  override def negate: CharacterClass = AnyDigit
}

case object AnyWordChar extends CharacterClass {
  override def regex: String = "\\w"
  override def negate: CharacterClass = AnyButWordChar
}

case object AnyButWordChar extends CharacterClass {
  override def regex: String = "\\W"
  override def negate: CharacterClass = AnyWordChar
}

/** An ASCII letter. For all letters, such as `ü`, use `AnyLetter.unicodeCharClass`. */
case object AnyLetter extends CharacterClass {
  override def regex: String = "\\p{Alpha}"
  override def negate: CharacterClass = AnyButLetter
}

case object AnyButLetter extends CharacterClass {
  override def regex: String = "\\P{Alpha}"
  override def negate: CharacterClass = AnyLetter
}

/** An ASCII lowercase letter, or any other one with `unicodeCharClass`. */
case object AnyLowercaseLetter extends CharacterClass {
  override def regex: String = "\\p{Lower}"
  override def negate: CharacterClass = AnyButLowercaseLetter
}

case object AnyButLowercaseLetter extends CharacterClass {
  override def regex: String = "\\P{Lower}"
  override def negate: CharacterClass = AnyLowercaseLetter
}

/** An ASCII uppercase letter, or any other one with `unicodeCharClass`. */
case object AnyUppercaseLetter extends CharacterClass {
  override def regex: String = "\\p{Upper}"
  override def negate: CharacterClass = AnyButUppercaseLetter
}

case object AnyButUppercaseLetter extends CharacterClass {
  override def regex: String = "\\P{Upper}"
  override def negate: CharacterClass = AnyUppercaseLetter
}

case object AnyWhitespace extends CharacterClass {
  override def regex: String = "\\s"
  override def negate: CharacterClass = AnyButWhitespace
}

case object AnyButWhitespace extends CharacterClass {
  override def regex: String = "\\S"
  override def negate: CharacterClass = AnyWhitespace
}

/** Any one of the given characters. An empty set never matches. */
case class AnyFrom(chars: String) extends CharacterClass {
  override def regex: String =
    if (chars.isEmpty) "[^\\s\\S]" else s"[${CharacterSet.escape(chars)}]"
  override def negate: CharacterClass = AnyButFrom(chars)
}

/** Any one character except the given ones. An empty set matches every character, including line breaks. */
case class AnyButFrom(chars: String) extends CharacterClass {
  override def regex: String =
    if (chars.isEmpty) "[\\s\\S]" else s"[^${CharacterSet.escape(chars)}]"
  override def negate: CharacterClass = AnyFrom(chars)
}

private object CharacterSet {
  // `&&` is an intersection in Java, and whitespace and `#` have a special meaning in comments mode
  private val special = "[]-^\\.&#"

  def escape(chars: String): String = chars.flatMap { c =>
    if (special.contains(c) || c.isWhitespace) s"\\$c" else c.toString
  }
}

/** Any character except line breaks. Not a [[CharacterClass]], because `.` is a literal dot inside `[...]`. */
case object Any extends Pregex {
  override def regex: String = "."
}
