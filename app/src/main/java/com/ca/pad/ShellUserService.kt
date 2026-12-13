package com.ca.pad

import android.os.RemoteException
import android.view.KeyEvent

class ShellUserService : IControllerUserService.Stub() {
    override fun tapKey(keyCode: Int) {
        require(KeyEvent.isGamepadButton(keyCode) || keyCode in KeyEvent.KEYCODE_DPAD_UP..KeyEvent.KEYCODE_DPAD_RIGHT) {
            "Tecla de destino não permitida: $keyCode"
        }
        val process = Runtime.getRuntime().exec(
            arrayOf("/system/bin/input", "keyevent", keyCode.toString())
        )
        val exitCode = process.waitFor()
        if (exitCode != 0) {
            val error = process.errorStream.bufferedReader().use { it.readText() }
            throw RemoteException(error.ifBlank { "O Android recusou a tecla remapeada." })
        }
    }

    override fun destroy() {
        System.exit(0)
    }
}
