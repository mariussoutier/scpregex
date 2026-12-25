package com.mariussoutier.scpregex.core

trait CharacterClass extends Pregex {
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

case object AnyLetter extends CharacterClass {
  override def regex: String = "[a-zA-Z]"
  override def negate: CharacterClass = AnyButLetter
}

case object AnyButLetter extends CharacterClass {
  override def regex: String = "[^a-zA-Z]"
  override def negate: CharacterClass = AnyLetter
}

case object AnyLowercaseLetter extends CharacterClass {
  override def regex: String = "[a-z]"
  override def negate: CharacterClass = AnyButLowercaseLetter
}

case object AnyButLowercaseLetter extends CharacterClass {
  override def regex: String = "[^a-z]"
  override def negate: CharacterClass = AnyLowercaseLetter
}

case object AnyUppercaseLetter extends CharacterClass {
  override def regex: String = "[A-Z]"
  override def negate: CharacterClass = AnyButUppercaseLetter
}

case object AnyButUppercaseLetter extends CharacterClass {
  override def regex: String = "[^A-Z]"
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
    if (chars.isEmpty) "(?!)" else s"[${CharacterSet.escape(chars)}]"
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

case object Any extends CharacterClass {
  override def regex: String = "."
  override def negate: CharacterClass = throw new UnsupportedOperationException("Any cannot be negated")
}
