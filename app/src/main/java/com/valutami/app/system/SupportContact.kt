package com.valutami.app.system

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.valutami.app.BuildConfig

object SupportContact {
    const val EMAIL = "valutami.assistenza@gmail.com"

    /**
     * Opens the student's own mail app. Only versions are filled in, in plain sight: no grade, name
     * or device id. Returns false when there is no mail app.
     */
    fun write(context: Context): Boolean {
        val subject = "ValutaMi ${BuildConfig.VERSION_NAME}"
        val body = "\n\n\nValutaMi ${BuildConfig.VERSION_NAME}, Android ${Build.VERSION.RELEASE}"
        val uri = Uri.parse("mailto:$EMAIL?subject=${Uri.encode(subject)}&body=${Uri.encode(body)}")
        return try {
            context.startActivity(Intent(Intent.ACTION_SENDTO, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (e: ActivityNotFoundException) {
            false
        }
    }
}
