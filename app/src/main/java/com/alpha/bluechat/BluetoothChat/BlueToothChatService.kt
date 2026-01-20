package com.sky.publichelpline.BluetoothChat

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothServerSocket
import android.bluetooth.BluetoothSocket
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.*

class BluetoothChatService {

    companion object {
        private const val SERVICE_NAME = "BTChatService"
        private val MY_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
        private const val TAG = "BluetoothChatService"
    }

    private val bluetoothAdapter: BluetoothAdapter? = BluetoothAdapter.getDefaultAdapter()

    private var serverThread: Thread? = null
    private var socket: BluetoothSocket? = null
    private var inStream: InputStream? = null
    private var outStream: OutputStream? = null

    // --------------------
    // 1️⃣ Start Server Socket (for incoming connections)
    // --------------------
    fun startServer(onConnected: (BluetoothDevice) -> Unit) {
        serverThread = Thread {
            try {
                val serverSocket: BluetoothServerSocket? =
                    bluetoothAdapter?.listenUsingRfcommWithServiceRecord(SERVICE_NAME, MY_UUID)

                val clientSocket = serverSocket?.accept() // blocking call
                if (clientSocket != null) {
                    socket = clientSocket
                    inStream = socket?.inputStream
                    outStream = socket?.outputStream
                    onConnected(socket!!.remoteDevice)
                    serverSocket.close()
                }
            } catch (e: IOException) {
                Log.e(TAG, "Server socket error: ${e.message}")
            }
        }
        serverThread?.start()
    }

    // --------------------
    // 2️⃣ Connect as Client
    // --------------------
    suspend fun connect(device: BluetoothDevice): Boolean = withContext(Dispatchers.IO) {
        return@withContext try {
            val tmpSocket = device.createRfcommSocketToServiceRecord(MY_UUID)
            bluetoothAdapter?.cancelDiscovery() // always cancel discovery before connecting
            tmpSocket.connect() // blocking
            socket = tmpSocket
            inStream = socket?.inputStream
            outStream = socket?.outputStream
            true
        } catch (e: IOException) {
            Log.e(TAG, "Client connect failed: ${e.message}")
            false
        }
    }

    // --------------------
    // 3️⃣ Send a message
    // --------------------
    fun send(message: String) {
        try {
            outStream?.write(message.toByteArray(Charsets.UTF_8))
        } catch (e: IOException) {
            Log.e(TAG, "Send failed: ${e.message}")
        }
    }

    // --------------------
    // 4️⃣ Read a message (blocking call)
    // --------------------
    fun read(): String? {
        return try {
            val buffer = ByteArray(1024)
            val bytesRead = inStream?.read(buffer) ?: -1
            if (bytesRead > 0) String(buffer, 0, bytesRead, Charsets.UTF_8)
            else null
        } catch (e: IOException) {
            Log.e(TAG, "Read failed: ${e.message}")
            null
        }
    }

    // --------------------
    // 5️⃣ Close everything
    // --------------------
    fun close() {
        try { inStream?.close() } catch (_: IOException) {}
        try { outStream?.close() } catch (_: IOException) {}
        try { socket?.close() } catch (_: IOException) {}
        try { serverThread?.interrupt() } catch (_: Exception) {}
    }
}
