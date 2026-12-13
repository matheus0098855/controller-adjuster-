package com.ca.pad

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent

/** Global: converte botão do controle em toque na tela. O Android não permite injetar teclas por aqui. */
class RemapService : AccessibilityService() {
    override fun onServiceConnected() = Cfg.init(this)
    override fun onAccessibilityEvent(e: AccessibilityEvent?) {}
    override fun onInterrupt() {}
    override fun onKeyEvent(e: KeyEvent): Boolean {
        if (Cfg.foreground || !KeyEvent.isGamepadButton(e.keyCode)) return false
        val point = Cfg.taps.get(e.keyCode) ?: return false
        if (e.action == KeyEvent.ACTION_DOWN && e.repeatCount == 0) {
            val m = resources.displayMetrics
            val path = Path().apply { moveTo(m.widthPixels * point.first / 100f, m.heightPixels * point.second / 100f) }
            dispatchGesture(GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(path, 0, 30)).build(), null, null)
        }
        return true
    }
}
