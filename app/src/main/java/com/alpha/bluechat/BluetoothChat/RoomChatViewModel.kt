package com.sky.publichelpline.BluetoothChat

import android.app.Application
import android.bluetooth.BluetoothAdapter
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class ChatViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = ChatRepository(application)
    private val service = BluetoothChatService()

    val messages = repository.messages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _connected = MutableStateFlow(false)
    val connected = _connected.asStateFlow()

    private val _connectionError = MutableStateFlow<String?>(null)
    val connectionError = _connectionError.asStateFlow()

    init {
        // Start server automatically when ViewModel is created
        // This allows the device to accept incoming connections
        startServerInBackground()
    }

    fun send(text: String) {
        viewModelScope.launch {
            service.send(text)
            repository.addMessage("Me", text)
        }
    }

    private fun listenForMessages() {
        viewModelScope.launch(Dispatchers.IO) {
            while (_connected.value) {
                val msg = service.read()
                if (msg != null) {
                    repository.addMessage("Peer", msg)
                } else {
                    // Connection lost
                    _connected.value = false
                    break
                }
            }
        }
    }

    // Start server in background to accept incoming connections
    private fun startServerInBackground() {
        viewModelScope.launch(Dispatchers.IO) {
            service.startServer { device ->
                Log.d("ChatViewModel", "Incoming connection from: ${device.name}")
                _connected.value = true
                listenForMessages()
            }
        }
    }

    fun connectToDevice(device: BluetoothDeviceUi) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                _connectionError.value = null
                val btDevice = BluetoothAdapter.getDefaultAdapter().getRemoteDevice(device.address)
                val success = service.connect(btDevice)
                if (success) {
                    _connected.value = true
                    listenForMessages()
                } else {
                    _connectionError.value = "Failed to connect to ${device.name}"
                }
            } catch (e: Exception) {
                _connectionError.value = "Connection error: ${e.message}"
                Log.e("ChatViewModel", "Connection error", e)
            }
        }
    }

    override fun onCleared() {
        service.close()
        super.onCleared()
    }
}