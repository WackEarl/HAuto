package com.wackearl.hauto.text

import androidx.annotation.StringRes

/** Localized texts, so that classes producing them stay free of a Context. */
interface TextSource {
    fun get(@StringRes id: Int, vararg args: Any): String
}
