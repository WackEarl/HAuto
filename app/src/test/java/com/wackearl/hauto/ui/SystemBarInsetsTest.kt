package com.wackearl.hauto.ui

import androidx.core.graphics.Insets
import org.junit.Assert.assertEquals
import org.junit.Test

class SystemBarInsetsTest {

    @Test
    fun contentPaddingKeepsSidesAndUsesNavigationBarWhenKeyboardIsHidden() {
        val safe = Insets.of(0, 72, 0, 48)

        val padding = SystemBarInsets.contentPadding(safe, tappableBottom = 0, imeBottom = 0)

        assertEquals(ContentPadding(left = 0, top = 0, right = 0, bottom = 48), padding)
    }

    @Test
    fun contentPaddingUsesKeyboardHeightWhenKeyboardIsShown() {
        val safe = Insets.of(0, 72, 0, 48)

        val padding = SystemBarInsets.contentPadding(safe, tappableBottom = 48, imeBottom = 900)

        assertEquals(900, padding.bottom)
    }

    @Test
    fun contentPaddingKeepsBottomButtonAboveGestureBarTappableInset() {
        val safe = Insets.of(0, 72, 0, 24)

        val padding = SystemBarInsets.contentPadding(safe, tappableBottom = 48, imeBottom = 0)

        assertEquals(48, padding.bottom)
    }

    @Test
    fun contentPaddingKeepsHorizontalCutoutInsets() {
        val safe = Insets.of(40, 72, 24, 0)

        val padding = SystemBarInsets.contentPadding(safe, tappableBottom = 0, imeBottom = 0)

        assertEquals(40, padding.left)
        assertEquals(24, padding.right)
    }

    @Test
    fun appBarTakesStatusBarAndCutoutInsetAsTopPadding() {
        assertEquals(72, SystemBarInsets.appBarTopPadding(Insets.of(0, 72, 0, 48)))
    }
}
