/*
 * SPDX-FileCopyrightText: 2026 Project Kernel Panic
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.camera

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

class CameraRingActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val supported = CameraRingUtils.isSupported(this)

        setContent {
            val context = LocalContext.current
            var enabled by remember { mutableStateOf(CameraRingUtils.isEnabled(context)) }

            ExpressiveTheme {
                ExpressiveScaffold(
                    title = stringResource(R.string.camera_ring_title),
                    onBack = { finish() },
                ) { padding ->
                    ExpressiveScreen(modifier = Modifier.padding(padding)) {
                        ExpressiveGroup(title = "") {
                            item {
                                ExpressiveSwitchRow(
                                    titleText = stringResource(R.string.camera_ring_switch_title),
                                    summaryText = stringResource(
                                        if (supported) R.string.camera_ring_switch_summary
                                        else R.string.camera_ring_unsupported
                                    ),
                                    isChecked = enabled && supported,
                                    isEnabled = supported,
                                    onChange = {
                                        if (CameraRingUtils.setEnabled(context, it)) {
                                            enabled = it
                                        }
                                    },
                                )
                            }
                        }
                        ExpressiveFooter(stringResource(R.string.camera_ring_footer))
                    }
                }
            }
        }
    }
}
