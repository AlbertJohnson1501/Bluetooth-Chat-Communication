package com.sky.publichelpline.BluetoothChat

import android.Manifest
import android.app.Application
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel

// ------------------------ App States ------------------------
enum class AppState {
    PERMISSION,
    BLUETOOTH_OFF,
    DISCOVERABLE_PROMPT,
    DISCOVERY,
    CONNECTING,
    CHAT
}

// ------------------------ Device UI ------------------------
data class BluetoothDeviceUi(
    val name: String?,
    val address: String
) {
    fun toBluetoothDevice(): BluetoothDevice =
        BluetoothAdapter.getDefaultAdapter().getRemoteDevice(address)
}

// ------------------------ Root Composable ------------------------
@Composable
fun AppRoot(viewModel: ChatViewModel) {
    var appState by remember { mutableStateOf(AppState.PERMISSION) }
    var selectedDevice by remember { mutableStateOf<BluetoothDeviceUi?>(null) }

    when (appState) {

        AppState.PERMISSION -> PermissionScreen { appState = AppState.BLUETOOTH_OFF }

        AppState.BLUETOOTH_OFF -> BluetoothEnableScreen { appState = AppState.DISCOVERABLE_PROMPT }

        AppState.DISCOVERABLE_PROMPT -> MakeDiscoverableScreen {
            appState = AppState.DISCOVERY
        }

        AppState.DISCOVERY -> BluetoothDiscoveryScreen(
            onDeviceSelected = { device ->
                selectedDevice = device
                appState = AppState.CONNECTING
                viewModel.connectToDevice(device)
            },
            onWaitForConnection = {
                // User chooses to wait for incoming connection
                appState = AppState.CHAT
            }
        )

        AppState.CONNECTING -> selectedDevice?.let { device ->
            BluetoothConnectingScreen(device, viewModel) {
                appState = AppState.CHAT
            }
        }

        AppState.CHAT -> ChatScreen(viewModel)
    }
}

// ------------------------ Permission Screen ------------------------
@Composable
fun PermissionScreen(onGranted: () -> Unit) {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        if (perms.values.all { it }) onGranted()
    }

    Column(
        Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("Bluetooth & Location permissions required")
        Spacer(Modifier.height(12.dp))
        Button(onClick = {
            launcher.launch(
                arrayOf(
                    Manifest.permission.BLUETOOTH_SCAN,
                    Manifest.permission.BLUETOOTH_CONNECT,
                    Manifest.permission.ACCESS_FINE_LOCATION
                )
            )
        }) { Text("Grant Permissions") }
    }
}

// ------------------------ Enable Bluetooth ------------------------
@Composable
fun BluetoothEnableScreen(onEnabled: () -> Unit) {
    val context = LocalContext.current
    val bluetoothAdapter = BluetoothAdapter.getDefaultAdapter()

    val enableLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            if (bluetoothAdapter.isEnabled) onEnabled()
        }

    Column(
        Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("Bluetooth is required")
        Spacer(Modifier.height(12.dp))
        Button(onClick = {
            enableLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
        }) { Text("Enable Bluetooth") }
    }
}

// ------------------------ Make Discoverable ------------------------
@Composable
fun MakeDiscoverableScreen(onDone: () -> Unit) {
    val context = LocalContext.current
    var showDialog by remember { mutableStateOf(true) }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { },
            title = { Text("Make your device discoverable?") },
            text = { Text("Other devices need to see your device to connect. This app is also listening for incoming connections.") },
            confirmButton = {
                Button(onClick = {
                    val intent = Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE).apply {
                        putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 300)
                    }
                    context.startActivity(intent)
                    showDialog = false
                    onDone()
                }) { Text("Allow") }
            },
            dismissButton = {
                Button(onClick = {
                    showDialog = false
                    onDone()
                }) { Text("Skip") }
            }
        )
    }
}

// ------------------------ Discovery Screen ------------------------
@Composable
fun BluetoothDiscoveryScreen(
    onDeviceSelected: (BluetoothDeviceUi) -> Unit,
    onWaitForConnection: () -> Unit
) {
    val context = LocalContext.current
    val viewModel: BluetoothDiscoveryViewModel =
        viewModel(factory = object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return BluetoothDiscoveryViewModel(context.applicationContext as Application) as T
            }
        })

    val devices by viewModel.devices.collectAsState()

    LaunchedEffect(Unit) { viewModel.startDiscovery() }

    Column(
        Modifier.fillMaxSize().padding(16.dp)
    ) {
        Text("Nearby Bluetooth Devices", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))

        Text(
            "This device is listening for incoming connections",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary
        )

        Spacer(Modifier.height(8.dp))

        Button(
            onClick = onWaitForConnection,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Wait for Someone to Connect to Me")
        }

        Spacer(Modifier.height(16.dp))

        Divider()

        Spacer(Modifier.height(16.dp))

        Text("Or connect to a device:", style = MaterialTheme.typography.titleMedium)

        Spacer(Modifier.height(8.dp))

        if (devices.isEmpty()) {
            Text("Scanning...", color = MaterialTheme.colorScheme.primary)
        }

        LazyColumn {
            items(devices) { device ->
                Card(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .clickable { onDeviceSelected(device) }
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text(device.name ?: "Unknown Device")
                        Text(device.address, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

// ------------------------ Connecting Screen ------------------------
@Composable
fun BluetoothConnectingScreen(
    device: BluetoothDeviceUi,
    viewModel: ChatViewModel,
    onConnected: () -> Unit
) {
    val connected by viewModel.connected.collectAsState()
    val error by viewModel.connectionError.collectAsState()

    LaunchedEffect(connected) {
        if (connected) onConnected()
    }

    Column(
        Modifier.fillMaxSize().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (error == null) {
            CircularProgressIndicator()
            Spacer(Modifier.height(12.dp))
            Text("Connecting to ${device.name ?: "device"}")
            Spacer(Modifier.height(8.dp))
            Text(
                "A pairing request may appear on both devices",
                style = MaterialTheme.typography.bodySmall
            )
        } else {
            Text(
                error ?: "Connection failed",
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}

// ------------------------ Chat Screen ------------------------
@Composable
fun ChatScreen(viewModel: ChatViewModel) {
    val messages by viewModel.messages.collectAsState()
    val connected by viewModel.connected.collectAsState()
    var input by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize()) {
        // Connection status
        Surface(
            color = if (connected) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.errorContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = if (connected) "Connected" else "Disconnected",
                modifier = Modifier.padding(8.dp),
                style = MaterialTheme.typography.bodySmall
            )
        }

        // Messages
        LazyColumn(
            Modifier.weight(1f).padding(16.dp),
            reverseLayout = false
        ) {
            items(messages) { msg ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (msg.sender == "Me")
                            MaterialTheme.colorScheme.primaryContainer
                        else
                            MaterialTheme.colorScheme.secondaryContainer
                    )
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text(
                            msg.sender,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(msg.text)
                    }
                }
            }
        }

        // Input
        Row(
            Modifier
                .fillMaxWidth()
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Type a message...") },
                enabled = connected
            )
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = {
                    if (input.isNotBlank()) {
                        viewModel.send(input)
                        input = ""
                    }
                },
                enabled = connected && input.isNotBlank()
            ) {
                Text("Send")
            }
        }
    }
}