package com.tradutsanta.app.engine

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Rileva in tempo reale auricolari cablati, USB e Bluetooth (A2DP/SCO/LE). */
class HeadsetMonitor(context: Context) {
    private val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val types: Set<Int> = buildSet {
        add(AudioDeviceInfo.TYPE_WIRED_HEADSET)
        add(AudioDeviceInfo.TYPE_WIRED_HEADPHONES)
        add(AudioDeviceInfo.TYPE_USB_HEADSET)
        add(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP)
        add(AudioDeviceInfo.TYPE_BLUETOOTH_SCO)
        add(AudioDeviceInfo.TYPE_HEARING_AID)
        if (Build.VERSION.SDK_INT >= 31) add(AudioDeviceInfo.TYPE_BLE_HEADSET)
    }

    private fun check(): Boolean =
        am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { it.type in types }

    private val _connected = MutableStateFlow(check())
    val connected: StateFlow<Boolean> = _connected.asStateFlow()

    private val callback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) { _connected.value = check() }
        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) { _connected.value = check() }
    }

    init { am.registerAudioDeviceCallback(callback, Handler(Looper.getMainLooper())) }

    fun release() = am.unregisterAudioDeviceCallback(callback)
}
