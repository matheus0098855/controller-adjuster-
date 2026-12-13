package com.ca.pad

import android.os.IBinder
import android.os.SystemClock
import android.view.InputDevice
import android.view.InputEvent
import android.view.KeyEvent
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.concurrent.thread
import kotlin.math.hypot
import kotlin.system.exitProcess

/** Bits: 1 cima, 2 esquerda, 4 baixo, 8 direita. Zona morta radial e 8 direções. */
fun dirs(x: Float, y: Float, dz: Float, sens: Float, prev: Int): Int {
    val m = hypot(x, y)
    if (m * sens < if (prev != 0) dz * .85f else dz) return 0
    val t = m * .38f
    return (if (y < -t) 1 else 0) or (if (x < -t) 2 else 0) or (if (y > t) 4 else 0) or (if (x > t) 8 else 0)
}

private class Pad(val path: String, val name: String, val min: FloatArray, val max: FloatArray)

/** Roda como usuário shell (Shizuku): lê /dev/input e injeta teclas no Android. */
class WasdService : IWasd.Stub() {
    @Volatile private var generation = 0
    @Volatile private var state = "Parado"
    private val held = HashMap<Int, Long>() // tecla -> downTime
    private val binder = Class.forName("android.os.ServiceManager")
        .getMethod("getService", String::class.java).invoke(null, "input") as IBinder
    private val manager = Class.forName("android.hardware.input.IInputManager\$Stub")
        .getMethod("asInterface", IBinder::class.java).invoke(null, binder)
    private val inject = Class.forName("android.hardware.input.IInputManager")
        .getMethod("injectInputEvent", InputEvent::class.java, Int::class.javaPrimitiveType)

    private fun send(code: Int, action: Int, down: Long) {
        val e = KeyEvent(down, SystemClock.uptimeMillis(), action, code, 0, 0, -1, 0, 0, InputDevice.SOURCE_KEYBOARD)
        check(inject.invoke(manager, e, 0) as Boolean) { "Android recusou a injeção" }
    }

    @Synchronized private fun apply(gen: Int, want: Set<Int>) {
        if (gen != generation) return
        for (k in held.keys.toList()) if (k !in want) send(k, KeyEvent.ACTION_UP, held.remove(k)!!)
        for (k in want) if (k !in held) {
            val now = SystemClock.uptimeMillis()
            send(k, KeyEvent.ACTION_DOWN, now)
            held[k] = now
        }
    }

    private fun find(): Pad? {
        val p = ProcessBuilder("getevent", "-p").redirectErrorStream(true).start()
        val text = p.inputStream.bufferedReader().readText()
        p.waitFor()
        val axis = Regex("""\b(0000|0001)\s+: value -?\d+, min (-?\d+), max (-?\d+)""")
        for (block in text.split("add device").drop(1)) {
            if (!Regex("""\b(0120|0130)\b""").containsMatchIn(block.substringBefore("ABS"))) continue
            val found = axis.findAll(block).associate { it.groupValues[1].toInt() to it }
            val x = found[0] ?: continue
            val y = found[1] ?: continue
            val path = Regex("""/dev/input/event\d+""").find(block)?.value ?: continue
            return Pad(path, Regex("name:\\s+\"(.*)\"").find(block)?.groupValues?.get(1) ?: path,
                floatArrayOf(x.groupValues[2].toFloat(), y.groupValues[2].toFloat()),
                floatArrayOf(x.groupValues[3].toFloat(), y.groupValues[3].toFloat()))
        }
        return null
    }

    override fun start(dz: Float, sens: Float, keys: IntArray): String {
        stop()
        val gen = generation
        state = "Procurando controle…"
        thread {
            while (gen == generation) {
                try {
                    val pad = find()
                    if (pad == null) { state = "Procurando controle…"; Thread.sleep(1000); continue }
                    FileInputStream(pad.path).use { input ->
                        state = "Ativo: ${pad.name}"
                        val size = if (android.os.Process.is64Bit()) 24 else 16
                        val bytes = ByteArray(size * 64)
                        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.nativeOrder())
                        val v = FloatArray(2)
                        var mask = 0
                        while (gen == generation) {
                            val n = input.read(bytes)
                            if (n < 0) break
                            var o = size - 8
                            while (o < n) {
                                val type = buf.getShort(o).toInt()
                                val code = buf.getShort(o + 2).toInt()
                                if (type == 3 && code in 0..1) {
                                    val half = (pad.max[code] - pad.min[code]) / 2
                                    v[code] = (buf.getInt(o + 4) - pad.min[code] - half) / half
                                } else if (type == 0) {
                                    val next = dirs(v[0], v[1], dz, sens, mask)
                                    if (next != mask) {
                                        mask = next
                                        apply(gen, (0..3).filter { mask and (1 shl it) != 0 }.map { keys[it] }.toSet())
                                    }
                                }
                                o += size
                            }
                        }
                    }
                } catch (e: Exception) {
                    if (gen == generation) state = "Sem controle ou erro: ${e.cause?.message ?: e.message}"
                }
                runCatching { apply(gen, emptySet()) } // desconectou: solta tudo
                Thread.sleep(500)
            }
        }
        return state
    }

    @Synchronized override fun stop() {
        runCatching { apply(generation, emptySet()) }
        generation++
        state = "Parado"
    }
    override fun status() = state
    override fun destroy() { stop(); exitProcess(0) }
}
