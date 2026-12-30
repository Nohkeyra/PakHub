package com.example

import org.junit.Assert.fail
import org.junit.Test

class GagalSengajaTest {
  @Test fun `fails on purpose, to prove that the release gate holds`() = fail("on purpose")
}
