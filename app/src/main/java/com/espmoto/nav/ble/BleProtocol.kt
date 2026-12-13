package com.espmoto.nav.ble

import com.espmoto.nav.obd.MetricId
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

object BleProtocol {
    const val DEVICE_NAME = "espMoto"
    val NAV_SERVICE_UUID: UUID = UUID.fromString("4fafc201-1fb5-459e-8fcc-c5c9c331914b")
    val NAV_CHAR_UUID: UUID = UUID.fromString("beb5483e-36e1-4688-b7f5-ea07361b26a8")
    val OBD_CONFIG_CHAR_UUID: UUID = UUID.fromString("beb5483e-36e1-4688-b7f5-ea07361b26a9")
    val PAIR_CHAR_UUID: UUID = UUID.fromString("beb5483e-36e1-4688-b7f5-ea07361b26aa")
    val SIM_OBD_CHAR_UUID: UUID = UUID.fromString("beb5483e-36e1-4688-b7f5-ea07361b26ab")
    val OBD_PAIR_CTRL_CHAR_UUID: UUID = UUID.fromString("beb5483e-36e1-4688-b7f5-ea07361b26ac")
    val OBD_PAIR_EVT_CHAR_UUID: UUID = UUID.fromString("beb5483e-36e1-4688-b7f5-ea07361b26ad")
    val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
}

enum class ObdLinkState {
    UNPAIRED,
    SCANNING,
    CONNECTING,
    BONDING,
    DISCOVERING,
    INIT_ELM,
    READY,
    BACKOFF,
    ERROR;

    companion object {
        fun fromWire(v: String): ObdLinkState =
            entries.firstOrNull { it.name.equals(v.trim(), ignoreCase = true) } ?: UNPAIRED
    }
}

data class ObdAdapterStatus(
    val state: ObdLinkState = ObdLinkState.UNPAIRED,
    val mac: String = "",
    val addrType: Int = 0,
    val name: String = "",
    val bonded: Boolean = false,
    val elmVersion: String = "",
    val voltage: String = "",
    val protocol: String = "",
    val lastError: String = ""
) {
    val isPaired: Boolean
        get() = mac.isNotBlank() && state != ObdLinkState.UNPAIRED

    val isWaitingForEcu: Boolean
        get() = state == ObdLinkState.READY && lastError.equals("ECU_WAIT", ignoreCase = true)

    fun friendlyError(): String? = when (lastError.trim().uppercase(Locale.US)) {
        "" -> null
        "ECU_WAIT" ->
            "Adapter connected — waiting for bike ignition / ECU to wake up."
        "CONNECT_FAILED" ->
            "Could not connect to OBD adapter. Turn bike ignition ON and make sure the adapter is plugged in and within range."
        "AUTH_FAILED" ->
            "Bluetooth pairing/bonding failed. Check the passkey/PIN or press the adapter's pairing button and try again."
        "NO_UART_SERVICE" ->
            "No supported BLE OBD serial service found on this device. Make sure you selected a BLE ELM327 adapter."
        "SUBSCRIBE_FAILED" ->
            "Connected to adapter, but failed to subscribe to OBD notifications. Try reconnecting."
        "ELM_NO_PROMPT" ->
            "Adapter did not respond with an ELM327 prompt (>). Verify bike ignition is ON and try reconnecting."
        else -> lastError
    }
}

data class ScannedObdDevice(
    val mac: String,
    val addrType: Int,
    val rssi: Int,
    val likelyObd: Boolean,
    val svcHint: String,
    val name: String
)

data class ObdPidDiagStatus(
    val metric: MetricId,
    val reqHex: String,
    val ok: Boolean,
    val valueStr: String,
    val failCount: Int,
    val lastRawHex: String
)

sealed class ObdPairingEvent {
    data class Status(val status: ObdAdapterStatus) : ObdPairingEvent()
    data class Device(val device: ScannedObdDevice) : ObdPairingEvent()
    data object ScanStart : ObdPairingEvent()
    data class ScanDone(val count: Int) : ObdPairingEvent()
    data class PidDiag(val diag: ObdPidDiagStatus) : ObdPairingEvent()
}

object ObdPairingCodec {
    private fun sanitize(value: String, maxLen: Int): String =
        value.replace("|", " ")
            .replace("\r", " ")
            .replace("\n", " ")
            .trim()
            .take(maxLen)

    fun encodeScanStart(includeAll: Boolean): ByteArray =
        (if (includeAll) "SCAN|2" else "SCAN|1").toByteArray(Charsets.UTF_8)

    fun encodeScanStop(): ByteArray =
        "SCAN|0".toByteArray(Charsets.UTF_8)

    fun encodePair(
        mac: String,
        addrType: Int,
        name: String,
        pin: String = "",
        requireBond: Boolean = false
    ): ByteArray {
        val cleanMac = sanitize(mac, 17).uppercase(Locale.US)
        val cleanAddrType = if (addrType == 1) 1 else 0
        val cleanName = sanitize(name, 32)
        val cleanPin = sanitize(pin, 16)
        val bondFlag = if (requireBond) 1 else 0
        return "PAIR|$cleanMac|$cleanAddrType|$cleanName|$cleanPin|$bondFlag"
            .toByteArray(Charsets.UTF_8)
    }

    fun encodeUnpair(): ByteArray =
        "UNPAIR".toByteArray(Charsets.UTF_8)

    fun encodeReconnect(): ByteArray =
        "RECONNECT".toByteArray(Charsets.UTF_8)

    fun encodeStatus(): ByteArray =
        "STATUS".toByteArray(Charsets.UTF_8)

    fun encodeMonitor(enabled: Boolean): ByteArray =
        (if (enabled) "MON|1" else "MON|0").toByteArray(Charsets.UTF_8)

    fun parseEvent(raw: ByteArray): ObdPairingEvent? =
        parseEvent(raw.toString(Charsets.UTF_8))

    fun parseEvent(raw: String): ObdPairingEvent? {
        val trimmed = raw.trimEnd('\r', '\n', '\u0000')
        if (trimmed.isBlank()) return null
        val parts = trimmed.split('|')
        return when (parts.firstOrNull()) {
            "S" -> {
                if (parts.size < 10) return null
                ObdPairingEvent.Status(
                    ObdAdapterStatus(
                        state = ObdLinkState.fromWire(parts[1]),
                        mac = parts[2].trim(),
                        addrType = if (parts[3].trim() == "1") 1 else 0,
                        name = parts[4].trim(),
                        bonded = parts[5].trim() == "1",
                        elmVersion = parts[6].trim(),
                        voltage = parts[7].trim(),
                        protocol = parts[8].trim(),
                        lastError = parts[9].trim()
                    )
                )
            }
            "D" -> {
                if (parts.size < 7) return null
                val mac = parts[1].trim().uppercase(Locale.US)
                if (mac.isEmpty()) return null
                ObdPairingEvent.Device(
                    ScannedObdDevice(
                        mac = mac,
                        addrType = if (parts[2].trim() == "1") 1 else 0,
                        rssi = parts[3].trim().toIntOrNull() ?: -127,
                        likelyObd = parts[4].trim() == "1",
                        svcHint = parts[5].trim().ifEmpty { "NONE" },
                        name = parts[6].trim()
                    )
                )
            }
            "E" -> {
                if (parts.size < 2) return null
                when (parts[1].trim()) {
                    "SCAN_START" -> ObdPairingEvent.ScanStart
                    "SCAN_DONE" -> ObdPairingEvent.ScanDone(
                        count = parts.getOrNull(2)?.trim()?.toIntOrNull() ?: 0
                    )
                    else -> null
                }
            }
            "P" -> {
                if (parts.size < 7) return null
                val metric = parts[1].trim().toIntOrNull()?.let { MetricId.fromId(it) } ?: return null
                if (metric == MetricId.NONE) return null
                ObdPairingEvent.PidDiag(
                    ObdPidDiagStatus(
                        metric = metric,
                        reqHex = parts[2].trim(),
                        ok = (parts[3].trim() == "1"),
                        valueStr = parts[4].trim().ifEmpty { "--" },
                        failCount = parts[5].trim().toIntOrNull() ?: 0,
                        lastRawHex = parts[6].trim()
                    )
                )
            }
            else -> null
        }
    }
}

enum class ManeuverType(val id: Int, val label: String, val symbol: String) {
    NONE(0, "Ready", "•"),
    STRAIGHT(1, "Continue straight", "↑"),
    TURN_RIGHT(2, "Turn right", "↱"),
    TURN_LEFT(3, "Turn left", "↰"),
    SLIGHT_RIGHT(4, "Keep right", "↗"),
    SLIGHT_LEFT(5, "Keep left", "↖"),
    SHARP_RIGHT(6, "Sharp right", "↳"),
    SHARP_LEFT(7, "Sharp left", "↲"),
    UTURN_LEFT(8, "U-turn left", "↶"),
    UTURN_RIGHT(9, "U-turn right", "↷"),
    ROUNDABOUT(10, "Roundabout", "⟳"),
    MERGE(11, "Merge", "⤤"),
    DESTINATION(12, "Arrive at destination", "◎")
}

data class NavPacket(
    val active: Boolean,
    val maneuver: ManeuverType,
    val distance: String,
    val street: String,
    val eta: String
) {
    fun encodeString(): String {
        val cleanStreet = street.replace("|", " ").take(32)
        val cleanDist = distance.replace("|", " ").take(12)
        val cleanEta = eta.replace("|", " ").take(10)
        return "${if (active) 1 else 0}|${maneuver.id}|$cleanDist|$cleanStreet|$cleanEta"
    }

    fun encode(): ByteArray = encodeString().toByteArray(Charsets.UTF_8)
}

data class SimObdPacket(
    val active: Boolean,
    val rpm: Int = 0,
    val speedKmh: Int = 0,
    val gear: Int = 0,
    val engineTempC: Int = 0,
    val batteryVolts: Float = 0f,
    val throttlePct: Int = 0
) {
    fun encode(): ByteArray {
        val voltsStr = String.format(Locale.US, "%.1f", batteryVolts)
        return "${if (active) 1 else 0}|$rpm|$speedKmh|$gear|$engineTempC|$voltsStr|$throttlePct"
            .toByteArray(Charsets.UTF_8)
    }
}

object NavFormatter {
    private val etaFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.US)

    fun formatDistance(meters: Double): String {
        if (!meters.isFinite() || meters < 0.0) return "--"
        return when {
            meters < 100.0 -> {
                val rounded = ((meters / 5.0).roundToInt() * 5).coerceAtLeast(5)
                "$rounded m"
            }
            meters < 1000.0 -> {
                val rounded = ((meters / 10.0).roundToInt() * 10).coerceAtLeast(10)
                if (rounded >= 1000) "1.0 km" else "$rounded m"
            }
            else -> String.format(Locale.US, "%.1f km", meters / 1000.0)
        }
    }

    fun formatDuration(seconds: Double): String {
        if (!seconds.isFinite() || seconds < 0.0) return "--"
        val totalMin = (seconds / 60.0).roundToInt().coerceAtLeast(1)
        val hrs = totalMin / 60
        val mins = totalMin % 60
        return if (hrs > 0) "${hrs}h ${mins}m" else "${mins} min"
    }

    fun formatEta(remainingSeconds: Double): String {
        if (!remainingSeconds.isFinite() || remainingSeconds < 0.0) return "--:--"
        val arrival = LocalTime.now().plusSeconds(remainingSeconds.toLong().coerceAtLeast(0L))
        return arrival.format(etaFormatter)
    }
}
