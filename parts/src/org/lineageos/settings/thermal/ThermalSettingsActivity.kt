/*
 * SPDX-FileCopyrightText: 2026 Project Kernel Panic
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.thermal

import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.lineageos.settings.R
import org.lineageos.settings.ui.ExpressiveFooter
import org.lineageos.settings.ui.ExpressiveGroup
import org.lineageos.settings.ui.ExpressiveScaffold
import org.lineageos.settings.ui.ExpressiveScreen
import org.lineageos.settings.ui.ExpressiveTheme

class ThermalSettingsActivity : ComponentActivity() {

    private data class AppEntry(val label: String, val packageName: String)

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
            var manualProfile by remember { mutableIntStateOf(ThermalUtils.getManualProfile(context)) }
            var editingApp by remember { mutableStateOf<AppEntry?>(null) }
            var refreshTick by remember { mutableIntStateOf(0) }

            ExpressiveTheme {
                ExpressiveScaffold(
                    title = stringResource(R.string.thermal_title),
                    onBack = { finish() },
                ) { padding ->
                    ExpressiveScreen(modifier = Modifier.padding(padding)) {
                        ExpressiveGroup(title = stringResource(R.string.thermal_manual_section)) {
                            for (profile in ThermalUtils.ALL_PROFILES) {
                                    item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            ThermalUtils.setManualProfile(context, profile)
                                            manualProfile = profile
                                        }
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    RadioButton(
                                        selected = manualProfile == profile,
                                        onClick = {
                                            ThermalUtils.setManualProfile(context, profile)
                                            manualProfile = profile
                                        },
                                    )
                                    Text(
                                        text = stringResource(ThermalUtils.getProfileLabelRes(profile)),
                                        style = MaterialTheme.typography.bodyLarge,
                                    )
                                }
                                    }
                            }
                        }

                        ExpressiveGroup(title = stringResource(R.string.thermal_per_app_section)) {
                            for (app in apps) {
                                    item {
                                @Suppress("UNUSED_EXPRESSION")
                                refreshTick
                                val appProfile = ThermalUtils.getAppProfile(context, app.packageName)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { editingApp = app }
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = app.label,
                                            style = MaterialTheme.typography.bodyLarge,
                                        )
                                        Text(
                                            text = stringResource(ThermalUtils.getProfileLabelRes(appProfile)),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                    }
                            }
                        }

                        ExpressiveFooter(stringResource(R.string.thermal_footer))
                    }
                }

                editingApp?.let { target ->
                    val currentAppProfile = ThermalUtils.getAppProfile(context, target.packageName)
                    AlertDialog(
                        onDismissRequest = { editingApp = null },
                        title = { Text(target.label) },
                        text = {
                            Column {
                                ThermalUtils.ALL_PROFILES.forEach { profile ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                ThermalUtils.setAppProfile(context, target.packageName, profile)
                                                refreshTick++
                                                editingApp = null
                                            }
                                            .padding(vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        RadioButton(
                                            selected = currentAppProfile == profile,
                                            onClick = {
                                                ThermalUtils.setAppProfile(context, target.packageName, profile)
                                                refreshTick++
                                                editingApp = null
                                            },
                                        )
                                        Text(stringResource(ThermalUtils.getProfileLabelRes(profile)))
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
