package com.kdm.tools

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.concurrent.thread

object St { var msg by mutableStateOf("") }

fun bg(f: () -> Unit) = thread { f() }

class S(val k: String, val label: String, val min: Int, val max: Int, val def: Int)
class T(
    val id: String, val title: String, val desc: String,
    val sliders: List<S> = listOf(), val checks: List<Pair<String, String>> = listOf(), val action: Boolean = false
)

fun tweaks(phys: Int) = listOf(
    T("dpi", "DPI Smart", "Atur DPI layar ±20%. Matikan untuk kembali ke DPI asli.",
        listOf(S("dpi.v", "DPI", (phys * 0.8).toInt(), (phys * 1.2).toInt(), phys))),
    T("sens", "Sensitivitas Sentuh", "Kecepatan pointer sistem (pointer_speed) untuk respon sentuh.",
        listOf(S("sens.v", "Level", -7, 7, 3))),
    T("touch", "Akselerator Sentuh", "Percepat respon long-press dan multi-tap.",
        listOf(S("touch.a", "Long-press (ms)", 150, 400, 250), S("touch.b", "Multi-tap (ms)", 100, 300, 200))),
    T("ref", "Kunci Refresh Rate", "Paksa refresh rate tinggi (tergantung dukungan layar).",
        listOf(S("ref.v", "Hz", 60, 144, 120))),
    T("gop", "Optimalkan Memori", "Kurangi beban CPU/RAM dari proses background.",
        checks = listOf("fz" to "Freezer", "mc" to "Max Cached", "cp" to "Compaction", "ph" to "Phantom Limit")),
    T("angle", "ANGLE Rendering", "OpenGL ES via Vulkan untuk game di daftar Home (butuh dukungan ANGLE di device)."),
    T("cache", "Bersihkan Cache", "Bersihkan cache semua aplikasi.", action = true),
    T("mon", "Monitor Overlay", "Jam, baterai, suhu & RAM real-time di atas layar.")
)

fun cmds(id: String, on: Boolean, sp: SharedPreferences, games: List<String>): List<String> = when (id) {
    "dpi" -> listOf(if (on) "wm density ${sp.getInt("dpi.v", sp.getInt("phys", 440))}" else "wm density reset")
    "sens" -> listOf("settings put system pointer_speed ${if (on) sp.getInt("sens.v", 3) else 0}")
    "touch" -> if (on) listOf(
        "settings put secure long_press_timeout ${sp.getInt("touch.a", 250)}",
        "settings put secure multi_press_timeout ${sp.getInt("touch.b", 200)}"
    ) else listOf("settings put secure long_press_timeout 400", "settings put secure multi_press_timeout 300")
    "ref" -> if (on) sp.getInt("ref.v", 120).let {
        listOf("settings put system min_refresh_rate $it", "settings put system peak_refresh_rate $it")
    } else listOf("settings delete system min_refresh_rate", "settings delete system peak_refresh_rate")
    "gop" -> listOf(
        "settings put global cached_apps_freezer device_default",
        "device_config delete activity_manager max_cached_processes",
        "device_config delete activity_manager use_compaction",
        "device_config delete activity_manager max_phantom_processes"
    ) + (if (!on) emptyList() else buildList<String> {
        if (sp.getBoolean("fz", true)) add("settings put global cached_apps_freezer enabled")
        if (sp.getBoolean("mc", true)) add("device_config put activity_manager max_cached_processes 256")
        if (sp.getBoolean("cp", true)) add("device_config put activity_manager use_compaction true")
        if (sp.getBoolean("ph", true)) add("device_config put activity_manager max_phantom_processes 2147483647")
    })
    "angle" -> {
        val p = (listOf("com.dts.freefireth", "com.dts.freefiremax") + games).distinct()
        if (on) listOf(
            "settings put global angle_gl_driver_selection_pkgs ${p.joinToString(",")}",
            "settings put global angle_gl_driver_selection_values ${p.joinToString(",") { "angle" }}"
        ) else listOf(
            "settings delete global angle_gl_driver_selection_pkgs",
            "settings delete global angle_gl_driver_selection_values"
        )
    }
    "cache" -> listOf("pm trim-caches 999G")
    else -> emptyList()
}

fun monitor(ctx: Context, on: Boolean) {
    val i = Intent(ctx, MonitorService::class.java)
    if (!on) { ctx.stopService(i); return }
    if (!Settings.canDrawOverlays(ctx)) {
        ctx.startActivity(
            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        St.msg = "Izinkan overlay, lalu nyalakan lagi"
        return
    }
    ctx.startService(i)
}

fun runTweak(ctx: Context, id: String, on: Boolean) {
    if (id == "mon") { monitor(ctx, on); return }
    val sp = ctx.getSharedPreferences("kdm", 0)
    val games = sp.getStringSet("games", emptySet())!!.toList()
    bg {
        val r = Sh.run(*cmds(id, on, sp, games).toTypedArray())
        St.msg = if (r.isBlank()) "OK • $id ${if (on) "ON" else "OFF"}" else r.take(120)
    }
}

fun boost(ctx: Context, pkg: String) {
    val sp = ctx.getSharedPreferences("kdm", 0)
    val games = sp.getStringSet("games", emptySet())!!.toList()
    bg {
        tweaks(0).filter { !it.action && it.id != "mon" && sp.getBoolean("on.${it.id}", false) }
            .forEach { Sh.run(*cmds(it.id, true, sp, games).toTypedArray()) }
        val r = Sh.run("cmd game mode performance $pkg")
        St.msg = if (r.startsWith("Shizuku")) r else "Boost aktif • $pkg"
        Handler(Looper.getMainLooper()).post {
            ctx.packageManager.getLaunchIntentForPackage(pkg)?.let { ctx.startActivity(it) }
        }
    }
}
