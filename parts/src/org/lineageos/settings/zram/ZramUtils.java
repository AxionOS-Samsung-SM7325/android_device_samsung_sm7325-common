/*
 * Copyright (C) 2026 The LineageOS Project
 *               2026 Project Kernel Panic
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.lineageos.settings.zram;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemProperties;
import android.util.Log;
import android.widget.Toast;

import androidx.preference.PreferenceManager;

import org.lineageos.settings.R;

public class ZramUtils {
    private static final String TAG = "ZramUtils";
    private static final String ZRAM_PROP = "persist.vendor.zram.size";
    private static final String ZRAM_COMP_PROP = "persist.vendor.zram.comp_algorithm";
    private static final String SWAPPINESS_PROP = "persist.vendor.vm.swappiness";

    private static final String PREF_ZRAM_SIZE = "zram_size";
    private static final String PREF_ZRAM_COMP = "zram_compression";
    private static final String PREF_SWAPPINESS = "swappiness";

    private final Context mContext;
    private final SharedPreferences mSharedPrefs;

    public ZramUtils(Context context) {
        mContext = context;
        mSharedPrefs = PreferenceManager.getDefaultSharedPreferences(context);
    }

    public int getCurrentZramSize() {
        String propValue = SystemProperties.get(ZRAM_PROP, "-1");
        if (!"-1".equals(propValue) && !propValue.isEmpty()) {
            try {
                return Integer.parseInt(propValue);
            } catch (NumberFormatException e) {
                Log.e(TAG, "Invalid ZRAM size property: " + propValue);
            }
        }
        try {
            return Integer.parseInt(mSharedPrefs.getString(PREF_ZRAM_SIZE, "-1"));
        } catch (Exception e) {
            return -1;
        }
    }

    public void setZramSize(int size) {
        if (size != 0 && size != 2 && size != 4 && size != 6 && size != 8 && size != -1) {
            Log.w(TAG, "Invalid ZRAM size: " + size);
            return;
        }
        mSharedPrefs.edit().putString(PREF_ZRAM_SIZE, String.valueOf(size)).apply();
        SystemProperties.set(ZRAM_PROP, String.valueOf(size));
        Toast.makeText(mContext, R.string.zram_change_applied, Toast.LENGTH_SHORT).show();
    }

    public String getCurrentCompression() {
        String propValue = SystemProperties.get(ZRAM_COMP_PROP, "");
        if (!propValue.isEmpty()) {
            return propValue;
        }
        return mSharedPrefs.getString(PREF_ZRAM_COMP, "lz4");
    }

    public void setCompressionAlgorithm(String algorithm) {
        if (!"lz4".equals(algorithm) && !"lzo".equals(algorithm) &&
                !"lzo-rle".equals(algorithm) && !"zstd".equals(algorithm)) {
            Log.w(TAG, "Invalid compression algorithm: " + algorithm);
            return;
        }
        mSharedPrefs.edit().putString(PREF_ZRAM_COMP, algorithm).apply();
        SystemProperties.set(ZRAM_COMP_PROP, algorithm);
    }

    public int getCurrentSwappiness() {
        String propValue = SystemProperties.get(SWAPPINESS_PROP, "");
        if (!propValue.isEmpty()) {
            try {
                return Integer.parseInt(propValue);
            } catch (NumberFormatException ignored) {
            }
        }
        return mSharedPrefs.getInt(PREF_SWAPPINESS, 60);
    }

    public void setSwappiness(int value) {
        if (value < 0 || value > 100) {
            Log.w(TAG, "Invalid swappiness value: " + value);
            return;
        }
        mSharedPrefs.edit().putInt(PREF_SWAPPINESS, value).apply();
        SystemProperties.set(SWAPPINESS_PROP, String.valueOf(value));
        Toast.makeText(mContext, R.string.zram_change_applied, Toast.LENGTH_SHORT).show();
    }
}
