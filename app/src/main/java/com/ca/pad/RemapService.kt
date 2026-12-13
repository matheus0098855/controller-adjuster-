package com.ca.pad

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.hardware.input.InputDevice
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import android.util.Log
import android.widget.Toast
import rikka.shizuku.Shizuku
import java.io.IOException
import java.util.concurrent.Executors

/** Applies configured button-to-touch and Shizuku-backed button-to-key actions outside this app. */
class RemapService : AccessibilityService() {
    private val shellExecutor = Executors.newSingleThreadExecutor()

    override fun onServiceConnected() = Cfg.init(this)
    override fun onAccessibilityEvent(e: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    override fun onKeyEvent(e: KeyEvent): Boolean {
        val controllerEvent = e.deviceId >= 0 &&
            (KeyEvent.isGamepadButton(e.keyCode) ||
                e.isFromSource(InputDevice.SOURCE_GAMEPAD) ||
                e.isFromSource(InputDevice.SOURCE_JOYSTICK))
        if (Cfg.foreground || !controllerEvent) return false

        val point = Cfg.taps.get(e.keyCode)
        val mappedKey = Cfg.map.get(e.keyCode, e.keyCode)
        if (point == null && (mappedKey == e.keyCode || !hasShizukuPermission())) return false

        if (e.action == KeyEvent.ACTION_DOWN && e.repeatCount == 0) {
            if (point != null) {
                val m = resources.displayMetrics
                val path = Path().apply { moveTo(m.widthPixels * point.first / 100f, m.heightPixels * point.second / 100f) }
                dispatchGesture(
                    GestureDescription.Builder()
                        .addStroke(GestureDescription.StrokeDescription(path, 0, 45))
                        .build(),
                    null,
                    null
                )
            } else {
                injectKeyTap(mappedKey)
            }
        }
        return true
    }

    private fun injectKeyTap(keyCode: Int) {
        shellExecutor.execute {
            try {
                check(Shizuku.pingBinder()) { "Inicie o Shizuku para remapear teclas em outros apps." }
                check(Shizuku.checkSelfPermission() == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                    "Autorize o Controller Adjuster no Shizuku."
                }
                val process = Shizuku.newProcess(arrayOf("input", "keyevent", keyCode.toString()), null, null)
                val error = process.errorStream.bufferedReader().use { it.readText() }
                val exitCode = process.waitFor()
                check(exitCode == 0) { error.ifBlank { "O Android recusou a tecla remapeada." } }
            } catch (e: IOException) {
                reportInjectionFailure(e)
            } catch (e: InterruptedException) {
                Thread.currentThread().interrupt()
                reportInjectionFailure(e)
            } catch (e: RuntimeException) {
                reportInjectionFailure(e)
            }
        }
    }

    private fun hasShizukuPermission(): Boolean =
        Shizuku.pingBinder() &&
            Shizuku.checkSelfPermission() == android.content.pm.PackageManager.PERMISSION_GRANTED

    private fun reportInjectionFailure(error: Exception) {
        Log.e("ControllerAdjuster", "Falha ao enviar tecla remapeada via Shizuku", error)
        Handler(Looper.getMainLooper()).post {
            Toast.makeText(this, error.message ?: "Falha ao enviar a tecla via Shizuku", Toast.LENGTH_LONG).show()
        }
    }

    override fun onDestroy() {
        shellExecutor.shutdownNow()
        super.onDestroy()
    }
}
