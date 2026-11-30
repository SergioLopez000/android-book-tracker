package com.librosleidos.di

import android.app.Activity
import java.lang.ref.WeakReference

/**
 * Holds the foreground activity weakly so Credential Manager can show the
 * Google account chooser from the data layer. `MainActivity` registers itself
 * in `onCreate` and releases in `onDestroy`.
 */
class ActivityHolder {
    private var reference: WeakReference<Activity>? = null

    val current: Activity? get() = reference?.get()

    fun attach(activity: Activity) {
        reference = WeakReference(activity)
    }

    fun release(activity: Activity) {
        if (current === activity) reference = null
    }
}
