package com.tvguide.app.domain.appearance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The hex field of the Custom colour panel: exactly six hex digits, with or without "#". */
class HexColorTest {
    @Test
    fun `six digits with a hash give the opaque colour`() {
        assertEquals(0xFF3A7BFF.toInt(), HexColor.parse("#3A7BFF"))
    }

    @Test
    fun `the hash is optional and letters can be lower case`() {
        assertEquals(0xFF3A7BFF.toInt(), HexColor.parse("3a7bff"))
        assertEquals(0xFFABCDEF.toInt(), HexColor.parse("#aBcDeF"))
    }

    @Test
    fun `spaces around the text are ignored`() {
        assertEquals(0xFF000000.toInt(), HexColor.parse("  #000000 "))
    }

    @Test
    fun `black and white are valid`() {
        assertEquals(0xFF000000.toInt(), HexColor.parse("#000000"))
        assertEquals(0xFFFFFFFF.toInt(), HexColor.parse("FFFFFF"))
    }

    @Test
    fun `too short or too long text is rejected`() {
        listOf("", "#", "#3A7BF", "3A7B", "#3A7BFFF", "#3A7BFF00", "##3A7BFF").forEach {
            assertNull("'$it' must be rejected", HexColor.parse(it))
        }
    }

    @Test
    fun `letters beyond F and other characters are rejected`() {
        listOf("#GGGGGG", "#3A7BFZ", "#3A 7BF", "#3A7B-F", "red").forEach {
            assertNull("'$it' must be rejected", HexColor.parse(it))
        }
    }

    @Test
    fun `format writes capital letters with a hash and ignores alpha`() {
        assertEquals("#3A7BFF", HexColor.format(0xFF3A7BFF.toInt()))
        assertEquals("#0A0B0C", HexColor.format(0x800A0B0C.toInt()))
        assertEquals("#000000", HexColor.format(0xFF000000.toInt()))
    }

    @Test
    fun `parse and format round trip`() {
        listOf("#3A7BFF", "#FFE600", "#000000", "#FFFFFF", "#0A1024").forEach {
            assertEquals(it, HexColor.format(HexColor.parse(it)!!))
        }
    }
}
