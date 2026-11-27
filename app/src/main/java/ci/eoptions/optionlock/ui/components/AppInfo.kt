package ci.eoptions.optionlock.ui.components

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap

/** Application installée disposant d'une activité de lancement (RF-06). */
data class InstalledApp(
    val packageName: String,
    val label: String,
    val icon: ImageBitmap?,
)

object AppInfo {

    @Suppress("DEPRECATION")
    fun launchableApps(context: Context, iconSizeDp: Int = 40): List<InstalledApp> {
        val pm = context.packageManager
        val sizePx = (iconSizeDp * context.resources.displayMetrics.density).toInt()
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(launcher, 0)
            .asSequence()
            .map { it.activityInfo.applicationInfo }
            .filter { it.packageName != context.packageName }
            .distinctBy { it.packageName }
            .map { info ->
                InstalledApp(
                    packageName = info.packageName,
                    label = info.loadLabel(pm).toString(),
                    icon = runCatching { info.loadIcon(pm).toBitmap(sizePx, sizePx).asImageBitmap() }.getOrNull(),
                )
            }
            .sortedBy { it.label.lowercase() }
            .toList()
    }

    @Suppress("DEPRECATION")
    fun label(pm: PackageManager, packageName: String): String = try {
        pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString()
    } catch (e: PackageManager.NameNotFoundException) {
        packageName
    }

    fun icon(pm: PackageManager, packageName: String, sizePx: Int): ImageBitmap? = try {
        pm.getApplicationIcon(packageName).toBitmap(sizePx, sizePx).asImageBitmap()
    } catch (e: PackageManager.NameNotFoundException) {
        null
    }
}
