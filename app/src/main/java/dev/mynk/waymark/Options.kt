package dev.mynk.waymark

import android.content.Context
import androidx.compose.runtime.*
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

class Options(context: Context) {
    private val prefs = context.getSharedPreferences("options", Context.MODE_PRIVATE)
    private val initial = prefs.all

    private inner class Option<T : Any>(private val default: T) : ReadWriteProperty<Any, T> {
        private var value by mutableStateOf<T?>(null)
        @Suppress("UNCHECKED_CAST")
        override fun getValue(thisRef: Any, property: KProperty<*>): T =
            value ?: (initial[property.name] as? T ?: default)

        override fun setValue(thisRef: Any, property: KProperty<*>, value: T) {
            this.value = value
            val edit = prefs.edit()
            when (value) {
                is Boolean -> edit.putBoolean(property.name, value)
                is Int -> edit.putInt(property.name, value)
            }
            edit.apply()
        }
    }
    var theme by Option(2)
    var appleUI by Option(false)
    var accent by Option(Palette.NEBULA.ordinal)
    var appleAccent by Option(Palette.GLACIER.ordinal)
    var opacity by Option(60)
    var frost by Option(16)
    var oled by Option(false)
    var pulse by Option(true)
    var motion by Option(1)
    val duration get() = when (motion) { 0 -> 0; 2 -> 150; else -> 300 }
    var miles by Option(false)
    var animate by Option(true)
    var online by Option(true)
    var mapTheme by Option(0)
    fun resolveMap(appDark: Boolean, choice: Int = baseMap) = BaseMap.resolve(choice, when (mapTheme) {
        1 -> false
        2 -> true
        else -> appDark
    })
    var baseMap by Option(when (initial["nightMap"]) {
        false -> 1
        true -> 0
        else -> BaseMap.choices.indexOf(BaseMap.APPLE) + 1
    })
    var buildings by Option(true)
    var perspective by Option(false)
    var landmarks by Option(true)
    var transit by Option(true)
    var roads by Option(true)
    var cinema by Option(false)
    var speedZoom by Option(false)
    var lowPower by Option(false)
    var zoom by Option(15)
    var haptics by Option(true)
    var keepAwake by Option(false)
    var history by Option(true)
    var follow by Option(true)
    var speed by Option(30)
    var radius by Option(500)
    var accuracy by Option(5)
    var altitude by Option(0)
    var interval by Option(1)
    var jitter by Option(0)
    var loop by Option(false)
    var network by Option(false)
    var google by Option(true)
    var timeout by Option(0)
    val tickMs get() = listOf(500L, 1000L, 2000L, 5000L)[interval]
    val stopMinutes get() = listOf(0, 5, 15, 30, 60, 120)[timeout]
    val speedText get() = if (miles) "%.1f mph".format(speed / 1.609344) else "$speed km/h"
}
