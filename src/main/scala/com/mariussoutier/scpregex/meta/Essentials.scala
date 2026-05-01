package com.mariussoutier.scpregex.meta

import com.mariussoutier.scpregex.core._
import com.mariussoutier.scpregex.core.Pregex._

object Essentials {
  def IPv4(isExtensible: Boolean = false): Pregex = {
    val octet = AnyDigit.atLeastAtMost(1, 3)
    val pattern = octet + "." + octet + "." + octet + "." + octet
    if (isExtensible) pattern else MatchStart + pattern + MatchEnd
  }

  def HttpUrl(captureDomain: Boolean = false, isExtensible: Boolean = false): Pregex = {
    val httpProtocol = Optional(Pregex("http") + Optional("s") + "://")
    val www = Optional(Pregex("www."))
    val alphanum = AnyLetter | AnyDigit
    val domainName = alphanum + (alphanum | AnyFrom("-.")).atLeastAtMost(1, 61) + alphanum
    val tld = Pregex(".") + Either("com", "org", "net", "edu", "gov", "io")
    
    val domainPattern = if (captureDomain) Capture(domainName) else domainName
    val pattern = httpProtocol + www + domainPattern + tld
    
    if (isExtensible) pattern else MatchStart + pattern + MatchEnd
  }

  /**
   * Matches an email address.
   * Based on a simplified version of RFC 5322.
   */
  def Email(isExtensible: Boolean = false): Pregex = {
    val user = (AnyLetter | AnyDigit | AnyFrom("._%+-")).oneOrMore
    val domain = (AnyLetter | AnyDigit | AnyFrom(".-")).oneOrMore
    val tld = AnyLetter.atLeast(2)
    val pattern = user + "@" + domain + "." + tld
    if (isExtensible) pattern else MatchStart + pattern + MatchEnd
  }

  /**
   * Matches a hexadecimal color code (e.g., #abc, #AABBCC).
   */
  def HexColor(isExtensible: Boolean = false): Pregex = {
    val hexDigit = AnyDigit | AnyFrom("abcdefABCDEF")
    val pattern = Pregex("#") + (hexDigit.exactly(6) | hexDigit.exactly(3)).group
    if (isExtensible) pattern else MatchStart + pattern + MatchEnd
  }
  
  /**
   * Matches an ISO 8601 date (YYYY-MM-DD).
   */
  def Date(isExtensible: Boolean = false): Pregex = {
    val year = AnyDigit.exactly(4)
    val month = AnyDigit.exactly(2)
    val day = AnyDigit.exactly(2)
    val pattern = year + "-" + month + "-" + day
    if (isExtensible) pattern else MatchStart + pattern + MatchEnd
  }

  /**
   * Matches a 24-hour time (HH:MM or HH:MM:SS).
   */
  def Time(includeSeconds: Boolean = false, isExtensible: Boolean = false): Pregex = {
    val hours = AnyDigit.exactly(2)
    val minutes = AnyDigit.exactly(2)
    val seconds = AnyDigit.exactly(2)
    val pattern = hours + ":" + minutes + (if (includeSeconds) Pregex(":") + seconds else Pregex("")).group
    if (isExtensible) pattern else MatchStart + pattern + MatchEnd
  }

  /**
   * Matches a UUID/GUID.
   */
  def Uuid(isExtensible: Boolean = false): Pregex = {
    val hex = AnyDigit | AnyFrom("abcdefABCDEF")
    val pattern = hex.exactly(8) + "-" + hex.exactly(4) + "-" + hex.exactly(4) + "-" + hex.exactly(4) + "-" + hex.exactly(12)
    if (isExtensible) pattern else MatchStart + pattern + MatchEnd
  }
}
