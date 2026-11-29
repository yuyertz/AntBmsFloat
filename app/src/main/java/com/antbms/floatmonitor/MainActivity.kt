package com.antbms.floatmonitor

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import com.antbms.floatmonitor.model.ConnectionState
import com.antbms.floatmonitor.service.BmsRepository
import com.antbms.floatmonitor.service.FloatingMonitorService
import com.antbms.floatmonitor.ui.MainScreen
import com.antbms.floatmonitor.ui.theme.AppleBmsTheme

class MainActivity : ComponentActivity() {

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestRuntimePermissions()

        val bleManager = BmsRepository.getBleManager(this)

        setContent {
            AppleBmsTheme {
                val bmsData by bleManager.bmsData.collectAsState()
                val connectionState by bleManager.connectionState.collectAsState()
                val scannedDevices by bleManager.scannedDevices.collectAsState()
                val isFloatingVisible by BmsRepository.isFloatingVisible.collectAsState()
                val floatStyle by BmsRepository.floatStyle.collectAsState()
                val isDarkFloat by BmsRepository.isDarkFloat.collectAsState()
                val glassBlur by BmsRepository.glassBlurIntensity.collectAsState()
                var hasOverlay by remember { mutableStateOf(Settings.canDrawOverlays(this)) }

                LaunchedEffect(isFloatingVisible) {
                    hasOverlay = Settings.canDrawOverlays(this@MainActivity)
                }

                MainScreen(
                    bmsData = bmsData,
                    connectionState = connectionState,
                    scannedDevices = scannedDevices,
                    isFloatingVisible = isFloatingVisible,
                    floatStyle = floatStyle,
                    isDarkFloat = isDarkFloat,
                    glassBlurIntensity = glassBlur,
                    hasOverlayPermission = hasOverlay,
                    onRequestOverlayPermission = { openOverlaySettings() },
                    onToggleFloating = {
                        hasOverlay = Settings.canDrawOverlays(this)
                        if (!hasOverlay) {
                            openOverlaySettings()
                        } else if (isFloatingVisible) {
                            FloatingMonitorService.stop(this)
                        } else {
                            FloatingMonitorService.start(this)
                        }
                    },
                    onToggleFloatStyle = { BmsRepository.toggleFloatStyle() },
                    onToggleFloatTheme = { BmsRepository.setDarkFloat(it) },
                    onChangeGlassBlur = { BmsRepository.setGlassBlurIntensity(it) },
                    onStartScan = {
                        requestRuntimePermissions()
                        bleManager.startScan()
                    },
                    onConnectDevice = { addr -> bleManager.connect(addr) },
                    onDisconnect = {
                        BmsRepository.stopDemoMode(this)
                        bleManager.disconnect()
                    },
                    onToggleDemo = {
                        if (connectionState == ConnectionState.DEMO) {
                            BmsRepository.stopDemoMode(this)
                        } else {
                            BmsRepository.startDemoMode(this)
                        }
                    }
                )
            }
        }
    }

    private fun openOverlaySettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName")
        )
        startActivity(intent)
    }

    private fun requestRuntimePermissions() {
        val perms = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            perms.add(Manifest.permission.BLUETOOTH_SCAN)
            perms.add(Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            perms.add(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        permissionLauncher.launch(perms.toTypedArray())
    }
}
