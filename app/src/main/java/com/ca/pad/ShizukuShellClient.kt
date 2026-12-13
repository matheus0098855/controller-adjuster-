package com.ca.pad

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.os.IBinder
import rikka.shizuku.Shizuku

object ShizukuShellClient {
    @Volatile private var service: IControllerUserService? = null
    @Volatile private var binding = false
    private lateinit var args: Shizuku.UserServiceArgs

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, binder: IBinder) {
            service = IControllerUserService.Stub.asInterface(binder)
        }

        override fun onServiceDisconnected(name: ComponentName) {
            service = null
            binding = false
        }
    }

    fun bind(context: Context) {
        if (service != null || binding || !Shizuku.pingBinder()) return
        if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) return
        check(Shizuku.getVersion() >= 10) { "Atualize o Shizuku para a versão 10 ou mais recente." }

        args = Shizuku.UserServiceArgs(
            ComponentName(context.packageName, ShellUserService::class.java.name)
        ).daemon(false)
            .processNameSuffix("controller")
            .debuggable(BuildConfig.DEBUG)
            .version(1)
        binding = true
        try {
            Shizuku.bindUserService(args, connection)
        } catch (e: RuntimeException) {
            binding = false
            throw e
        }
    }

    fun isConnected() = service != null

    fun tapKey(keyCode: Int) {
        checkNotNull(service) { "O serviço privilegiado do Shizuku ainda está iniciando." }
            .tapKey(keyCode)
    }
}
