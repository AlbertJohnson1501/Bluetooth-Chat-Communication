package com.sky.publichelpline.BluetoothChat

import android.app.Application
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class BluetoothDiscoveryViewModel(application: Application) : AndroidViewModel(application) {

    private val _devices = MutableStateFlow<List<BluetoothDeviceUi>>(emptyList())
    val devices: StateFlow<List<BluetoothDeviceUi>> = _devices

    private val bluetoothAdapter: BluetoothAdapter? = BluetoothAdapter.getDefaultAdapter()
    private val context: Context = application.applicationContext

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when(intent?.action) {
                BluetoothDevice.ACTION_FOUND -> {
                    val device: BluetoothDevice? =
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                    device?.let {
                        val ui = BluetoothDeviceUi(it.name, it.address)
                        if (_devices.value.none { d -> d.address == ui.address }) {
                            _devices.value = _devices.value + ui
                        }
                    }
                }
                BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                    // Could restart discovery if needed
                }
            }
        }
    }

    fun startDiscovery() {
        bluetoothAdapter?.let { bt ->
            // Register receiver
            val filter = IntentFilter().apply {
                addAction(BluetoothDevice.ACTION_FOUND)
                addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
            }
            context.registerReceiver(receiver, filter)

            if (bt.isDiscovering) bt.cancelDiscovery()
            bt.startDiscovery()
        }
    }

    override fun onCleared() {
        super.onCleared()
        try {
            context.unregisterReceiver(receiver)
        } catch (_: Exception) {}
    }
}
