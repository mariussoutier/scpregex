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

case class AnyFrom(chars: String) extends CharacterClass {
  override def regex: String = {
    val escaped = chars.flatMap {
      case '[' => "\\["
      case ']' => "\\]"
      case '-' => "\\-"
      case '^' => "\\^"
      case '\\' => "\\\\"
      case '.' => "\\."
      case c => c.toString
    }
    s"[$escaped]"
  }
  override def negate: CharacterClass = AnyButFrom(chars)
}

case class AnyButFrom(chars: String) extends CharacterClass {
  override def regex: String = {
    val escaped = chars.flatMap {
      case '[' => "\\["
      case ']' => "\\]"
      case '-' => "\\-"
      case '^' => "\\^"
      case '\\' => "\\\\"
      case '.' => "\\."
      case c => c.toString
    }
    s"[^$escaped]"
  }
  override def negate: CharacterClass = AnyFrom(chars)
}

case object Any extends CharacterClass {
  override def regex: String = "."
  override def negate: CharacterClass = throw new UnsupportedOperationException("Any cannot be negated")
}
