package io.github.krszozda.latawiec

import android.view.View
import android.view.ViewGroup

/**
 * The view and everything under it, flattened. Reading a hierarchy is only
 * safe from the main thread, so call this inside `runOnMainSync`.
 */
internal fun flatten(view: View, into: MutableList<View>) {
    into.add(view)
    if (view is ViewGroup) {
        for (i in 0 until view.childCount) flatten(view.getChildAt(i), into)
    }
}
