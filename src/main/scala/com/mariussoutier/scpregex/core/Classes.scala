package com.mariussoutier.scpregex.core

/**
 * Matches exactly one character out of a set.
 *
 * A [[Choice]] between character classes is merged into a single class: `AnyDigit | AnyFrom("ab")` becomes
 * `[\d[ab]]`. Repeating a single class is a loop in Java, while repeating an alternation is recursive and
 * overflows the stack on long input.
 *
 * This only works if the regex of every character class keeps its meaning inside `[...]`. For example, `.` does not,
 * because it is a literal dot there. That's why this trait is sealed. For your own classes, combine [[AnyFrom]],
 * [[AnyBetween]] and the predefined ones with `|`, [[and]], [[except]] and [[negate]].
 */
sealed trait CharacterClass extends Pregex {
  /** Matches any one character that this class doesn't match. */
  def negate: CharacterClass

  /** The classes that this one adds to a [[Union]]. */
  private[core] def members: Vector[CharacterClass] = Vector(this)

  /** Matches a character that is in this class or in the other one. The result is a single class again. */
  def |(other: CharacterClass): CharacterClass = Union(members ++ other.members)

  /** Matches a character that is in both classes. */
  def and(other: CharacterClass): CharacterClass = Intersection(this, other)

  /** Matches a character that is in this class, but not in the other one: `AnyLetter.except(AnyFrom("aeiou"))`. */
  def except(other: CharacterClass): CharacterClass = and(other.negate)
}

/** Any character that is in at least one of the classes. Created with `|`, which never leaves it empty. */
private[core] case class Union(classes: Vector[CharacterClass]) extends CharacterClass {
  override def regex: String = classes.map(_.regex).mkString("[", "", "]")
  override def negate: CharacterClass = Negated(this)
  override private[core] def members: Vector[CharacterClass] = classes
}

/** Any character that is in both classes. */
private[core] case class Intersection(left: CharacterClass, right: CharacterClass) extends CharacterClass {
  override def regex: String = s"[${left.regex}&&${right.regex}]"
  override def negate: CharacterClass = Negated(this)
}

/** Any character that is not in the class. Only for combined classes, the others have their own negated version. */
private[core] case class Negated(characterClass: CharacterClass) extends CharacterClass {
  override def regex: String = s"[^${characterClass.regex}]"
  override def negate: CharacterClass = characterClass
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

/**
 * Any one character from `first` to `last`, including both: `AnyBetween('a', 'f')`.
 *
 * The order is that of the character codes, so `AnyBetween('A', 'z')` also contains `_` and other special characters.
 */
case class AnyBetween(first: Char, last: Char) extends CharacterClass {
  CharacterSet.requireValidRange(first, last)
  override def regex: String = s"[${CharacterSet.range(first, last)}]"
  override def negate: CharacterClass = AnyButBetween(first, last)
}

/** Any one character except those from `first` to `last`. */
case class AnyButBetween(first: Char, last: Char) extends CharacterClass {
  CharacterSet.requireValidRange(first, last)
  override def regex: String = s"[^${CharacterSet.range(first, last)}]"
  override def negate: CharacterClass = AnyBetween(first, last)
}

private object CharacterSet {
  // `&&` is an intersection in Java, and whitespace and `#` have a special meaning in comments mode
  private val special = "[]-^\\.&#"

  def escape(chars: String): String = chars.flatMap { c =>
    if (special.contains(c) || c.isWhitespace) s"\\$c" else c.toString
  }

  def range(first: Char, last: Char): String = s"${escape(first.toString)}-${escape(last.toString)}"

  def requireValidRange(first: Char, last: Char): Unit =
    require(first <= last, s"The first character ('$first') must not come after the last one ('$last')")
}

/** Any character except line breaks. Not a [[CharacterClass]], because `.` is a literal dot inside `[...]`. */
case object Any extends Pregex {
  override def regex: String = "."
}
