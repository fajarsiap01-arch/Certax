package com.kdm.tools

import android.content.pm.PackageManager
import rikka.shizuku.Shizuku

/** Eksekusi perintah shell (uid shell/2000) lewat Shizuku. */
object Sh {
    fun running(): Boolean = try { Shizuku.pingBinder() } catch (e: Throwable) { false }

    fun granted(): Boolean = try {
        running() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    } catch (e: Throwable) { false }

    private val newProcess by lazy {
        Shizuku::class.java.getDeclaredMethod(
            "newProcess", Array<String>::class.java, Array<String>::class.java, String::class.java
        ).apply { isAccessible = true }
    }

    fun run(vararg cmds: String): String {
        if (!granted()) return "Shizuku belum aktif — buka tab Profile"
        return try {
            val p = newProcess.invoke(null, arrayOf("sh", "-c", cmds.joinToString("; ")), null, null) as Process
            val out = p.inputStream.bufferedReader().readText()
            val err = p.errorStream.bufferedReader().readText()
            p.waitFor()
            (out + err).trim()
        } catch (e: Throwable) { "ERR: ${e.message}" }
    }
}
