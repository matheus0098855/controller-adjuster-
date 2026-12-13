package com.ca.pad

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.hardware.input.InputManager
import android.hardware.usb.UsbManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.*
import android.widget.*
import rikka.shizuku.Shizuku

class MainActivity : Activity(), InputManager.InputDeviceListener {
    private lateinit var pad: PadView
    private lateinit var status: TextView
    private lateinit var shizukuStatus: TextView
    private lateinit var log: TextView
    private lateinit var profile: Button
    private lateinit var input: InputManager
    private val held = HashMap<Int, Int>() // botão físico -> saída
    private var last = 0
    private var samples = 0L
    private var total = 0L
    private val shizukuPermissionListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (requestCode == SHIZUKU_REQUEST_CODE) {
            Toast.makeText(
                this,
                if (grantResult == PackageManager.PERMISSION_GRANTED) "Shizuku autorizado" else "Permissão do Shizuku negada",
                Toast.LENGTH_SHORT
            ).show()
            refreshShizuku()
        }
    }

    companion object {
        private const val SHIZUKU_REQUEST_CODE = 7201
    }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        Cfg.init(this)
        input = getSystemService(InputManager::class.java)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(32, 64, 32, 64) }
        fun text(size: Float, color: Int) = TextView(this).also { it.textSize = size; it.setTextColor(color); root.addView(it) }
        fun button(t: String, f: () -> Unit) = Button(this).also {
            it.text = t; it.isFocusable = false; it.setOnClickListener { f() }; root.addView(it)
        }
        text(24f, Color.rgb(0, 220, 240)).text = "Controller Adjuster"
        status = text(15f, Color.WHITE)
        shizukuStatus = text(14f, Color.LTGRAY)
        button("Configurar Shizuku (teclas globais)") { configureShizuku() }
        profile = button("") { profiles() }
        pad = PadView(this) { edit(it) }
        root.addView(pad)
        log = text(14f, Color.LTGRAY)
        log.text = "Teste: pressione botões ou mova os analógicos. Toque num botão do desenho para remapear."
        button("Remapear botões (inclui o último pressionado)") { listButtons() }
        button("Analógico esquerdo") { stickMenu(0) }
        button("Analógico direito") { stickMenu(1) }
        button("Ativar toque global (Acessibilidade)") { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        button("Restaurar este perfil") { confirm("Restaurar os padrões de ${Cfg.name}?") { Cfg.reset(); refresh() } }
        setContentView(ScrollView(this).apply { setBackgroundColor(Color.rgb(10, 14, 20)); addView(root) })
        if (Build.VERSION.SDK_INT >= 30) window.decorView.post {
            window.decorView.requestUnbufferedDispatch(InputDevice.SOURCE_CLASS_JOYSTICK)
        }
        refresh()
        Shizuku.addRequestPermissionResultListener(shizukuPermissionListener)
    }
    override fun onResume() {
        super.onResume(); Cfg.foreground = true
        input.registerInputDeviceListener(this, Handler(Looper.getMainLooper())); refresh()
    }
    override fun onPause() {
        super.onPause(); Cfg.foreground = false
        input.unregisterInputDeviceListener(this); release()
    }
    override fun onDestroy() {
        Shizuku.removeRequestPermissionResultListener(shizukuPermissionListener)
        super.onDestroy()
    }
    override fun onInputDeviceAdded(id: Int) = refresh()
    override fun onInputDeviceChanged(id: Int) = refresh()
    override fun onInputDeviceRemoved(id: Int) { release(); refresh() }

    private fun release() { held.clear(); pad.raw.fill(0f); pad.out.fill(0f); pad.pressed = emptyList(); pad.invalidate() }

    private fun refresh() {
        val list = InputDevice.getDeviceIds().toList().mapNotNull { InputDevice.getDevice(it) }.filter {
            !it.isVirtual && (it.supportsSource(InputDevice.SOURCE_GAMEPAD) || it.supportsSource(InputDevice.SOURCE_JOYSTICK))
        }
        val usb = getSystemService(UsbManager::class.java)?.deviceList?.values.orEmpty()
        status.text = if (list.isEmpty()) "● Nenhum controle conectado" else list.joinToString("\n") { d ->
            val type = when (d.vendorId) { 0x045E -> "Xbox"; 0x054C -> "PlayStation"; 0x057E -> "Nintendo"; else -> "Genérico" }
            val link = if (usb.any { it.vendorId == d.vendorId && it.productId == d.productId }) "USB" else "Bluetooth (provável)"
            "● Conectado: ${d.name} · $type · $link"
        }
        profile.text = "Perfil: ${Cfg.name}"
        refreshShizuku()
    }

    private fun configureShizuku() {
        if (!Shizuku.pingBinder()) {
            Toast.makeText(this, "Instale e inicie o Shizuku; abrindo a página oficial", Toast.LENGTH_LONG).show()
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/download/")))
            return
        }
        if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "Shizuku autorizado para remapear botões globalmente", Toast.LENGTH_LONG).show()
        } else {
            Shizuku.requestPermission(SHIZUKU_REQUEST_CODE)
        }
        refreshShizuku()
    }

    private fun refreshShizuku() {
        if (!::shizukuStatus.isInitialized) return
        shizukuStatus.text = when {
            !Shizuku.pingBinder() -> "Shizuku: não iniciado (toques globais ainda podem usar Acessibilidade)"
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED -> {
                if (Shizuku.getVersion() < 10) {
                    "Shizuku: atualize para a versão 10 ou mais recente"
                } else {
                    ShizukuShellClient.bind(this)
                    if (ShizukuShellClient.isConnected()) {
                        "Shizuku: autorizado · remapeamento global envia um toque de tecla"
                    } else {
                        "Shizuku: autorizado · iniciando serviço de remapeamento"
                    }
                }
            }
            else -> "Shizuku: conectado · toque em Configurar para autorizar"
        }
    }

    private fun press(code: Int, down: Boolean, time: Long) {
        if (down == held.containsKey(code)) return
        if (down) {
            last = code
            val out = if (Cfg.taps.get(code) != null) -1 else Cfg.map.get(code, code)
            held[code] = out
            val ms = SystemClock.uptimeMillis() - time
            samples++; total += ms
            val result = if (Cfg.taps.get(code) != null) "TOQUE na tela (global)" else Cfg.label(out)
            log.text = "${Cfg.label(code)} → $result\nEntrega Android→app: $ms ms (média ${"%.1f".format(total.toDouble() / samples)} ms)"
        } else held.remove(code)
        pad.pressed = held.values
        pad.invalidate()
    }

    override fun dispatchKeyEvent(e: KeyEvent): Boolean {
        val gamepad = KeyEvent.isGamepadButton(e.keyCode) || e.isFromSource(InputDevice.SOURCE_GAMEPAD)
        if (!gamepad || e.keyCode == KeyEvent.KEYCODE_VOLUME_UP || e.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN)
            return super.dispatchKeyEvent(e)
        press(e.keyCode, e.action == KeyEvent.ACTION_DOWN, e.eventTime)
        return true
    }

    override fun dispatchGenericMotionEvent(e: MotionEvent): Boolean {
        if (!e.isFromSource(InputDevice.SOURCE_JOYSTICK) || e.action != MotionEvent.ACTION_MOVE)
            return super.dispatchGenericMotionEvent(e)
        fun a(axis: Int) = e.getAxisValue(axis)
        val hasZ = e.device?.getMotionRange(MotionEvent.AXIS_Z) != null &&
                   e.device?.getMotionRange(MotionEvent.AXIS_RZ) != null
        val v = floatArrayOf(a(MotionEvent.AXIS_X), a(MotionEvent.AXIS_Y),
            a(if (hasZ) MotionEvent.AXIS_Z else MotionEvent.AXIS_RX),
            a(if (hasZ) MotionEvent.AXIS_RZ else MotionEvent.AXIS_RY))
        v.copyInto(pad.raw)
        for (i in 0..1) {
            val src = if (Cfg.swap) 1 - i else i
            val (x, y) = Cfg.process(i, v[src * 2], v[src * 2 + 1])
            pad.out[i * 2] = x; pad.out[i * 2 + 1] = y
        }
        val t = e.eventTime
        press(KeyEvent.KEYCODE_BUTTON_L2, maxOf(a(MotionEvent.AXIS_LTRIGGER), a(MotionEvent.AXIS_BRAKE)) > .3f, t)
        press(KeyEvent.KEYCODE_BUTTON_R2, maxOf(a(MotionEvent.AXIS_RTRIGGER), a(MotionEvent.AXIS_GAS)) > .3f, t)
        press(KeyEvent.KEYCODE_DPAD_LEFT, a(MotionEvent.AXIS_HAT_X) < -.5f, t)
        press(KeyEvent.KEYCODE_DPAD_RIGHT, a(MotionEvent.AXIS_HAT_X) > .5f, t)
        press(KeyEvent.KEYCODE_DPAD_UP, a(MotionEvent.AXIS_HAT_Y) < -.5f, t)
        press(KeyEvent.KEYCODE_DPAD_DOWN, a(MotionEvent.AXIS_HAT_Y) > .5f, t)
        pad.invalidate()
        return true
    }

    private val codes = (KeyEvent.KEYCODE_BUTTON_A..KeyEvent.KEYCODE_BUTTON_MODE).toList() +
        (KeyEvent.KEYCODE_DPAD_UP..KeyEvent.KEYCODE_DPAD_RIGHT).toList()

    private fun menu(title: String, items: List<String>, f: (Int) -> Unit) {
        AlertDialog.Builder(this).setTitle(title).setItems(items.toTypedArray()) { _, i -> f(i) }.show()
    }
    private fun confirm(msg: String, f: () -> Unit) {
        AlertDialog.Builder(this).setMessage(msg).setPositiveButton("Sim") { _, _ -> f() }.setNegativeButton("Não", null).show()
    }
    private fun listButtons() {
        val all = (listOf(last) + codes).filter { it != 0 }.distinct()
        menu("Botão físico", all.map { c ->
            Cfg.label(c) + if (Cfg.taps.get(c) != null) " → TOQUE" else " → " + Cfg.label(Cfg.map.get(c, c))
        }) { edit(all[it]) }
    }
    private fun edit(code: Int) {
        val targets = codes + -1
        menu("${Cfg.label(code)} vira…", listOf("Restaurar original", "Toque na tela (global)") + targets.map { Cfg.label(it) }) {
            when (it) {
                0 -> { Cfg.clear("k$code"); Cfg.clear("t$code") }
                1 -> tapDialog(code)
                else -> { Cfg.clear("t$code"); Cfg.put("k$code", targets[it - 2]) }
            }
            release()
        }
    }
    private fun slider(box: LinearLayout, name: String, from: Int, to: Int, value: Int, save: (Int) -> Unit) {
        val t = TextView(this).apply { text = "$name: $value%" }
        val s = SeekBar(this).apply { min = from; max = to; progress = value }
        s.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(b: SeekBar, v: Int, user: Boolean) { t.text = "$name: $v%"; if (user) save(v) }
            override fun onStartTrackingTouch(b: SeekBar) {}
            override fun onStopTrackingTouch(b: SeekBar) {}
        })
        box.addView(t); box.addView(s)
    }
    private fun box() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(48, 24, 48, 24) }

    private fun tapDialog(code: Int) {
        val b = box()
        var x = Cfg.taps.get(code)?.first ?: 50
        var y = Cfg.taps.get(code)?.second ?: 50
        slider(b, "Posição horizontal", 0, 100, x) { x = it }
        slider(b, "Posição vertical", 0, 100, y) { y = it }
        AlertDialog.Builder(this).setTitle("Ponto do toque").setView(b)
            .setPositiveButton("Salvar") { _, _ -> Cfg.clear("k$code"); Cfg.put("t$code", x * 1000 + y) }.show()
    }
    private fun stickMenu(i: Int) {
        val b = box()
        fun check(t: String, k: String) = CheckBox(this).also {
            it.text = t; it.isChecked = Cfg.int(k, 0) == 1
            it.setOnCheckedChangeListener { _, on -> Cfg.put(k, if (on) 1 else 0) }
            b.addView(it)
        }
        slider(b, "Zona morta", 0, 50, Cfg.int("s${i}dz", 10)) { Cfg.put("s${i}dz", it) }
        slider(b, "Sensibilidade X", 10, 300, Cfg.int("s${i}sx", 100)) { Cfg.put("s${i}sx", it) }
        slider(b, "Sensibilidade Y", 10, 300, Cfg.int("s${i}sy", 100)) { Cfg.put("s${i}sy", it) }
        slider(b, "Curva (menor = resposta mais rápida)", 50, 300, Cfg.int("s${i}cv", 100)) { Cfg.put("s${i}cv", it) }
        check("Inverter X", "s${i}ix")
        check("Inverter Y", "s${i}iy")
        check("Trocar analógico esquerdo ↔ direito", "swap")
        AlertDialog.Builder(this).setTitle(if (i == 0) "Analógico esquerdo" else "Analógico direito")
            .setView(ScrollView(this).apply { addView(b) }).setPositiveButton("OK", null).show()
    }
    private fun profiles() {
        val all = Cfg.profiles()
        menu("Perfis", all + "+ Novo perfil") {
            if (it < all.size) { Cfg.select(all[it]); release(); refresh() } else {
                val name = EditText(this)
                AlertDialog.Builder(this).setTitle("Nome do perfil").setView(name).setPositiveButton("Criar") { _, _ ->
                    val n = name.text.toString().replace("|", "").trim()
                    if (n.isNotEmpty()) { Cfg.select(n); release(); refresh() }
                }.show()
            }
        }
    }
}
