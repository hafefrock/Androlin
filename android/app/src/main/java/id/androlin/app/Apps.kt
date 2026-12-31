package id.androlin.app

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap

data class AppEntry(val component: ComponentName, val label: String, val icon: ImageBitmap) {
    val key: String get() = component.flattenToString()
}

// Ikon hanya digambar ulang jika paketnya diperbarui.
private val icons = java.util.concurrent.ConcurrentHashMap<String, ImageBitmap>()

fun loadApps(context: Context): List<AppEntry> {
    val pm = context.packageManager
    val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return pm.queryIntentActivities(query, 0)
        .filter { it.activityInfo.packageName != context.packageName }
        .mapNotNull {
            // Paket bisa dihapus di tengah pemuatan; lewati saja.
            runCatching {
                val component = ComponentName(it.activityInfo.packageName, it.activityInfo.name)
                val updated = pm.getPackageInfo(component.packageName, 0).lastUpdateTime
                AppEntry(
                    component,
                    it.loadLabel(pm).toString(),
                    icons.getOrPut("${component.flattenToString()}@$updated") {
                        it.loadIcon(pm).toBitmap(96, 96).asImageBitmap()
                    },
                )
            }.getOrNull()
        }
        .sortedBy { it.label.lowercase() }
}

fun launchApp(context: Context, app: AppEntry): Boolean {
    val intent = Intent(Intent.ACTION_MAIN)
        .addCategory(Intent.CATEGORY_LAUNCHER)
        .setComponent(app.component)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
    return runCatching { context.startActivity(intent) }
        .onFailure { Toast.makeText(context, "Tidak bisa membuka ${app.label}", Toast.LENGTH_SHORT).show() }
        .isSuccess
}
