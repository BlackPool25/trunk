package dev.shreyas.storageauditor.ui.apps

import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Process
import android.app.usage.StorageStatsManager
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.LifecycleResumeEffect
import dev.shreyas.storageauditor.R
import dev.shreyas.storageauditor.ui.clean.ScreenHeader
import dev.shreyas.storageauditor.ui.format.ByteFormat
import dev.shreyas.storageauditor.ui.theme.MonoStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class AppCacheItem(
    val packageName: String,
    val label: String,
    val cacheBytes: Long,
    val dataBytes: Long,
    val icon: ImageBitmap?,
)

private fun hasUsageAccess(context: Context): Boolean {
    val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
    val mode = runCatching {
        appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
    }.getOrDefault(AppOpsManager.MODE_ERRORED)
    return mode == AppOpsManager.MODE_ALLOWED
}

private fun loadAppCaches(context: Context): List<AppCacheItem> {
    val pm = context.packageManager
    val stats = context.getSystemService(Context.STORAGE_STATS_SERVICE) as? StorageStatsManager
        ?: return emptyList()
    val user = Process.myUserHandle()
    val storageManager = context.getSystemService(Context.STORAGE_SERVICE) as? android.os.storage.StorageManager
    val uuid = runCatching { storageManager?.getUuidForPath(android.os.Environment.getDataDirectory()) }.getOrNull()
        ?: android.os.storage.StorageManager.UUID_DEFAULT
    val launcher = Intent(Intent.ACTION_MAIN, null).addCategory(Intent.CATEGORY_LAUNCHER)
    val activities = runCatching { pm.queryIntentActivities(launcher, 0) }.getOrDefault(emptyList())
    val seen = HashSet<String>()
    val result = ArrayList<AppCacheItem>()
    for (resolve in activities) {
        val pkg = resolve.activityInfo.packageName
        if (!seen.add(pkg)) continue
        val appInfo = resolve.activityInfo.applicationInfo
        val label = runCatching { appInfo.loadLabel(pm).toString() }.getOrDefault(pkg)
        val icon = runCatching { appInfo.loadIcon(pm).toBitmap(96, 96).asImageBitmap() }.getOrNull()
        val sizes = runCatching {
            val s = stats.queryStatsForPackage(uuid, pkg, user)
            s.cacheBytes to s.dataBytes
        }.getOrDefault(0L to 0L)
        result.add(AppCacheItem(pkg, label, sizes.first, sizes.second, icon))
    }
    return result
        .filter { it.cacheBytes > 0 || it.dataBytes > 0 }
        .sortedWith(compareByDescending<AppCacheItem> { it.cacheBytes }.thenByDescending { it.dataBytes })
        .take(150)
}

@Composable
fun AppCachesRoute(onBack: () -> Unit) {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(hasUsageAccess(context)) }
    var loading by remember { mutableStateOf(false) }
    var apps by remember { mutableStateOf<List<AppCacheItem>>(emptyList()) }
    var reloadKey by remember { mutableStateOf(0) }

    LifecycleResumeEffect(Unit) {
        granted = hasUsageAccess(context)
        reloadKey++
        onPauseOrDispose { }
    }
    LaunchedEffect(granted, reloadKey) {
        if (!granted) {
            apps = emptyList()
            loading = false
            return@LaunchedEffect
        }
        loading = true
        apps = withContext(Dispatchers.IO) { runCatching { loadAppCaches(context) }.getOrDefault(emptyList()) }
        loading = false
    }

    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    Column(Modifier.fillMaxSize().background(scheme.background)) {
        Column(Modifier.statusBarsPadding()) {
            ScreenHeader(title = "App caches", onBack = onBack)
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().displayCutoutPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
        ) {
            item(key = "explain") {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = scheme.surface,
                    border = BorderStroke(1.dp, scheme.outline.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(18.dp)) {
                        Text(
                            "Android doesn’t let one app clear another app’s cache. Trunk shows which apps hold the most cache so you can open that app’s App info and tap Clear cache there. Trunk never clears anything for you on this screen.",
                            style = typography.bodyMedium,
                            color = scheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Reading app sizes needs Usage Access. It only reads how much space each app uses.",
                            style = typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (!granted) {
                item(key = "grant") {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = scheme.primaryContainer.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    ) {
                        Column(Modifier.padding(18.dp)) {
                            Text("Usage Access is off", style = typography.titleMedium, color = scheme.onPrimaryContainer)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Allow Usage Access for Trunk in system settings, then come back here.",
                                style = typography.bodySmall,
                                color = scheme.onPrimaryContainer,
                            )
                            Spacer(Modifier.height(12.dp))
                            Button(
                                onClick = {
                                    val intent = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                                        Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:${context.packageName}"))
                                    } else {
                                        Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
                                    }
                                    runCatching { context.startActivity(intent) }
                                        .onFailure { runCatching { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) } }
                                },
                                shape = RoundedCornerShape(24.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = scheme.primary, contentColor = scheme.onPrimary),
                            ) {
                                Text("Open Usage Access settings", style = typography.labelLarge)
                            }
                        }
                    }
                }
            } else if (loading) {
                item(key = "loading") {
                    Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = scheme.primary)
                    }
                }
            } else if (apps.isEmpty()) {
                item(key = "empty") {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = scheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    ) {
                        Column(Modifier.padding(18.dp)) {
                            Text("No app sizes to show", style = typography.titleMedium, color = scheme.onSurface)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Trunk couldn’t read app storage sizes. Check that Usage Access is allowed, then reopen this screen.",
                                style = typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                item(key = "list_title") {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Biggest caches first",
                            style = typography.titleLarge,
                            color = scheme.onBackground,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { reloadKey++ }) {
                            Text("Refresh", style = typography.labelLarge, color = scheme.primary)
                        }
                    }
                }
                items(apps, key = { it.packageName }) { app ->
                    AppCacheRow(app = app, onOpenInfo = {
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", app.packageName, null))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }
                    })
                }
            }
        }
    }
}

@Composable
private fun AppCacheRow(app: AppCacheItem, onOpenInfo: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (app.icon != null) {
            Image(
                bitmap = app.icon,
                contentDescription = null,
                modifier = Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)),
            )
        } else {
            Box(
                modifier = Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(scheme.secondaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(R.drawable.ic_apk), contentDescription = null, tint = scheme.onSecondaryContainer, modifier = Modifier.size(20.dp))
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(app.label, style = typography.titleMedium, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                "Cache ${ByteFormat.format(app.cacheBytes)} · Data ${ByteFormat.format(app.dataBytes)}",
                style = typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = scheme.secondaryContainer,
            modifier = Modifier.clip(RoundedCornerShape(18.dp)).clickable(onClickLabel = "Open App info for ${app.label}", onClick = onOpenInfo),
        ) {
            Text(
                "App info",
                style = typography.labelLarge,
                color = scheme.onSecondaryContainer,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
    }
}
