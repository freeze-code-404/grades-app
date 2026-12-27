package com.valutami.app.system

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.valutami.app.BuildConfig

object SupportContact {
    const val EMAIL = "valutami.assistenza@gmail.com"

    /** docs/PRIVACY.md, published with GitHub Pages. Google Play wants it linked from the app too. */
    private const val PRIVACY_URL = "https://freeze-code-404.github.io/grades-app/PRIVACY"

    fun openPrivacyPolicy(context: Context): Boolean = open(context, Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_URL)))

    /**
     * Opens the student's own mail app. Only versions are filled in, in plain sight: no grade, name
     * or device id. Returns false when there is no mail app.
     */
    fun write(context: Context): Boolean {
        val subject = "ValutaMi ${BuildConfig.VERSION_NAME}"
        val body = "\n\n\nValutaMi ${BuildConfig.VERSION_NAME}, Android ${Build.VERSION.RELEASE}"
        val uri = Uri.parse("mailto:$EMAIL?subject=${Uri.encode(subject)}&body=${Uri.encode(body)}")
        return open(context, Intent(Intent.ACTION_SENDTO, uri))
    }

    private fun open(context: Context, intent: Intent): Boolean = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (e: ActivityNotFoundException) {
        false
    }
}
