package com.mariussoutier.scpregex.meta

import com.mariussoutier.scpregex.StackSafety
import com.mariussoutier.scpregex.core.{MatchEnd, MatchStart}
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

import scala.concurrent.duration._

class EssentialsSpec extends AnyFlatSpec with Matchers with StackSafety {

  "Essentials.IPv4" should "match valid IPv4 addresses" in {
    val ipv4 = Essentials.IPv4()
    ipv4.matches("192.168.1.1") shouldBe true
    ipv4.matches("0.0.0.0") shouldBe true
    ipv4.matches("255.255.255.255") shouldBe true
    ipv4.matches("127.0.0.1") shouldBe true
  }

  it should "not match invalid IPv4 addresses" in {
    val ipv4 = Essentials.IPv4()
    ipv4.matches("192.168.1") shouldBe false // too short
    ipv4.matches("192.168.1.1.1") shouldBe false // too long
    ipv4.matches("192.168.1.a") shouldBe false // invalid chars
  }

  it should "not match octets above 255" in {
    val invalid = List("192.168.1.256", "256.0.0.1", "1.300.1.1", "999.999.999.999")
    invalid.filter(Essentials.IPv4().matches) shouldBe empty
  }

  it should "not match octets with leading zeros" in {
    val invalid = List("192.168.001.001", "01.2.3.4", "1.2.3.00")
    invalid.filter(Essentials.IPv4().matches) shouldBe empty
  }

  it should "match every octet from 0 to 255" in {
    (0 to 255).map(n => s"$n.$n.$n.$n").filterNot(Essentials.IPv4().matches) shouldBe empty
  }

  it should "find the whole address in a text if extensible" in {
    Essentials.IPv4(isExtensible = true).findIn("from 192.168.100.255 to") shouldBe Some("192.168.100.255")
  }

  "Essentials.HttpUrl" should "match valid HTTP/HTTPS URLs" in {
    val url = Essentials.HttpUrl()
    url.matches("http://google.com") shouldBe true
    url.matches("https://www.google.com") shouldBe true
    url.matches("www.google.com") shouldBe true
    url.matches("google.com") shouldBe true
    url.matches("http://wikipedia.org") shouldBe true
    url.matches("https://github.io") shouldBe true
  }

  it should "not match invalid URLs" in {
    val url = Essentials.HttpUrl()
    url.matches("ftp://google.com") shouldBe false
    url.matches("http://-google.com") shouldBe false
  }

  it should "capture the domain name if requested" in {
    val url = Essentials.HttpUrl(captureDomain = true)
    url.findCapturesIn("http://www.google.com") shouldBe List(List(Some("google")))
    url.findCapturesIn("https://wikipedia.org") shouldBe List(List(Some("wikipedia")))
  }

  it should "not capture anything by default" in {
    Essentials.HttpUrl().findCapturesIn("http://www.google.com") shouldBe List(List())
  }

  it should "match other top-level domains" in {
    val valid = List(
      "https://soutier.de",
      "https://scala-lang.dev",
      "https://www.bbc.co.uk",
      "http://google.invalid",
      "https://a.xn--p1ai"
    )
    valid.filterNot(Essentials.HttpUrl().matches) shouldBe empty
  }

  it should "not match without a valid top-level domain" in {
    val invalid =
      List("http://google", "http://google.c", "http://google.123", "http://google.xn--", "http://google.xn--a-")
    invalid.filter(Essentials.HttpUrl().matches) shouldBe empty
  }

  it should "find the whole URL in a text if extensible" in {
    val url = Essentials.HttpUrl(isExtensible = true)
    url.findIn("see https://a.xn--p1ai:80/b?c#d for more") shouldBe Some("https://a.xn--p1ai:80/b?c#d")
  }

  it should "include punctuation after the path if extensible" in {
    val url = Essentials.HttpUrl(isExtensible = true)
    url.findIn("see https://google.com/docs.") shouldBe Some("https://google.com/docs.")
    url.findIn("see https://google.com.") shouldBe Some("https://google.com")
  }

  it should "match short domain names" in {
    val valid = List("https://x.com", "https://hp.com")
    valid.filterNot(Essentials.HttpUrl().matches) shouldBe empty
  }

  it should "match ports, paths, queries and fragments" in {
    val valid = List(
      "https://google.com/",
      "https://github.com/scala/scala",
      "https://google.com/search?q=scala&hl=en",
      "https://google.com?q=scala",
      "https://google.com/docs#intro",
      "http://google.com:8080/health"
    )
    valid.filterNot(Essentials.HttpUrl().matches) shouldBe empty
  }

  it should "not match malformed domain names" in {
    val invalid = List("http://a..b.com", "http://google-.com", "http://a.-b.com", "http://a-.b.com")
    invalid.filter(Essentials.HttpUrl().matches) shouldBe empty
  }

  it should "capture only the domain name if the URL has a path" in {
    val url = Essentials.HttpUrl(captureDomain = true)
    url.findCapturesIn("https://www.google.com/search?q=scala") shouldBe List(List(Some("google")))
  }

  it should "ignore the case of the protocol, www and international top-level domains" in {
    val valid = List("HTTP://google.com", "Https://GOOGLE.COM", "https://a.XN--p1ai")
    valid.filterNot(Essentials.HttpUrl().matches) shouldBe empty
    Essentials.HttpUrl(captureDomain = true).findCapturesIn("https://WWW.google.com") shouldBe
      List(List(Some("google")))
  }

  it should "match every port from 1 to 65535" in {
    val url = Essentials.HttpUrl()
    (1 to 65535).filterNot(port => url.matches(s"google.com:$port")) shouldBe empty
  }

  it should "not match ports that are out of range or have leading zeros" in {
    val url = Essentials.HttpUrl()
    (65536 to 100000).filter(port => url.matches(s"google.com:$port")) shouldBe empty
    List("", "0", "00000", "080").filter(port => url.matches(s"google.com:$port")) shouldBe empty
  }

  it should "find the whole port in a text if extensible" in {
    val url = Essentials.HttpUrl(isExtensible = true)
    List("80", "8080", "10000", "59999", "65535").foreach { port =>
      url.findIn(s"see google.com:$port for more") shouldBe Some(s"google.com:$port")
    }
  }

  "Essentials.Email" should "match valid email addresses" in {
    val email = Essentials.Email()
    email.matches("test@example.com") shouldBe true
    email.matches("user.name+tag@domain.co.uk") shouldBe true
    email.matches("123@digit.net") shouldBe true
  }

  it should "not match invalid email addresses" in {
    val email = Essentials.Email()
    email.matches("invalid-email") shouldBe false
    email.matches("@no-user.com") shouldBe false
    email.matches("no-at-sign.com") shouldBe false
    email.matches("user@.com") shouldBe false
  }

  it should "ignore the case of international top-level domains" in {
    Essentials.Email().matches("user@example.XN--p1ai") shouldBe true
  }

  it should "only match single dots within the local part" in {
    val invalid = List(".", "..", ".a", "a.", "a..b").map(_ + "@example.com")
    invalid.filter(Essentials.Email().matches) shouldBe empty
    val valid = List("a.b", "a.b.c", "_", "a.-").map(_ + "@example.com")
    valid.filterNot(Essentials.Email().matches) shouldBe empty
  }

  it should "limit the local part to 64 characters" in {
    Essentials.Email().matches("a." * 31 + "aa@example.com") shouldBe true
    Essentials.Email().matches("a." * 32 + "a@example.com") shouldBe false
    Essentials.Email().matches("a" * 64 + "@example.com") shouldBe true
    Essentials.Email().matches("a" * 65 + "@example.com") shouldBe false
    stackSafe(Essentials.Email().matches("a" * 100000 + "@example.com")) shouldBe false
    Essentials.Email(isExtensible = true).findIn("b" + "a" * 64 + "@example.com") shouldBe
      Some("a" * 64 + "@example.com")
  }

  it should "search long text without an email address in linear time" in {
    // Takes well below a second. With an unlimited local part, it took more than 30 seconds.
    val deadline = 10.seconds.fromNow
    Essentials.Email(isExtensible = true).findIn("a" * 100000) shouldBe None
    deadline.hasTimeLeft() shouldBe true
  }

  it should "not match malformed domains" in {
    val invalid = List("user@a..b.com", "user@-a.com", "user@a-.com", "user@a.-b.com", "user@a.com-")
    invalid.filter(Essentials.Email().matches) shouldBe empty
  }

  it should "match domains up to the maximum length" in {
    val valid = List("user@" + "a" * 63 + ".com", "user@" + "a." * 125 + "com")
    valid.filterNot(Essentials.Email().matches) shouldBe empty
  }

  it should "reject a very long domain" in {
    val email = Essentials.Email()
    stackSafe(email.matches("user@" + "a" * 100000 + ".com")) shouldBe false
    stackSafe(email.matches("user@" + "a." * 100000 + "com")) shouldBe false
  }

  it should "reject very long input that is not an email address" in {
    stackSafe(Essentials.Email().matches("a" * 100000)) shouldBe false
  }

  "Essentials.HttpUrl and Essentials.Email" should "limit the top-level domain to 63 characters" in {
    val patterns = List(Essentials.HttpUrl() -> "https://example.", Essentials.Email() -> "user@example.")
    patterns.foreach { case (pattern, prefix) =>
      pattern.matches(prefix + "a" * 63) shouldBe true
      pattern.matches(prefix + "a" * 64) shouldBe false
    }
  }

  "Essentials.HexColor" should "match valid hex color codes" in {
    val hex = Essentials.HexColor()
    hex.matches("#abc") shouldBe true
    hex.matches("#ABC") shouldBe true
    hex.matches("#123456") shouldBe true
    hex.matches("#A1B2C3") shouldBe true
  }

  it should "not match invalid hex color codes" in {
    val hex = Essentials.HexColor()
    hex.matches("abc") shouldBe false // missing #
    hex.matches("#ab") shouldBe false // too short
    hex.matches("#abcd") shouldBe false // wrong length
    hex.matches("#12345") shouldBe false // wrong length
    hex.matches("#1234567") shouldBe false // too long
    hex.matches("#ggg") shouldBe false // invalid hex chars
  }

  "Essentials.Date" should "match valid dates" in {
    val date = Essentials.Date()
    date.matches("2024-03-21") shouldBe true
    date.matches("2024-03-2") shouldBe false
    date.matches("24-03-21") shouldBe false
  }

  it should "not match months or days that are out of range" in {
    val invalid = List("2026-99-99", "2026-00-10", "2026-13-10", "2026-01-00", "2026-01-32")
    invalid.filter(Essentials.Date().matches) shouldBe empty
  }

  it should "not check the length of the month" in {
    Essentials.Date().matches("2026-02-30") shouldBe true
  }

  it should "match line by line with explicit boundaries" in {
    val lines = "2026-01-01\n2026-01-02"
    Essentials.Date().multiline.findAllIn(lines) shouldBe empty
    (MatchStart + Essentials.Date(isExtensible = true) + MatchEnd).multiline.findAllIn(lines) shouldBe
      List("2026-01-01", "2026-01-02")
  }

  it should "match every day of a year" in {
    val days = Iterator.iterate(java.time.LocalDate.of(2024, 1, 1))(_.plusDays(1)).takeWhile(_.getYear == 2024)
    days.map(_.toString).filterNot(Essentials.Date().matches).toList shouldBe empty
  }

  "Essentials.Time" should "match valid times" in {
    val time = Essentials.Time()
    time.matches("12:34") shouldBe true
    time.matches("12:34:56") shouldBe false

    val timeWithSecs = Essentials.Time(includeSeconds = true)
    timeWithSecs.matches("12:34:56") shouldBe true
  }

  it should "not match times that are out of range" in {
    val invalid = List("99:99", "24:00", "12:60")
    invalid.filter(Essentials.Time().matches) shouldBe empty
    val invalidWithSeconds = List("99:99:99", "24:00:00", "12:60:00", "12:00:60")
    invalidWithSeconds.filter(Essentials.Time(includeSeconds = true).matches) shouldBe empty
  }

  it should "match every minute of a day" in {
    val times = for (h <- 0 to 23; m <- 0 to 59) yield f"$h%02d:$m%02d"
    times.filterNot(Essentials.Time().matches) shouldBe empty
  }

  "Essentials.Uuid" should "match valid UUIDs" in {
    val uuid = Essentials.Uuid()
    uuid.matches("550e8400-e29b-41d4-a716-446655440000") shouldBe true
    uuid.matches("550e8400-e29b-41d4-a716-44665544000") shouldBe false
  }

  "All essentials" should "not accept a trailing newline" in {
    val examples = List(
      Essentials.IPv4() -> "127.0.0.1",
      Essentials.HttpUrl() -> "https://google.com",
      Essentials.Email() -> "test@example.com",
      Essentials.HexColor() -> "#abc",
      Essentials.Date() -> "2024-03-21",
      Essentials.Time() -> "12:34",
      Essentials.Uuid() -> "550e8400-e29b-41d4-a716-446655440000"
    )
    examples.collect { case (p, text) if p.findIn(text).isEmpty => text } shouldBe empty
    examples.collect { case (p, text) if p.findIn(text + "\n").isDefined => text } shouldBe empty
  }
}
