package com.mariussoutier.scpregex

import org.scalatest.Assertions

trait StackSafety { this: Assertions =>

  /** Fails the test on a stack overflow. ScalaTest would otherwise abort the whole suite. */
  def stackSafe[A](result: => A): A =
    try result
    catch { case _: StackOverflowError => fail("Stack overflow") }
}
