package com.antbms.floatmonitor.service

import android.content.Context
import com.antbms.floatmonitor.ble.AntBmsBleManager
import com.antbms.floatmonitor.model.BmsSimulator
import com.antbms.floatmonitor.model.FloatStyle
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object BmsRepository {
    private var bleManager: AntBmsBleManager? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var demoJob: Job? = null
    private val simulator = BmsSimulator()

    private val _isFloatingVisible = MutableStateFlow(false)
    val isFloatingVisible: StateFlow<Boolean> = _isFloatingVisible.asStateFlow()

    private val _floatStyle = MutableStateFlow(FloatStyle.PILL)
    val floatStyle: StateFlow<FloatStyle> = _floatStyle.asStateFlow()

    private val _isDarkFloat = MutableStateFlow(true)
    val isDarkFloat: StateFlow<Boolean> = _isDarkFloat.asStateFlow()

    private val _glassBlurIntensity = MutableStateFlow(16f)
    val glassBlurIntensity: StateFlow<Float> = _glassBlurIntensity.asStateFlow()

    fun getBleManager(context: Context): AntBmsBleManager {
        if (bleManager == null) {
            bleManager = AntBmsBleManager(context.applicationContext)
        }
        return bleManager!!
    }

    fun setFloatingVisible(visible: Boolean) {
        _isFloatingVisible.value = visible
    }

    fun toggleFloatStyle() {
        _floatStyle.value = if (_floatStyle.value == FloatStyle.PILL) FloatStyle.CARD else FloatStyle.PILL
    }

    fun setFloatStyle(style: FloatStyle) {
        _floatStyle.value = style
    }

    fun setDarkFloat(dark: Boolean) {
        _isDarkFloat.value = dark
    }

    fun setGlassBlurIntensity(blurDp: Float) {
        _glassBlurIntensity.value = blurDp.coerceIn(4f, 32f)
    }

    fun startDemoMode(context: Context) {
        val mgr = getBleManager(context)
        mgr.disconnect()
        demoJob?.cancel()
        demoJob = scope.launch {
            while (isActive) {
                mgr.publishDemoData(simulator.nextSample())
                delay(1000)
            }
        }
    }

    fun stopDemoMode(context: Context) {
        demoJob?.cancel()
        demoJob = null
        getBleManager(context).stopDemoData()
    }
}
