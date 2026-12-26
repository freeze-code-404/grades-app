package com.valutami.app.system

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.valutami.app.data.local.entities.AppIconVariant

object AppIconSwitcher {
    fun applyIcon(context: Context, variant: AppIconVariant) {
        val pm = context.packageManager
        val pkg = context.packageName
        // Enable the selected alias FIRST so launcher always retains a valid entry
        val targetComponent = ComponentName(pkg, variant.aliasClassName)
        pm.setComponentEnabledSetting(
            targetComponent,
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP
        )
        AppIconVariant.entries.forEach { other ->
            if (other != variant) {
                val component = ComponentName(pkg, other.aliasClassName)
                pm.setComponentEnabledSetting(
                    component,
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP
                )
            }
        }
    }
}
