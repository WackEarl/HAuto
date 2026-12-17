package com.wackearl.hauto.ui

import android.app.Activity
import android.view.View
import android.view.ViewGroup
import android.widget.Toolbar
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.wackearl.hauto.R

/** Padding in pixels to keep content clear of system UI. */
data class ContentPadding(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
)

object SystemBarInsets {

    /**
     * Padding for the area below the app bar: left/right follow system bars and
     * display cutout, bottom follows the navigation bar, the tappable
     * element inset, or the keyboard, whichever is tallest, so bottom
     * anchored buttons stay above the gesture/navigation bar. The top is
     * covered by the app bar itself.
     */
    fun contentPadding(safe: Insets, tappableBottom: Int, imeBottom: Int): ContentPadding = ContentPadding(
        left = safe.left,
        top = 0,
        right = safe.right,
        bottom = maxOf(safe.bottom, tappableBottom, imeBottom),
    )

    /**
     * Top padding for the app bar so its title sits below the status bar and
     * any display cutout.
     */
    fun appBarTopPadding(safe: Insets): Int = safe.top

    /**
     * Draws edge-to-edge on every supported Android version and applies window
     * insets to the app bar and the content view, so nothing is hidden behind
     * the status bar, the navigation bar, a display cutout, or the keyboard.
     *
     * The activity theme must not show the platform action bar
     * (NoActionBar); on Android 15+ with targetSdk 35+ the platform action bar
     * overlays the content instead of reserving space for it.
     */
    fun setContentViewWithInsets(activity: Activity, layoutRes: Int, contentId: Int) {
        WindowCompat.enableEdgeToEdge(activity.window)
        activity.setContentView(layoutRes)

        val appBar = activity.findViewById<Toolbar>(R.id.app_bar)
        val content = activity.findViewById<View>(contentId)
        appBar.title = activity.title

        val barLeft = appBar.paddingLeft
        val barTop = appBar.paddingTop
        val barRight = appBar.paddingRight
        val barBottom = appBar.paddingBottom
        val contentLeft = content.paddingLeft
        val contentTop = content.paddingTop
        val contentRight = content.paddingRight
        val contentBottom = content.paddingBottom

        // Listen on the activity's own root layout, not the decor view, so the
        // decor keeps its default inset handling.
        val root = (activity.findViewById<View>(android.R.id.content) as ViewGroup).getChildAt(0)
        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val safe = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout(),
            )
            val tappableBottom = insets.getInsets(WindowInsetsCompat.Type.tappableElement()).bottom
            val imeBottom = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom

            appBar.setPadding(
                barLeft + safe.left,
                barTop + appBarTopPadding(safe),
                barRight + safe.right,
                barBottom,
            )

            val padding = contentPadding(safe, tappableBottom, imeBottom)
            content.setPadding(
                contentLeft + padding.left,
                contentTop + padding.top,
                contentRight + padding.right,
                contentBottom + padding.bottom,
            )
            insets
        }
        ViewCompat.requestApplyInsets(root)
    }
}
