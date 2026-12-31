/*
 * Fugueti Launcher, an Android launcher based on Lawnchair.
 * Copyright (C) 2026 Fugueti Launcher contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package app.fugueti.metro.ui

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import android.content.pm.ResolveInfo
import android.view.View
import android.widget.FrameLayout
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.fugueti.metro.design.MetroTokens
import app.lawnchair.preferences.getAdapter
import app.lawnchair.preferences2.PreferenceManager2
import app.lawnchair.preferences2.asState
import app.lawnchair.ui.theme.LawnchairTheme
import kotlinx.coroutines.delay
import java.util.Calendar
import java.util.Locale

class MetroHomeView(context: Context) : FrameLayout(context) {
    init {
        isFocusable = false
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO

        val composeView = ComposeView(context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                LawnchairTheme {
                    MetroHomeContent()
                }
            }
        }
        addView(composeView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    @Composable
    private fun MetroHomeContent() {
        val context = androidx.compose.ui.platform.LocalContext.current
        val prefs2 = PreferenceManager2.getInstance(context)
        val dark by prefs2.metroIndustrialDark.asState()
        val blueprint by prefs2.metroIndustrialBlueprint.asState()
        val glassAlpha by prefs2.metroIndustrialGlassAlpha.asState()
        val ink = if (dark) MetroTokens.darkInk else MetroTokens.ink
        val inkMuted = if (dark) MetroTokens.darkInkMuted else MetroTokens.inkMuted
        val paper = if (dark) MetroTokens.darkPaper else MetroTokens.paper
        val hiddenAppsAdapter = prefs2.metroIndustrialHiddenApps.getAdapter()
        val hiddenApps by hiddenAppsAdapter.state
        val activeSectorAdapter = prefs2.metroIndustrialActiveSector.getAdapter()
        val activeSector = activeSectorAdapter.state.value.coerceIn(0, 3)
        val sectorAppAdapters = listOf(
            prefs2.metroIndustrialSector0Apps.getAdapter(),
            prefs2.metroIndustrialSector1Apps.getAdapter(),
            prefs2.metroIndustrialSector2Apps.getAdapter(),
            prefs2.metroIndustrialSector3Apps.getAdapter(),
        )
        val sectorApps = sectorAppAdapters.map { it.state.value }
        val layoutInitializedAdapter = prefs2.metroIndustrialLayoutInitialized.getAdapter()
        val layoutInitialized by layoutInitializedAdapter.state
        var editing by remember { mutableStateOf(false) }
        var selectedApp by remember { mutableStateOf<String?>(null) }
        val allApps = loadLaunchableApps(context)
        val apps = allApps.filter { it.packageName !in hiddenApps }
        var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
        var batteryLevel by remember { mutableIntStateOf(readBatteryLevel(context)) }
        var batteryCharging by remember { mutableStateOf(readBatteryCharging(context)) }

        LaunchedEffect(layoutInitialized, apps) {
            if (!layoutInitialized && apps.isNotEmpty()) {
                val legacyLayout = context.getSharedPreferences(
                    "metro_industrial_layout",
                    Context.MODE_PRIVATE,
                )
                val legacyHiddenApps = legacyLayout.getStringSet("hidden_apps", emptySet())
                    .orEmpty()
                val legacySector = legacyLayout.getInt("active_sector", 0).coerceIn(0, 3)
                val initialApps = allApps.take(4).map { it.packageName }.toSet()
                hiddenAppsAdapter.onChange(legacyHiddenApps)
                activeSectorAdapter.onChange(legacySector)
                sectorAppAdapters[legacySector].onChange(
                    initialApps - legacyHiddenApps,
                )
                layoutInitializedAdapter.onChange(true)
            }
        }

        LaunchedEffect(Unit) {
            while (true) {
                now = System.currentTimeMillis()
                batteryLevel = readBatteryLevel(context)
                batteryCharging = readBatteryCharging(context)
                delay(60_000)
            }
        }

        DisposableEffect(context) {
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) {
                    batteryLevel = readBatteryLevel(context)
                    batteryCharging = readBatteryCharging(context)
                }
            }
            context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            onDispose { context.unregisterReceiver(receiver) }
        }

        val calendar = remember(now) { Calendar.getInstance().apply { timeInMillis = now } }
        val time = remember(now) {
            java.text.SimpleDateFormat("HH:mm", Locale.getDefault()).format(calendar.time)
        }
        val date = remember(now) {
            java.text.SimpleDateFormat("EEEE, d 'de' MMMM", Locale("pt", "BR"))
                .format(calendar.time)
        }

        val memory = remember(now) { readMemory(context) }
        val storage = remember(now) { readStorage() }
        val selectedSectorApps = apps.filter {
            it.packageName in sectorApps[activeSector]
        }
        val appsAvailableToAdd = apps.filter {
            it.packageName !in sectorApps[activeSector]
        }
        val density = LocalDensity.current

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(paper.copy(alpha = 0.42f))
                .drawBehind {
                    if (blueprint) {
                        val spacing = with(density) { 32.dp.toPx() }
                        var x = 0f
                        while (x <= size.width) {
                            drawLine(
                                color = if (dark) Color.White.copy(alpha = 0.035f) else MetroTokens.blue.copy(alpha = 0.055f),
                                start = androidx.compose.ui.geometry.Offset(x, 0f),
                                end = androidx.compose.ui.geometry.Offset(x, size.height),
                            )
                            x += spacing
                        }
                        var y = 0f
                        while (y <= size.height) {
                            drawLine(
                                color = if (dark) Color.White.copy(alpha = 0.035f) else MetroTokens.blue.copy(alpha = 0.055f),
                                start = androidx.compose.ui.geometry.Offset(0f, y),
                                end = androidx.compose.ui.geometry.Offset(size.width, y),
                            )
                            y += spacing
                        }
                    }
                }
                .statusBarsPadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
                verticalArrangement = Arrangement.spacedBy(MetroTokens.tileGap),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(MetroTokens.tileGap),
                ) {
                    MetroTile(
                        modifier = Modifier.weight(2f),
                        label = "HORARIO LOCAL",
                    ) {
                        Text(time, color = ink, fontSize = 58.sp, fontWeight = FontWeight.Light)
                        Text(date.replaceFirstChar { it.titlecase(Locale("pt", "BR")) }, color = inkMuted)
                    }
                    MetroTile(
                        modifier = Modifier.weight(1f),
                        label = "BATERIA",
                    ) {
                        Text("$batteryLevel%", color = ink, fontSize = 38.sp, fontWeight = FontWeight.Light)
                        Text(if (batteryCharging) "CARREGANDO" else "USO NORMAL", color = MetroTokens.green)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(MetroTokens.tileGap),
                ) {
                    MetroTile(
                        modifier = Modifier.weight(1f),
                        label = "MEMORIA",
                    ) {
                        Text("${memory.availablePercent}%", color = ink, fontSize = 30.sp)
                        Text("${formatBytes(memory.available)} livre", color = inkMuted)
                    }
                    MetroTile(
                        modifier = Modifier.weight(1f),
                        label = "ARMAZENAMENTO",
                    ) {
                        Text("${storage.availablePercent}%", color = ink, fontSize = 30.sp)
                        Text("${formatBytes(storage.available)} livre", color = inkMuted)
                    }
                }

                MetroTile(label = "SISTEMA") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("ESTAVEL", color = ink, fontSize = 20.sp, fontWeight = FontWeight.Medium)
                        Text("MEMORIA ${memory.usedPercent}%  ·  DISCO ${storage.usedPercent}%", color = MetroTokens.green)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(MetroTokens.tileGap),
                ) {
                    selectedSectorApps.forEach { app ->
                        MetroTile(
                            modifier = Modifier.weight(1f),
                            label = if (editing) "TILE APP" else "APP",
                            onLongClick = { editing = true },
                            onClick = {
                                if (editing) {
                                    selectedApp = app.packageName
                                } else {
                                    context.startActivity(app.launchIntent(context))
                                }
                            },
                        ) {
                            Text(
                                app.label,
                                color = ink,
                                fontWeight = FontWeight.Medium,
                                maxLines = 2,
                            )
                        }
                    }
                }

                if (editing) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(MetroTokens.tileGap),
                    ) {
                        MetroTile(
                            modifier = Modifier.weight(1f),
                            label = "EDICAO METRO",
                            onClick = {
                                selectedApp?.let { packageName ->
                                    sectorAppAdapters[activeSector].onChange(
                                        sectorApps[activeSector] - packageName,
                                    )
                                }
                                selectedApp = null
                            },
                        ) {
                            Text(
                                if (selectedApp == null) "Toque em um tile para selecionar" else "Remover selecionado",
                                color = MetroTokens.orange,
                            )
                        }
                        MetroTile(
                            modifier = Modifier.weight(1f),
                            label = "LAYOUT",
                            onClick = {
                                hiddenAppsAdapter.onChange(emptySet())
                                sectorAppAdapters.forEachIndexed { index, adapter ->
                                    adapter.onChange(
                                        if (index == 0) allApps.take(4).map { it.packageName }.toSet()
                                        else emptySet(),
                                    )
                                }
                                activeSectorAdapter.onChange(0)
                                selectedApp = null
                            },
                        ) {
                            Text("Restaurar tiles", color = ink)
                        }
                    }
                    appsAvailableToAdd.take(4).forEach { app ->
                        MetroTile(
                            label = "ADICIONAR APP",
                            onClick = {
                                sectorAppAdapters[activeSector].onChange(
                                    sectorApps[activeSector] + app.packageName,
                                )
                            },
                        ) {
                            Text(app.label, color = ink)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    listOf("INÍCIO", "TRABALHO", "CRIAÇÃO", "LAZER").forEachIndexed { index, sector ->
                        val active = activeSector == index
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .combinedClickable(
                                    onClick = {
                                        activeSectorAdapter.onChange(index)
                                        selectedApp = null
                                        editing = false
                                    },
                                    onLongClick = { editing = true },
                                )
                                .padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(if (active) 24.dp else 6.dp)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(
                                        if (active) MetroTokens.orange else inkMuted.copy(alpha = 0.45f),
                                    ),
                            )
                            Text(
                                sector,
                                color = if (active) ink else inkMuted,
                                fontSize = 8.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            )
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun MetroTile(
        modifier: Modifier = Modifier,
        label: String,
        onClick: (() -> Unit)? = null,
        onLongClick: (() -> Unit)? = null,
        content: @Composable () -> Unit,
    ) {
        val context = androidx.compose.ui.platform.LocalContext.current
        val prefs2 = PreferenceManager2.getInstance(context)
        val dark by prefs2.metroIndustrialDark.asState()
        val glassAlpha by prefs2.metroIndustrialGlassAlpha.asState()
        val ink = if (dark) MetroTokens.darkInk else MetroTokens.ink
        val inkMuted = if (dark) MetroTokens.darkInkMuted else MetroTokens.inkMuted
        val surface = if (dark) MetroTokens.darkPaperStrong else MetroTokens.paperStrong
        Card(
            modifier = modifier.combinedClickable(
                onClick = onClick ?: {},
                onLongClick = onLongClick,
            ),
            shape = MetroTokens.tileShape,
            colors = CardDefaults.cardColors(containerColor = surface.copy(alpha = glassAlpha / 100f)),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            border = BorderStroke(MetroTokens.tileBorder, Color.White.copy(alpha = 0.82f)),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(MetroTokens.tilePadding),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(label, color = inkMuted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                content()
            }
        }
    }

    private data class MemorySnapshot(val available: Long, val total: Long) {
        val availablePercent: Int get() = ((available * 100f) / total).toInt()
        val usedPercent: Int get() = 100 - availablePercent
    }

    private data class StorageSnapshot(val available: Long, val total: Long) {
        val availablePercent: Int get() = ((available * 100f) / total).toInt()
        val usedPercent: Int get() = 100 - availablePercent
    }

    private data class LaunchableApp(
        val label: String,
        val packageName: String,
        val activityName: String,
    ) {
        fun launchIntent(context: Context): Intent =
            Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LUNCHER)
                setClassName(packageName, activityName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
    }

    private fun loadLaunchableApps(context: Context): List<LaunchableApp> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val pm = context.packageManager
        return pm.queryIntentActivities(intent, 0)
            .map { ResolveInfo ->
                LaunchableApp(
                    label = ResolveInfo.loadLabel(pm).toString(),
                    packageName = ResolveInfo.activityInfo.packageName,
                    activityName = ResolveInfo.activityInfo.name,
                )
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase(Locale.getDefault()) }
    }

    private fun readBatteryLevel(context: Context): Int {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            ?: return 0
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, 0)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        return if (scale > 0) (level * 100f / scale).toInt() else 0
    }

    private fun readBatteryCharging(context: Context): Boolean {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            ?: return false
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
        return status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
    }

    private fun readMemory(context: Context): MemorySnapshot {
        val info = ActivityManager.MemoryInfo()
        (context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(info)
        return MemorySnapshot(info.availMem, info.totalMem)
    }

    private fun readStorage(): StorageSnapshot {
        val path = Environment.getDataDirectory()
        val stat = StatFs(path.path)
        val available = stat.availableBlocksLong * stat.blockSizeLong
        val total = stat.blockCountLong * stat.blockSizeLong
        return StorageSnapshot(available, total)
    }

    private fun formatBytes(bytes: Long): String {
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        var value = bytes.toDouble()
        var unit = 0
        while (value >= 1024 && unit < units.lastIndex) {
            value /= 1024
            unit++
        }
        return "%,.1f %s".format(Locale.US, value, units[unit])
    }
}
