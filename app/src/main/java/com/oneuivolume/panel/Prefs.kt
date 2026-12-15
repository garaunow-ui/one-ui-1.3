package com.oneuivolume.panel

import android.content.Context
import android.content.SharedPreferences
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

class Prefs(context: Context) {
    val sp: SharedPreferences =
        context.applicationContext.getSharedPreferences("oneui_volume", Context.MODE_PRIVATE)

    private fun int(key: String, def: Int) = object : ReadWriteProperty<Any?, Int> {
        override fun getValue(thisRef: Any?, property: KProperty<*>): Int = sp.getInt(key, def)
        override fun setValue(thisRef: Any?, property: KProperty<*>, value: Int) {
            sp.edit().putInt(key, value).apply()
        }
    }

    private fun bool(key: String, def: Boolean) = object : ReadWriteProperty<Any?, Boolean> {
        override fun getValue(thisRef: Any?, property: KProperty<*>): Boolean = sp.getBoolean(key, def)
        override fun setValue(thisRef: Any?, property: KProperty<*>, value: Boolean) {
            sp.edit().putBoolean(key, value).apply()
        }
    }

    var interceptKeys by bool("intercept_keys", true)
    var edgeEnabled by bool("edge_enabled", true)
    var edgeSide by int("edge_side", 1)            // 0 = kiri, 1 = kanan
    var edgeWidthDp by int("edge_width", 24)
    var edgeHeightPct by int("edge_height", 35)
    var edgePosPct by int("edge_pos", 50)
    var edgeDistanceDp by int("edge_distance", 28)
    var edgeVisible by bool("edge_visible", false)
    var panelSide by int("panel_side", 1)          // 0 = kiri, 1 = kanan
    var timeoutSec by int("timeout", 3)
    var haptic by bool("haptic", true)
    var keepAlive by bool("keep_alive", true)
    var highRefresh by bool("high_refresh", true)
    var theme by int("theme", 0)                   // 0 Dark, 1 White, 2 Liquid Glass
    var panelScalePct by int("panel_scale", 100)
    var primary by int("primary", 0)               // 0 = otomatis, 1.. = Streams.all[i-1]
}
