/*
 * SPDX-FileCopyrightText: The LineageOS Project
 *                         Project Kernel Panic
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.charge

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import org.lineageos.settings.R
import org.lineageos.settings.ui.ExpressiveFooter
import org.lineageos.settings.ui.ExpressiveGroup
import org.lineageos.settings.ui.ExpressiveScaffold
import org.lineageos.settings.ui.ExpressiveScreen
import org.lineageos.settings.ui.ExpressiveSwitchRow
import org.lineageos.settings.ui.ExpressiveTheme

class BypassChargingActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val supported = BypassChargingUtils.isSupported()

        setContent {
            val context = LocalContext.current
            var bypass by remember { mutableStateOf(BypassChargingUtils.isEnabled(context)) }

            ExpressiveTheme {
                ExpressiveScaffold(
                    title = stringResource(R.string.bypass_charging_title),
                    onBack = { finish() },
                ) { padding ->
                    ExpressiveScreen(modifier = Modifier.padding(padding)) {
                        ExpressiveGroup(title = "") {
                            item {
                                ExpressiveSwitchRow(
                                    titleText = stringResource(R.string.bypass_charging_switch_title),
                                    summaryText = stringResource(
                                        if (supported) R.string.bypass_charging_switch_summary
                                        else R.string.charge_boost_unsupported
                                    ),
                                    isChecked = bypass && supported,
                                    isEnabled = supported,
                                    onChange = {
                                        BypassChargingUtils.setEnabled(context, it)
                                        bypass = it
                                    },
                                )
                            }
                        }
                        ExpressiveFooter(stringResource(R.string.bypass_charging_footer))
                    }
                }
            }
        }
    }
}
