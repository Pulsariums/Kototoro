package org.skepsun.kototoro.desktop.app

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Test
import org.skepsun.kototoro.explore.ui.model.SourceTag

/**
 * The source filter menu asks for `icons/ic_source_<tag>.svg`; before this test the desktop build generated only a
 * hand-picked subset, so opening the menu crashed on `icons/ic_source_legado.svg`.
 */
class DesktopSourceIconsTest {

    @Test
    fun `a name without a packaged icon falls back instead of throwing`() {
        assertEquals(DesktopFallbackIcon, resolveDesktopIcon("icons/ic_source_pinned.svg") { false })
    }

    @Test
    fun `a name that is packaged is kept as is`() {
        assertEquals("icons/ic_source_mihon.svg", resolveDesktopIcon("icons/ic_source_mihon.svg") { true })
    }

    @Test
    fun `every source filter tag ships the icon the menu asks for`() {
        val loader = DesktopSourceIconsTest::class.java.classLoader
        DesktopSourceTagEntries.forEach { tag ->
            val name = tag.desktopIconName()
            assertNotNull(loader.getResource(name), "The filter menu asks for $name but the desktop build does not package it")
        }
    }

    @Test
    fun `a tag without artwork of its own asks for the built-in icon`() {
        assertEquals(DesktopFallbackIcon, SourceTag.PINNED.desktopIconName())
    }
}
