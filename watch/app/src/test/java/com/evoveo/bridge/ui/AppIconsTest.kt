package com.evoveo.bridge.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class AppIconsTest {

    @Test
    fun `known iOS bundle ids map to their glyph and brand color`() {
        assertEquals(AppIcons.Glyph.PHONE, AppIcons.specFor("com.apple.mobilephone").glyph)
        assertEquals(AppIcons.Glyph.CHAT, AppIcons.specFor("com.apple.MobileSMS").glyph)
        assertEquals(AppIcons.Glyph.CHAT, AppIcons.specFor("net.whatsapp.WhatsApp").glyph)
        assertEquals(AppIcons.Glyph.CHAT, AppIcons.specFor("com.tencent.xin").glyph)
        assertEquals(AppIcons.Glyph.MAIL, AppIcons.specFor("com.apple.mobilemail").glyph)
        assertEquals(AppIcons.Glyph.VIDEO, AppIcons.specFor("com.apple.facetime").glyph)
        assertEquals(AppIcons.Glyph.CAMERA, AppIcons.specFor("com.burbn.instagram").glyph)
        assertEquals(AppIcons.Glyph.SPOTIFY, AppIcons.specFor("com.spotify.client").glyph)
        assertEquals(AppIcons.Glyph.PLAY, AppIcons.specFor("com.google.ios.youtube").glyph)
    }

    @Test
    fun `brand colors are distinct where apps differ`() {
        assertNotEquals(
            AppIcons.specFor("net.whatsapp.WhatsApp").bgColor,
            AppIcons.specFor("com.spotify.client").bgColor,
        )
        assertNotEquals(
            AppIcons.specFor("com.apple.mobilemail").bgColor,
            AppIcons.specFor("com.google.Gmail").bgColor,
        )
    }

    @Test
    fun `unknown app falls back to LETTER glyph`() {
        assertEquals(AppIcons.Glyph.LETTER, AppIcons.specFor("com.vendor.unknownapp").glyph)
    }

    @Test
    fun `null app id falls back to LETTER glyph`() {
        assertEquals(AppIcons.Glyph.LETTER, AppIcons.specFor(null).glyph)
    }

    @Test
    fun `letter fallback derives deterministic color from app id`() {
        val a = AppIcons.specFor("com.foo.alpha")
        val b = AppIcons.specFor("com.foo.alpha")
        assertEquals(a.bgColor, b.bgColor)
    }
}
