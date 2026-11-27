/*
 * SPDX-FileCopyrightText: 2026 Project Kernel Panic
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.thermal

import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.lineageos.settings.R
import org.lineageos.settings.ui.ExpressiveFooter
import org.lineageos.settings.ui.ExpressiveScaffold
import org.lineageos.settings.ui.ExpressiveTheme

class ThermalSettingsActivity : ComponentActivity() {

    private data class AppEntry(val label: String, val packageName: String)

    private data class TelemetryState(
        val cpuText: String = "--",
        val gpuText: String = "--",
        val tempText: String = "--",
    )

    @DrawableRes
    private fun iconForProfile(profile: Int): Int = when (profile) {
        ThermalUtils.PROFILE_GAMING -> R.drawable.ic_thermal_gaming
        ThermalUtils.PROFILE_BENCHMARK -> R.drawable.ic_thermal_benchmark
        ThermalUtils.PROFILE_STREAMING -> R.drawable.ic_thermal_streaming
        ThermalUtils.PROFILE_BROWSER -> R.drawable.ic_thermal_browser
        ThermalUtils.PROFILE_CAMERA -> R.drawable.ic_thermal_camera
        else -> R.drawable.ic_thermal_default
    }

    @StringRes
    private fun descForProfile(profile: Int): Int = when (profile) {
        ThermalUtils.PROFILE_GAMING -> R.string.thermal_profile_gaming_desc
        ThermalUtils.PROFILE_BENCHMARK -> R.string.thermal_profile_benchmark_desc
        ThermalUtils.PROFILE_STREAMING -> R.string.thermal_profile_streaming_desc
        ThermalUtils.PROFILE_BROWSER -> R.string.thermal_profile_browser_desc
        ThermalUtils.PROFILE_CAMERA -> R.string.thermal_profile_camera_desc
        else -> R.string.thermal_profile_default_desc
    }

    private fun readSysfsInt(path: String): Int? = try {
        File(path).readText().trim().toIntOrNull()
    } catch (_: Exception) {
        null
    }

    private fun readTelemetry(): TelemetryState {
        val bigKHz = readSysfsInt("/sys/devices/system/cpu/cpufreq/policy4/scaling_cur_freq")
        val primeKHz = readSysfsInt("/sys/devices/system/cpu/cpufreq/policy7/scaling_cur_freq")
        val gpuHz = readSysfsInt("/sys/class/kgsl/kgsl-3d0/devfreq/cur_freq")
        val battTemp = readSysfsInt("/sys/class/power_supply/battery/temp")
        val zoneTemp = readSysfsInt("/sys/class/thermal/thermal_zone0/temp")

        val cpuText = if (bigKHz != null && primeKHz != null) {
            "${bigKHz / 1000}/${primeKHz / 1000} MHz"
        } else {
            "--"
        }
        val gpuText = gpuHz?.let { "${it / 1_000_000} MHz" } ?: "--"
        val tempText = when {
            battTemp != null -> String.format("%.1f°C", battTemp / 10f)
            zoneTemp != null -> String.format("%.1f°C", zoneTemp / 1000f)
            else -> "--"
        }
        return TelemetryState(cpuText = cpuText, gpuText = gpuText, tempText = tempText)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val pm = packageManager
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0))
            .mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                val label = info.loadLabel(pm)?.toString() ?: pkg
                AppEntry(label, pkg)
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }

        setContent {
            val context = LocalContext.current
            var manualProfile by remember {
                mutableIntStateOf(ThermalUtils.getManualProfile(context))
            }
            var appProfiles by remember {
                mutableStateOf(apps.associate { it.packageName to ThermalUtils.getAppProfile(context, it.packageName) })
            }
            var editingApp by remember { mutableStateOf<AppEntry?>(null) }
            var searchQuery by remember { mutableStateOf("") }
            var telemetry by remember { mutableStateOf(TelemetryState()) }
            val appIcons = remember { mutableStateMapOf<String, ImageBitmap>() }

            LaunchedEffect(Unit) {
                while (true) {
                    telemetry = withContext(Dispatchers.IO) { readTelemetry() }
                    delay(1000)
                }
            }

            val filteredApps = remember(searchQuery, apps) {
                if (searchQuery.isBlank()) apps
                else {
                    val q = searchQuery.trim().lowercase()
                    apps.filter {
                        it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q)
                    }
                }
            }

            ExpressiveTheme {
                ExpressiveScaffold(
                    title = stringResource(R.string.thermal_title),
                    onBack = { finish() },
                ) { innerPadding ->
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        item(key = "hero") {
                            HeroTelemetryCard(
                                profile = manualProfile,
                                iconRes = iconForProfile(manualProfile),
                                descRes = descForProfile(manualProfile),
                                telemetry = telemetry,
                            )
                        }

                        item(key = "section_manual") {
                            Text(
                                text = stringResource(R.string.thermal_manual_section),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(start = 4.dp, top = 6.dp, bottom = 2.dp),
                            )
                        }

                        val profileRows = ThermalUtils.ALL_PROFILES.chunked(2)
                        itemsIndexed(profileRows, key = { idx, _ -> "prow_$idx" }) { _, pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                for (profile in pair) {
                                    ProfileGridCard(
                                        modifier = Modifier.weight(1f),
                                        title = stringResource(ThermalUtils.getProfileLabelRes(profile)),
                                        subtitle = stringResource(descForProfile(profile)),
                                        iconRes = iconForProfile(profile),
                                        selected = manualProfile == profile,
                                        onClick = {
                                            manualProfile = profile
                                            ThermalUtils.setManualProfile(context, profile)
                                        },
                                    )
                                }
                                if (pair.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }

                        item(key = "footer") {
                            ExpressiveFooter(text = stringResource(R.string.thermal_footer))
                        }

                        item(key = "section_apps") {
                            Text(
                                text = stringResource(R.string.thermal_per_app_section),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(start = 4.dp, top = 6.dp, bottom = 2.dp),
                            )
                        }

                        item(key = "search_bar") {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text(stringResource(R.string.thermal_search_apps)) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Search, contentDescription = null)
                                },
                                trailingIcon = {
                                    if (searchQuery.isNotEmpty()) {
                                        IconButton(onClick = { searchQuery = "" }) {
                                            Icon(Icons.Rounded.Close, contentDescription = null)
                                        }
                                    }
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(28.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        itemsIndexed(
                            items = filteredApps,
                            key = { _, app -> app.packageName },
                        ) { index, app ->
                            LaunchedEffect(app.packageName) {
                                if (!appIcons.containsKey(app.packageName)) {
                                    val bmp = withContext(Dispatchers.IO) {
                                        try {
                                            pm.getApplicationIcon(app.packageName)
                                                .toBitmap(96, 96, Bitmap.Config.ARGB_8888)
                                                .asImageBitmap()
                                        } catch (_: Exception) {
                                            null
                                        }
                                    }
                                    if (bmp != null) appIcons[app.packageName] = bmp
                                }
                            }

                            val shape = when {
                                filteredApps.size == 1 -> RoundedCornerShape(20.dp)
                                index == 0 -> RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
                                index == filteredApps.lastIndex -> RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 20.dp, bottomEnd = 20.dp)
                                else -> RoundedCornerShape(6.dp)
                            }
                            val currentAppProfile = appProfiles[app.packageName] ?: ThermalUtils.PROFILE_DEFAULT

                            AppProfileRow(
                                app = app,
                                iconBitmap = appIcons[app.packageName],
                                profile = currentAppProfile,
                                profileIconRes = iconForProfile(currentAppProfile),
                                shape = shape,
                                onClick = { editingApp = app },
                            )
                        }
                    }

                    editingApp?.let { targetApp ->
                        val currentAppProfile = appProfiles[targetApp.packageName] ?: ThermalUtils.PROFILE_DEFAULT
                        AlertDialog(
                            onDismissRequest = { editingApp = null },
                            title = {
                                Text(
                                    text = targetApp.label,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            text = {
                                Column {
                                    ThermalUtils.ALL_PROFILES.forEach { profile ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable {
                                                    ThermalUtils.setAppProfile(context, targetApp.packageName, profile)
                                                    appProfiles = appProfiles + (targetApp.packageName to profile)
                                                    editingApp = null
                                                }
                                                .padding(horizontal = 8.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            Icon(
                                                painter = painterResource(iconForProfile(profile)),
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(22.dp),
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = stringResource(ThermalUtils.getProfileLabelRes(profile)),
                                                    style = MaterialTheme.typography.bodyLarge,
                                                )
                                                Text(
                                                    text = stringResource(descForProfile(profile)),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            RadioButton(
                                                selected = currentAppProfile == profile,
                                                onClick = null,
                                            )
                                        }
                                    }
                                }
                            },
                            confirmButton = {
                                TextButton(onClick = { editingApp = null }) {
                                    Text(stringResource(android.R.string.cancel))
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    @Composable
    private fun HeroTelemetryCard(
        profile: Int,
        @DrawableRes iconRes: Int,
        @StringRes descRes: Int,
        telemetry: TelemetryState,
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(iconRes),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(ThermalUtils.getProfileLabelRes(profile)),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = stringResource(descRes),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TelemetryChip(
                        modifier = Modifier.weight(1.3f),
                        label = stringResource(R.string.thermal_live_cpu),
                        value = telemetry.cpuText,
                    )
                    TelemetryChip(
                        modifier = Modifier.weight(1f),
                        label = stringResource(R.string.thermal_live_gpu),
                        value = telemetry.gpuText,
                    )
                    TelemetryChip(
                        modifier = Modifier.weight(0.9f),
                        label = stringResource(R.string.thermal_live_temp),
                        value = telemetry.tempText,
                    )
                }
            }
        }
    }

    @Composable
    private fun TelemetryChip(
        modifier: Modifier,
        label: String,
        value: String,
    ) {
        Surface(
            modifier = modifier,
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }

    @Composable
    private fun ProfileGridCard(
        modifier: Modifier,
        title: String,
        subtitle: String,
        @DrawableRes iconRes: Int,
        selected: Boolean,
        onClick: () -> Unit,
    ) {
        val containerColor = if (selected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        }
        val contentColor = if (selected) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        }
        val border = if (selected) {
            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        } else {
            null
        }

        Surface(
            modifier = modifier
                .clip(RoundedCornerShape(20.dp))
                .clickable(onClick = onClick),
            shape = RoundedCornerShape(20.dp),
            color = containerColor,
            contentColor = contentColor,
            border = border,
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceContainerHighest,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(iconRes),
                            contentDescription = null,
                            tint = if (selected) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    if (selected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = contentColor.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }

    @Composable
    private fun AppProfileRow(
        app: AppEntry,
        iconBitmap: ImageBitmap?,
        profile: Int,
        @DrawableRes profileIconRes: Int,
        shape: RoundedCornerShape,
        onClick: () -> Unit,
    ) {
        val isCustom = profile != ThermalUtils.PROFILE_DEFAULT
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .clickable(onClick = onClick),
            shape = shape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (iconBitmap != null) {
                    Image(
                        bitmap = iconBitmap,
                        contentDescription = app.label,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp)),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = app.label,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = app.packageName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isCustom) MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = if (isCustom) MaterialTheme.colorScheme.onSecondaryContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            painter = painterResource(profileIconRes),
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = stringResource(ThermalUtils.getProfileLabelRes(profile)),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}
