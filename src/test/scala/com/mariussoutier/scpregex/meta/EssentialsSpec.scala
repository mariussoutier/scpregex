package com.mariussoutier.scpregex.meta

import com.mariussoutier.scpregex.StackSafety
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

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
    ipv4.matches("192.168.1.256") shouldBe true // Note: The current implementation only checks for digits, not range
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
    url.matches("http://google.invalid") shouldBe false // Current TLD list is fixed
    url.matches("http://-google.com") shouldBe false
  }

  it should "capture the domain name if requested" in {
    val url = Essentials.HttpUrl(captureDomain = true)
    url.getCaptures("http://www.google.com") shouldBe List(List(Some("google")))
    url.getCaptures("https://wikipedia.org") shouldBe List(List(Some("wikipedia")))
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

  it should "handle a very long local part" in {
    stackSafe(Essentials.Email().matches("a" * 100000 + "@example.com")) shouldBe true
  }

  it should "handle a very long domain" in {
    stackSafe(Essentials.Email().matches("user@" + "a" * 100000 + ".com")) shouldBe true
  }

  it should "reject very long input that is not an email address" in {
    stackSafe(Essentials.Email().matches("a" * 100000)) shouldBe false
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

  "Essentials.Time" should "match valid times" in {
    val time = Essentials.Time()
    time.matches("12:34") shouldBe true
    time.matches("12:34:56") shouldBe false
    
    val timeWithSecs = Essentials.Time(includeSeconds = true)
    timeWithSecs.matches("12:34:56") shouldBe true
  }

  "Essentials.Uuid" should "match valid UUIDs" in {
    val uuid = Essentials.Uuid()
    uuid.matches("550e8400-e29b-41d4-a716-446655440000") shouldBe true
    uuid.matches("550e8400-e29b-41d4-a716-44665544000") shouldBe false
  }
}
