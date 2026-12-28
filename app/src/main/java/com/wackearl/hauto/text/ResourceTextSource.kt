package com.wackearl.hauto.text

import android.content.Context

class ResourceTextSource(private val context: Context) : TextSource {
    override fun get(id: Int, vararg args: Any): String =
        if (args.isEmpty()) context.getString(id) else context.getString(id, *args)
}
