package com.gamepresence

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable

data class InstalledApp(
    val pkg: String,
    val label: String,
    val icon: Drawable?,
)

/**
 * Packages that are never a game and should never be published, even if the
 * user accidentally marks them.
 */
object NeverPublish {
    private val denied = setOf(
        "com.android.systemui",
        "android",
        "com.android.settings",
        "com.google.android.gms",
        "com.google.android.gsf",
        "com.android.vending",
        "com.discord",
        "com.google.android.googlequicksearchbox",
    )

    fun isExcluded(context: Context, pkg: String): Boolean =
        pkg == context.packageName || pkg in denied
}

class InstalledApps(private val context: Context) {

    private val pm: PackageManager = context.packageManager

    /** All launchable apps on the device, minus the system junk above. */
    fun query(): List<InstalledApp> {
        val intent = android.content.Intent(android.content.Intent.ACTION_MAIN)
            .addCategory(android.content.Intent.CATEGORY_LAUNCHER)
        val resolved = pm.queryIntentActivities(intent, 0)
        val seen = HashSet<String>()
        val out = ArrayList<InstalledApp>(resolved.size)
        for (ri in resolved) {
            val pkg = ri.activityInfo?.packageName ?: continue
            if (!seen.add(pkg)) continue
            if (NeverPublish.isExcluded(context, pkg)) continue
            val appInfo: ApplicationInfo? = try {
                pm.getApplicationInfo(pkg, 0)
            } catch (_: PackageManager.NameNotFoundException) {
                null
            }
            if (appInfo == null) continue
            val label = try {
                pm.getApplicationLabel(appInfo).toString()
            } catch (_: Throwable) {
                pkg
            }
            val icon = try {
                pm.getApplicationIcon(pkg)
            } catch (_: Throwable) {
                null
            }
            out.add(InstalledApp(pkg, label, icon))
        }
        return out.sortedBy { it.label.lowercase() }
    }

    /**
     * Games only: everything in the built-in list that is installed, plus
     * anything the user added.
     */
    fun games(prefs: Prefs): List<InstalledApp> {
        val installed = query().associateBy { it.pkg }
        val out = ArrayList<InstalledApp>()
        val disabled = prefs.disabledBuiltins()
        for ((pkg, name) in BuiltinGames.map) {
            if (pkg in disabled) continue
            val app = installed[pkg] ?: continue
            out.add(app.copy(label = name))
        }
        for ((pkg, name) in prefs.userGames()) {
            val app = installed[pkg]
            out.add(
                if (app != null) app.copy(label = name)
                else InstalledApp(pkg, name, null)
            )
        }
        return out.distinctBy { it.pkg }.sortedBy { it.label.lowercase() }
    }
}
