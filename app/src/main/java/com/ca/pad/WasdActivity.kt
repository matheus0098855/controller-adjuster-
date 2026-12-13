package com.ca.pad

import android.app.Activity
import android.app.AlertDialog
import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.graphics.*
import android.os.*
import android.view.*
import android.widget.*
import rikka.shizuku.Shizuku

class WasdView(c: Context) : View(c) {
    var sx = 0f
    var sy = 0f
    var mask = 0
    var names = listOf("W", "A", "S", "D")
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    override fun onMeasure(w: Int, h: Int) = MeasureSpec.getSize(w).let { setMeasuredDimension(it, it / 2) }
    override fun onDraw(c: Canvas) {
        c.scale(width / 100f, width / 100f)
        p.color = Color.DKGRAY; c.drawCircle(25f, 25f, 20f, p)
        p.color = Color.CYAN; c.drawCircle(25f + sx * 18, 25f + sy * 18, 3f, p)
        val pos = listOf(73f to 14f, 60f to 30f, 73f to 30f, 86f to 30f)
        pos.forEachIndexed { i, (x, y) ->
            val on = mask and (1 shl i) != 0
            p.color = if (on) Color.CYAN else Color.DKGRAY
            c.drawRect(x - 6, y - 6, x + 6, y + 6, p)
            p.color = if (on) Color.BLACK else Color.WHITE
            p.textSize = if (names[i].length > 2) 2.5f else 5f
            c.drawText(names[i], x, y + 2, p)
        }
    }
}

class WasdActivity : Activity() {
    private lateinit var view: WasdView
    private lateinit var status: TextView
    private var svc: IWasd? = null
    private var wantStart = false
    private val ui = Handler(Looper.getMainLooper())
    private val defaults = listOf(KeyEvent.KEYCODE_W, KeyEvent.KEYCODE_A, KeyEvent.KEYCODE_S, KeyEvent.KEYCODE_D)
    private val names = listOf("Cima", "Esquerda", "Baixo", "Direita")
    private fun key(i: Int) = Cfg.int("wk$i", defaults[i])
    private fun dz() = Cfg.int("wdz", 20) / 100f
    private fun sens() = Cfg.int("wsens", 100) / 100f

    private val args by lazy {
        Shizuku.UserServiceArgs(ComponentName(packageName, WasdService::class.java.name))
            .daemon(true).processNameSuffix("wasd").version(2)
    }
    private val connection = object : ServiceConnection {
        override fun onServiceConnected(n: ComponentName?, b: IBinder?) {
            svc = IWasd.Stub.asInterface(b)
            if (wantStart) start()
        }
        override fun onServiceDisconnected(n: ComponentName?) { svc = null }
    }
    private val permission = Shizuku.OnRequestPermissionResultListener { _, r ->
        if (r == PackageManager.PERMISSION_GRANTED) connect()
    }
    private val poll = object : Runnable {
        override fun run() {
            status.text = "Global: " + (svc?.let { runCatching { it.status() }.getOrNull() } ?: "não iniciado")
            ui.postDelayed(this, 1000)
        }
    }

    private fun toast(t: String) = Toast.makeText(this, t, Toast.LENGTH_LONG).show()
    private fun connect() {
        if (!Shizuku.pingBinder()) return toast("Instale e inicie o Shizuku primeiro")
        if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) return Shizuku.requestPermission(1)
        Shizuku.bindUserService(args, connection)
    }
    private fun start() {
        wantStart = false
        runCatching { svc!!.start(dz(), sens(), IntArray(4) { key(it) }) }
            .onFailure { toast("Falha: ${it.message}") }
    }
    private fun reapply() {
        view.names = (0..3).map { Cfg.label(key(it)) }
        view.invalidate()
        if (svc?.let { runCatching { it.status() != "Parado" }.getOrNull() } == true) start()
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        Cfg.init(this)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(32, 64, 32, 64) }
        fun <T : View> add(v: T) = v.also { root.addView(it) }
        fun button(t: String, f: (Button) -> Unit) = add(Button(this)).also { v ->
            v.text = t; v.isFocusable = false; v.setOnClickListener { f(v) }
        }
        add(TextView(this)).apply { text = "Analógico para WASD · perfil ${Cfg.name}"; textSize = 20f }
        status = add(TextView(this))
        view = add(WasdView(this))
        button("Iniciar global") { wantStart = true; if (svc != null) start() else connect() }
        button("Parar") { wantStart = false; runCatching { svc?.stop() } }
        val codes = (KeyEvent.KEYCODE_A..KeyEvent.KEYCODE_Z) + (KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9) +
            listOf(KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_CTRL_LEFT,
                KeyEvent.KEYCODE_ALT_LEFT, KeyEvent.KEYCODE_TAB, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_ESCAPE) +
            (KeyEvent.KEYCODE_DPAD_UP..KeyEvent.KEYCODE_DPAD_RIGHT)
        for (i in 0..3) button("${names[i]}: ${Cfg.label(key(i))}") { v ->
            AlertDialog.Builder(this).setTitle(names[i])
                .setItems(codes.map { Cfg.label(it) }.toTypedArray()) { _, n ->
                    Cfg.put("wk$i", codes[n]); v.text = "${names[i]}: ${Cfg.label(codes[n])}"; reapply()
                }.show()
        }
        fun slider(name: String, k: String, from: Int, to: Int, d: Int) {
            val label = add(TextView(this)).apply { text = "$name: ${Cfg.int(k, d)}%" }
            add(SeekBar(this)).apply {
                min = from; max = to; progress = Cfg.int(k, d)
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(s: SeekBar, v: Int, u: Boolean) { label.text = "$name: $v%" }
                    override fun onStartTrackingTouch(s: SeekBar) {}
                    override fun onStopTrackingTouch(s: SeekBar) { Cfg.put(k, s.progress); reapply() }
                })
            }
        }
        slider("Zona morta", "wdz", 5, 90, 20)
        slider("Sensibilidade", "wsens", 50, 200, 100)
        add(EditText(this)).hint = "Teste real: inicie, toque aqui e mova o analógico"
        setContentView(ScrollView(this).apply { addView(root) })
        Shizuku.addRequestPermissionResultListener(permission)
        reapply()
        if (Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) connect()
    }
    override fun onResume() { super.onResume(); ui.post(poll) }
    override fun onPause() { super.onPause(); ui.removeCallbacks(poll); view.mask = 0 }
    override fun onDestroy() { Shizuku.removeRequestPermissionResultListener(permission); super.onDestroy() }

    override fun dispatchGenericMotionEvent(e: MotionEvent): Boolean {
        if (!e.isFromSource(InputDevice.SOURCE_JOYSTICK)) return super.dispatchGenericMotionEvent(e)
        view.sx = e.getAxisValue(MotionEvent.AXIS_X)
        view.sy = e.getAxisValue(MotionEvent.AXIS_Y)
        view.mask = dirs(view.sx, view.sy, dz(), sens(), view.mask)
        view.invalidate()
        return true
    }
}
