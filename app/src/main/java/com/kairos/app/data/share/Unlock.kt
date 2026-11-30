package com.kairos.app.data.share

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.ContextWrapper

/** True while the lock screen is up. */
internal fun phoneLocked(context: Context): Boolean =
    context.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked == true

/**
 * Runs [run] only once the phone is unlocked: right away if it already is,
 * otherwise after the PIN or fingerprint. Used by I'm safe and the alarm's
 * Stop, so someone holding a locked phone can't end them.
 */
internal fun whenUnlocked(context: Context, run: () -> Unit) {
    val km = context.getSystemService(KeyguardManager::class.java)
    if (km == null || !km.isKeyguardLocked) {
        run()
        return
    }
    var c: Context? = context
    while (c is ContextWrapper && c !is Activity) c = c.baseContext
    val activity = c as? Activity ?: return
    km.requestDismissKeyguard(
        activity,
        object : KeyguardManager.KeyguardDismissCallback() {
            override fun onDismissSucceeded() = run()
        },
    )
}
