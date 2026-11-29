package com.antbms.floatmonitor.ble

import android.annotation.SuppressLint
import android.bluetooth.*
import android.bluetooth.le.*
import android.content.Context
import android.os.Build
import com.antbms.floatmonitor.model.BmsData
import com.antbms.floatmonitor.model.BmsDeviceItem
import com.antbms.floatmonitor.model.ConnectionState
import com.antbms.floatmonitor.protocol.AntBmsProtocol
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.ByteArrayOutputStream

@SuppressLint("MissingPermission")
class AntBmsBleManager(private val context: Context) {

    private val bluetoothManager =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
    private val adapter: BluetoothAdapter? = bluetoothManager.adapter
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _connectionState = MutableStateFlow(ConnectionState.DISCONNECTED)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _scannedDevices = MutableStateFlow<List<BmsDeviceItem>>(emptyList())
    val scannedDevices: StateFlow<List<BmsDeviceItem>> = _scannedDevices.asStateFlow()

    private val _bmsData = MutableStateFlow(BmsData())
    val bmsData: StateFlow<BmsData> = _bmsData.asStateFlow()

    private var gatt: BluetoothGatt? = null
    private var ffe1Char: BluetoothGattCharacteristic? = null
    private var pollJob: Job? = null
    private var scanJob: Job? = null
    private var useLegacyProtocol = false

    private val rxBuffer = ByteArrayOutputStream()

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device ?: return
            val name = result.scanRecord?.deviceName ?: device.name ?: "未知设备"
            val item = BmsDeviceItem(name, device.address, result.rssi)
            val current = _scannedDevices.value.toMutableList()
            val idx = current.indexOfFirst { it.address == item.address }
            if (idx >= 0) current[idx] = item else current.add(item)
            current.sortWith(
                compareByDescending<BmsDeviceItem> {
                    it.name.contains("ANT", ignoreCase = true)
                }.thenByDescending { it.rssi }
            )
            _scannedDevices.value = current
        }
    }

    fun startScan() {
        val scanner = adapter?.bluetoothLeScanner ?: return
        _scannedDevices.value = emptyList()
        _connectionState.value = ConnectionState.SCANNING
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()
        scanner.startScan(null, settings, scanCallback)
        scanJob?.cancel()
        scanJob = scope.launch {
            delay(10_000)
            stopScan()
        }
    }

    fun stopScan() {
        scanJob?.cancel()
        runCatching { adapter?.bluetoothLeScanner?.stopScan(scanCallback) }
        if (_connectionState.value == ConnectionState.SCANNING) {
            _connectionState.value = ConnectionState.DISCONNECTED
        }
    }

    fun connect(address: String) {
        stopScan()
        disconnect()
        val device = adapter?.getRemoteDevice(address) ?: return
        _connectionState.value = ConnectionState.CONNECTING
        gatt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            device.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
        } else {
            device.connectGatt(context, false, gattCallback)
        }
    }

    fun disconnect() {
        pollJob?.cancel()
        pollJob = null
        ffe1Char = null
        rxBuffer.reset()
        runCatching {
            gatt?.disconnect()
            gatt?.close()
        }
        gatt = null
        if (_connectionState.value != ConnectionState.DEMO) {
            _connectionState.value = ConnectionState.DISCONNECTED
        }
    }

    fun publishDemoData(data: BmsData) {
        _connectionState.value = ConnectionState.DEMO
        _bmsData.value = data
    }

    fun stopDemoData() {
        if (_connectionState.value == ConnectionState.DEMO) {
            _connectionState.value = ConnectionState.DISCONNECTED
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                gatt.requestMtu(247)
                gatt.discoverServices()
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                pollJob?.cancel()
                _connectionState.value = ConnectionState.DISCONNECTED
            }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) return
            val service = gatt.getService(AntBmsProtocol.SERVICE_UUID) ?: return
            val ch = service.getCharacteristic(AntBmsProtocol.CHAR_FFE1_UUID) ?: return
            ffe1Char = ch

            gatt.setCharacteristicNotification(ch, true)
            val cccd = ch.getDescriptor(AntBmsProtocol.CCCD_UUID)
            if (cccd != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    gatt.writeDescriptor(cccd, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
                } else {
                    @Suppress("DEPRECATION")
                    cccd.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                    @Suppress("DEPRECATION")
                    gatt.writeDescriptor(cccd)
                }
            }
            _connectionState.value = ConnectionState.CONNECTED
            startPolling()
        }

        @Deprecated("Deprecated in API 33")
        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic
        ) {
            @Suppress("DEPRECATION")
            handleIncomingBytes(characteristic.value ?: return)
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            handleIncomingBytes(value)
        }
    }

    private fun startPolling() {
        pollJob?.cancel()
        pollJob = scope.launch {
            var missCount = 0
            while (isActive && _connectionState.value == ConnectionState.CONNECTED) {
                val cmd = if (useLegacyProtocol) {
                    AntBmsProtocol.CMD_REQUEST_STATUS_LEGACY
                } else {
                    AntBmsProtocol.CMD_REQUEST_STATUS_NEW
                }
                writeCommand(cmd)
                delay(1000)
                missCount++
                if (missCount >= 4 && _bmsData.value.totalVoltage == 0f) {
                    useLegacyProtocol = !useLegacyProtocol
                    missCount = 0
                }
            }
        }
    }

    private fun writeCommand(bytes: ByteArray) {
        val g = gatt ?: return
        val ch = ffe1Char ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            g.writeCharacteristic(ch, bytes, BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE)
        } else {
            @Suppress("DEPRECATION")
            ch.value = bytes
            ch.writeType = BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
            @Suppress("DEPRECATION")
            g.writeCharacteristic(ch)
        }
    }

    @Synchronized
    private fun handleIncomingBytes(chunk: ByteArray) {
        rxBuffer.write(chunk)
        val bytes = rxBuffer.toByteArray()

        val idx7e = findHeader(bytes, 0x7E, 0xA1)
        if (idx7e >= 0 && bytes.size - idx7e >= 10) {
            val slice = bytes.copyOfRange(idx7e, bytes.size)
            if (slice.size >= 40 &&
                (slice[slice.size - 2].toInt() and 0xFF) == 0xAA &&
                (slice[slice.size - 1].toInt() and 0xFF) == 0x55
            ) {
                AntBmsProtocol.parseNew7EA1(slice)?.let { parsed ->
                    _bmsData.value = parsed
                    rxBuffer.reset()
                    return
                }
            }
        }

        val idxLegacy = findHeader4(bytes, 0xAA, 0x55, 0xAA, 0xFF)
        if (idxLegacy >= 0 && bytes.size - idxLegacy >= 140) {
            val slice = bytes.copyOfRange(idxLegacy, idxLegacy + 140)
            AntBmsProtocol.parseLegacy140(slice)?.let { parsed ->
                _bmsData.value = parsed
                rxBuffer.reset()
                return
            }
        }

        if (rxBuffer.size() > 512) {
            rxBuffer.reset()
        }
    }

    private fun findHeader(buf: ByteArray, b0: Int, b1: Int): Int {
        for (i in 0 until buf.size - 1) {
            if ((buf[i].toInt() and 0xFF) == b0 && (buf[i + 1].toInt() and 0xFF) == b1) return i
        }
        return -1
    }

    private fun findHeader4(buf: ByteArray, b0: Int, b1: Int, b2: Int, b3: Int): Int {
        for (i in 0 until buf.size - 3) {
            if ((buf[i].toInt() and 0xFF) == b0 &&
                (buf[i + 1].toInt() and 0xFF) == b1 &&
                (buf[i + 2].toInt() and 0xFF) == b2 &&
                (buf[i + 3].toInt() and 0xFF) == b3
            ) return i
        }
        return -1
    }
}
