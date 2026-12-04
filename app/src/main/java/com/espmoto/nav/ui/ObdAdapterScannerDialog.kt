package com.espmoto.nav.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.espmoto.nav.ble.ScannedObdDevice

private val BgDark = Color(0xFF0D0F14)
private val SurfaceDark = Color(0xFF161A22)
private val SurfaceBorder = Color(0xFF262C38)
private val EspMotoOrange = Color(0xFFFF5500)
private val TextSilver = Color(0xFFD0D4DC)
private val TextMuted = Color(0xFF7A8396)
private val StatusGreen = Color(0xFF00E676)
private val StatusAmber = Color(0xFFFFB300)

@Composable
fun ObdAdapterScannerDialog(
    scanResults: List<ScannedObdDevice>,
    isScanning: Boolean,
    onStartScan: (includeAll: Boolean) -> Unit,
    onStopScan: () -> Unit,
    onPairDevice: (device: ScannedObdDevice, pin: String, requireBond: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var showAll by remember { mutableStateOf(false) }
    var selectedDevice by remember { mutableStateOf<ScannedObdDevice?>(null) }
    var requireBond by remember { mutableStateOf(false) }
    var pinText by remember { mutableStateOf("") }
    var pairSubmitted by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        onStartScan(showAll)
    }

    DisposableEffect(Unit) {
        onDispose {
            if (!pairSubmitted) {
                onStopScan()
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xCC0D0F14))
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = SurfaceDark,
                border = BorderStroke(1.dp, SurfaceBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .let { if (selectedDevice == null) it.fillMaxHeight(0.86f) else it }
            ) {
                val chosen = selectedDevice
                if (chosen == null) {
                    ScannerListStep(
                        scanResults = scanResults,
                        isScanning = isScanning,
                        showAll = showAll,
                        onSelectFilter = { includeAll ->
                            showAll = includeAll
                            onStartScan(includeAll)
                        },
                        onRescan = { onStartScan(showAll) },
                        onDeviceClick = { dev ->
                            if (isScanning) {
                                onStopScan()
                            }
                            requireBond = false
                            pinText = ""
                            selectedDevice = dev
                        },
                        onCancel = onDismiss
                    )
                } else {
                    ScannerPairStep(
                        device = chosen,
                        requireBond = requireBond,
                        pinText = pinText,
                        onRequireBondChange = { requireBond = it },
                        onPinChange = { input ->
                            pinText = input.filter { it.isDigit() }.take(6)
                        },
                        onBack = { selectedDevice = null },
                        onConfirmPair = {
                            pairSubmitted = true
                            onPairDevice(chosen, pinText, requireBond)
                            onDismiss()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ScannerListStep(
    scanResults: List<ScannedObdDevice>,
    isScanning: Boolean,
    showAll: Boolean,
    onSelectFilter: (includeAll: Boolean) -> Unit,
    onRescan: () -> Unit,
    onDeviceClick: (ScannedObdDevice) -> Unit,
    onCancel: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "SCAN OBD ADAPTERS",
                    color = EspMotoOrange,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.7.sp
                )
                Text(
                    text = "ESP32 scans nearby BLE ELM327 adapters",
                    color = TextMuted,
                    fontSize = 11.sp
                )
            }

            if (isScanning) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CircularProgressIndicator(
                        color = EspMotoOrange,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Scanning",
                        color = StatusAmber,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(8.dp),
            color = BgDark,
            border = BorderStroke(1.dp, StatusAmber.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Turn bike ignition ON and plug in your BLE ELM327 adapter. " +
                    "If your adapter has a pairing button (e.g. OBDLink CX), press it now.",
                color = TextSilver,
                fontSize = 11.sp,
                lineHeight = 15.sp,
                modifier = Modifier.padding(9.dp)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = !showAll,
                onClick = { onSelectFilter(false) },
                label = { Text("OBD Adapters", fontSize = 11.sp) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = EspMotoOrange.copy(alpha = 0.22f),
                    selectedLabelColor = EspMotoOrange,
                    containerColor = BgDark,
                    labelColor = TextSilver
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = !showAll,
                    borderColor = SurfaceBorder,
                    selectedBorderColor = EspMotoOrange
                )
            )

            FilterChip(
                selected = showAll,
                onClick = { onSelectFilter(true) },
                label = { Text("All BLE Devices", fontSize = 11.sp) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = EspMotoOrange.copy(alpha = 0.22f),
                    selectedLabelColor = EspMotoOrange,
                    containerColor = BgDark,
                    labelColor = TextSilver
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = showAll,
                    borderColor = SurfaceBorder,
                    selectedBorderColor = EspMotoOrange
                )
            )

            Spacer(modifier = Modifier.weight(1f))

            OutlinedButton(
                onClick = onRescan,
                border = BorderStroke(1.dp, EspMotoOrange),
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.height(32.dp)
            ) {
                Text(
                    text = "Rescan",
                    color = EspMotoOrange,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(10.dp),
            color = BgDark,
            border = BorderStroke(1.dp, SurfaceBorder),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            if (scanResults.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isScanning) {
                            "Listening for BLE OBD-II adapters..."
                        } else {
                            "No matching BLE devices found.\nTap Rescan or switch to All BLE Devices."
                        },
                        color = TextMuted,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(scanResults, key = { it.mac }) { dev ->
                        ScannedObdDeviceRow(
                            device = dev,
                            onClick = { onDeviceClick(dev) }
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            OutlinedButton(
                onClick = onCancel,
                border = BorderStroke(1.dp, SurfaceBorder),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("Cancel", color = TextSilver, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun ScannedObdDeviceRow(
    device: ScannedObdDevice,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = SurfaceDark,
        border = BorderStroke(
            width = 1.dp,
            color = if (device.likelyObd) EspMotoOrange.copy(alpha = 0.55f) else SurfaceBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = device.name.ifBlank { "Unnamed BLE Device" },
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = device.mac,
                    color = TextMuted,
                    fontSize = 11.sp
                )
            }

            if (device.svcHint.isNotBlank() && !device.svcHint.equals("NONE", ignoreCase = true)) {
                Box(
                    modifier = Modifier
                        .background(
                            color = if (device.likelyObd) {
                                StatusGreen.copy(alpha = 0.16f)
                            } else {
                                SurfaceBorder.copy(alpha = 0.7f)
                            },
                            shape = RoundedCornerShape(6.dp)
                        )
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = device.svcHint,
                        color = if (device.likelyObd) StatusGreen else TextSilver,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Box(
                modifier = Modifier
                    .background(
                        color = BgDark,
                        shape = RoundedCornerShape(999.dp)
                    )
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "${device.rssi} dBm",
                    color = TextSilver,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun ScannerPairStep(
    device: ScannedObdDevice,
    requireBond: Boolean,
    pinText: String,
    onRequireBondChange: (Boolean) -> Unit,
    onPinChange: (String) -> Unit,
    onBack: () -> Unit,
    onConfirmPair: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "PAIR OBD ADAPTER",
                color = EspMotoOrange,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.7.sp
            )
            Text(
                text = "Configure ESP32 pairing options for this adapter",
                color = TextMuted,
                fontSize = 11.sp
            )
        }

        Surface(
            shape = RoundedCornerShape(10.dp),
            color = BgDark,
            border = BorderStroke(1.dp, SurfaceBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = device.name.ifBlank { "Unnamed BLE Device" },
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "MAC: ${device.mac}",
                    color = TextSilver,
                    fontSize = 12.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Address: ${if (device.addrType == 1) "Random" else "Public"}",
                        color = TextMuted,
                        fontSize = 11.sp
                    )
                    Text(
                        text = "Service Hint: ${device.svcHint.ifBlank { "NONE" }}",
                        color = if (device.likelyObd) StatusGreen else TextMuted,
                        fontSize = 11.sp,
                        fontWeight = if (device.likelyObd) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(10.dp),
            color = BgDark,
            border = BorderStroke(1.dp, SurfaceBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Require BLE Bonding / Encryption",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Enable for adapters that require BLE pairing/encryption (e.g. OBDLink CX)",
                        color = TextMuted,
                        fontSize = 11.sp,
                        lineHeight = 14.sp
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Switch(
                    checked = requireBond,
                    onCheckedChange = onRequireBondChange,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = EspMotoOrange,
                        uncheckedTrackColor = SurfaceBorder
                    )
                )
            }
        }

        OutlinedTextField(
            value = pinText,
            onValueChange = onPinChange,
            label = { Text("BLE Passkey / PIN (0–6 digits, optional)", fontSize = 11.sp) },
            placeholder = { Text("Leave blank if none / Just Works", fontSize = 12.sp) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = EspMotoOrange,
                unfocusedBorderColor = SurfaceBorder,
                focusedContainerColor = BgDark,
                unfocusedContainerColor = BgDark,
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedLabelColor = EspMotoOrange,
                unfocusedLabelColor = TextMuted
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onBack,
                border = BorderStroke(1.dp, SurfaceBorder),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
            ) {
                Text("Back", color = TextSilver, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }

            Button(
                onClick = onConfirmPair,
                colors = ButtonDefaults.buttonColors(containerColor = EspMotoOrange),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .weight(1.4f)
                    .height(42.dp)
            ) {
                Text("Pair with ESP32", fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
