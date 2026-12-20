package com.khds.tools

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import rikka.shizuku.Shizuku

// ===================== WARNA =====================
val BG = Color(0xFF110809)
val CARD = Color(0xFF1D1012)
val RED = Color(0xFFE5262E)
val TRACK = Color(0xFF3A2427)
val OFF = Color(0xFF2A1A1C)
val GREY = Color(0xFF9A8588)
val PILL = Color(0xFF55201F)
val SOFT = Color(0xFFE6D5D6)

// ===================== DATA =====================
val PKG = arrayOf("com.dts.freefireth", "com.dts.freefiremax")
val GNAME = arrayOf("Free Fire", "Free Fire MAX")
val PTR = intArrayOf(0, 2, 3, 5, 7)
val LONG = intArrayOf(400, 300, 200)
val MULTI = intArrayOf(300, 250, 200, 150, 120)

object Store {
    lateinit var ctx: Context
    fun prefs() = ctx.getSharedPreferences("khds", Context.MODE_PRIVATE)
}

fun installed(i: Int): Boolean = try {
    Store.ctx.packageManager.getPackageInfo(PKG[i], 0)
    true
} catch (e: Throwable) {
    false
}

fun maxHz(): Float = try {
    val dm = Store.ctx.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
    val d = dm.getDisplay(0)
    var m = d.refreshRate
    for (md in d.supportedModes) {
        if (md.refreshRate > m) m = md.refreshRate
    }
    Math.round(m).toFloat()
} catch (e: Throwable) {
    60f
}

fun okr(vararg r: String): String = r.firstOrNull { it.startsWith("ERR") } ?: "OK"

// ===================== SHIZUKU =====================
object Sh {
    fun alive(): Boolean = try {
        Shizuku.pingBinder()
    } catch (e: Throwable) {
        false
    }

    fun granted(): Boolean = try {
        alive() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    } catch (e: Throwable) {
        false
    }

    fun ask() {
        try {
            if (alive() && !Shizuku.isPreV11()) Shizuku.requestPermission(7)
        } catch (e: Throwable) {
        }
    }

    fun run(cmd: String): String {
        if (!granted()) return "ERR: Shizuku belum aktif atau belum diberi izin"
        return try {
            val m = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            )
            m.isAccessible = true
            val p = m.invoke(null, arrayOf("sh", "-c", "$cmd 2>&1"), null, null) as Process
            val out = p.inputStream.bufferedReader().readText().trim()
            val code = p.waitFor()
            if (code != 0) "ERR($code): $out" else out
        } catch (e: Throwable) {
            "ERR: ${e.message ?: e.javaClass.simpleName}"
        }
    }
}

// ===================== SETTINGS + BACKUP =====================
object Cfg {
    fun get(ns: String, key: String): String = Sh.run("settings get $ns $key").trim()

    fun put(ns: String, key: String, v: String): String {
        val p = Store.prefs()
        val k = "bk_${ns}_$key"
        if (!p.contains(k)) {
            val cur = get(ns, key)
            if (cur.startsWith("ERR")) return cur
            p.edit().putString(k, cur).apply()
        }
        return Sh.run("settings put $ns $key $v")
    }

    fun back(ns: String, key: String): String {
        val p = Store.prefs()
        val k = "bk_${ns}_$key"
        val old = p.getString(k, null) ?: return "OK"
        val r = if (old == "null" || old.isEmpty()) {
            Sh.run("settings delete $ns $key")
        } else {
            Sh.run("settings put $ns $key $old")
        }
        if (!r.startsWith("ERR")) p.edit().remove(k).apply()
        return r
    }

    fun backAll(): String {
        val keys = Store.prefs().all.keys.filter { it.startsWith("bk_") }
        var bad = "OK"
        for (k in keys) {
            val parts = k.split("_", limit = 3)
            if (parts.size == 3) {
                val r = back(parts[1], parts[2])
                if (r.startsWith("ERR")) bad = r
            }
        }
        return bad
    }

    fun dcPut(key: String, v: String): String {
        Store.prefs().edit().putBoolean("dc_$key", true).apply()
        return Sh.run("device_config put activity_manager $key $v")
    }

    fun dcBack(key: String): String {
        val p = Store.prefs()
        if (!p.getBoolean("dc_$key", false)) return "OK"
        val r = Sh.run("device_config delete activity_manager $key")
        if (!r.startsWith("ERR")) p.edit().remove("dc_$key").apply()
        return r
    }
}

// ===================== STATE =====================
class St {
    var game by mutableStateOf(0)
    var alive by mutableStateOf(false)
    var granted by mutableStateOf(false)
    var pe by mutableStateOf(false)
    val pl = mutableStateListOf(0, 0)
    var te by mutableStateOf(false)
    var tl by mutableStateOf(0)
    var tm by mutableStateOf(0)
    var se by mutableStateOf(false)
    val gc = mutableStateListOf(true, true, true, false)
    var filter by mutableStateOf(0)
    var msg by mutableStateOf("")
    var jobs by mutableStateOf(0)

    fun work(label: String, block: () -> String) {
        jobs++
        CoroutineScope(Dispatchers.IO).launch {
            val r = try {
                block()
            } catch (e: Throwable) {
                "ERR: ${e.message}"
            }
            withContext(Dispatchers.Main) {
                msg = if (r.startsWith("ERR")) "Gagal - $label\n$r" else "Berhasil - $label"
                jobs--
            }
        }
    }

    fun applyPatch() {
        val v = PTR[pl[game]]
        work("Patch Sensitivitas") { Cfg.put("system", "pointer_speed", v.toString()) }
    }

    fun setPatch(on: Boolean) {
        pe = on
        if (on) applyPatch() else work("Patch dimatikan") { Cfg.back("system", "pointer_speed") }
    }

    fun applyTouch() {
        val a = LONG[tl]
        val b = MULTI[tm]
        work("Akselerator Sentuh") {
            okr(
                Cfg.put("secure", "long_press_timeout", a.toString()),
                Cfg.put("secure", "multi_press_timeout", b.toString())
            )
        }
    }

    fun setTouch(on: Boolean) {
        te = on
        if (on) applyTouch() else work("Akselerator dimatikan") {
            okr(Cfg.back("secure", "long_press_timeout"), Cfg.back("secure", "multi_press_timeout"))
        }
    }

    fun setSurface(on: Boolean) {
        se = on
        if (on) {
            work("Pelempar Permukaan") {
                val hz = maxHz().toString()
                okr(
                    Cfg.put("system", "min_refresh_rate", hz),
                    Cfg.put("system", "peak_refresh_rate", hz),
                    Cfg.put("system", "user_refresh_rate", hz)
                )
            }
        } else {
            work("Pelempar dimatikan") {
                okr(
                    Cfg.back("system", "min_refresh_rate"),
                    Cfg.back("system", "peak_refresh_rate"),
                    Cfg.back("system", "user_refresh_rate")
                )
            }
        }
    }

    fun goApply() {
        val c0 = gc[0]
        val c1 = gc[1]
        val c2 = gc[2]
        val c3 = gc[3]
        work("Optimalkan GoPhone") {
            var r = "OK"
            if (c0) r = okr(r, Cfg.put("global", "cached_apps_freezer", "enabled"))
            if (c1) r = okr(r, Cfg.dcPut("max_cached_processes", "64"))
            if (c2) r = okr(r, Cfg.dcPut("use_compaction", "true"))
            if (c3) r = okr(r, Sh.run("am kill-all"))
            r
        }
    }

    fun clean() {
        work("Bersihkan Cache") { Sh.run("pm trim-caches 999G") }
    }

    fun optimize() {
        val g = game
        work("OPTIMIZE ${GNAME[g]}") {
            val a = Sh.run("pm trim-caches 999G")
            val b = Sh.run("am kill-all")
            Sh.run("cmd game mode performance ${PKG[g]}")
            val i = Store.ctx.packageManager.getLaunchIntentForPackage(PKG[g])
            if (i == null) {
                "ERR: ${GNAME[g]} belum terpasang"
            } else {
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                Store.ctx.startActivity(i)
                okr(a, b)
            }
        }
    }

    fun resetAll() {
        pe = false
        te = false
        se = false
        work("Reset ke default") {
            val r = okr(
                Cfg.backAll(),
                Cfg.dcBack("max_cached_processes"),
                Cfg.dcBack("use_compaction")
            )
            Sh.run("cmd game mode standard ${PKG[0]}")
            Sh.run("cmd game mode standard ${PKG[1]}")
            r
        }
    }
}

// ===================== KOMPONEN =====================
@Composable
fun T(
    s: String,
    size: Int = 14,
    color: Color = Color.White,
    bold: Boolean = false,
    center: Boolean = false,
    modifier: Modifier = Modifier
) {
    BasicText(
        text = s,
        modifier = modifier,
        style = TextStyle(
            color = color,
            fontSize = size.sp,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            textAlign = if (center) TextAlign.Center else TextAlign.Start
        )
    )
}

fun chamfer(c: Float) = GenericShape { s, _ ->
    moveTo(c, 0f)
    lineTo(s.width, 0f)
    lineTo(s.width, s.height - c)
    lineTo(s.width - c, s.height)
    lineTo(0f, s.height)
    lineTo(0f, c)
    close()
}

@Composable
fun Btn(label: String, fill: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .clip(chamfer(24f))
            .background(if (fill) RED else OFF)
            .clickable(onClick = onClick)
            .padding(vertical = 15.dp),
        contentAlignment = Alignment.Center
    ) {
        T(label, 15, Color.White, true, true)
    }
}

@Composable
fun Tog(on: Boolean, onChange: (Boolean) -> Unit) {
    Box(
        Modifier
            .width(46.dp)
            .height(26.dp)
            .clip(RoundedCornerShape(50))
            .background(if (on) RED else TRACK)
            .clickable { onChange(!on) }
            .padding(3.dp)
    ) {
        Box(
            Modifier
                .align(if (on) Alignment.CenterEnd else Alignment.CenterStart)
                .size(20.dp)
                .clip(CircleShape)
                .background(Color.White)
        )
    }
}

@Composable
fun Chk(label: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onChange(!on) }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(if (on) RED else OFF)
                .border(1.dp, if (on) RED else TRACK, RoundedCornerShape(5.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (on) T("✓", 14, Color.White, true)
        }
        Spacer(Modifier.width(10.dp))
        T(label, 14, SOFT)
    }
}

@Composable
fun Chip(label: String, sel: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(if (sel) RED else OFF)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        T(label, 13, if (sel) Color.White else GREY, true)
    }
}

@Composable
fun Card(
    title: String,
    tag: String = "",
    right: @Composable () -> Unit = {},
    body: @Composable ColumnScope.() -> Unit
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 14.dp)
            .clip(chamfer(30f))
            .background(CARD)
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            T(title, 17, Color.White, true)
            if (tag.isNotEmpty()) {
                Spacer(Modifier.width(8.dp))
                T(tag, 12, RED, true)
            }
            Spacer(Modifier.weight(1f))
            right()
        }
        Spacer(Modifier.height(12.dp))
        body()
    }
}

@Composable
fun Lvl(n: Int, v: Int, onV: (Int) -> Unit) {
    var w by remember { mutableStateOf(1) }
    val cb by rememberUpdatedState(onV)
    val pad = with(LocalDensity.current) { 14.dp.toPx() }

    fun pick(x: Float) {
        val span = (w - 2 * pad).coerceAtLeast(1f)
        val i = Math.round((x - pad) / span * (n - 1)).coerceIn(0, n - 1)
        cb(i)
    }

    Box(
        Modifier
            .fillMaxWidth()
            .height(36.dp)
            .onSizeChanged { w = it.width }
            .pointerInput(n) { detectTapGestures { pick(it.x) } }
            .pointerInput(n) {
                detectHorizontalDragGestures(onDragStart = { pick(it.x) }) { c, _ ->
                    pick(c.position.x)
                }
            }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val cy = size.height / 2f
            val x0 = pad
            val x1 = size.width - pad
            val xv = x0 + (x1 - x0) * v / (n - 1)
            drawLine(TRACK, Offset(x0, cy), Offset(x1, cy), strokeWidth = 6.dp.toPx(), cap = StrokeCap.Round)
            drawLine(RED, Offset(x0, cy), Offset(xv, cy), strokeWidth = 6.dp.toPx(), cap = StrokeCap.Round)
            for (i in 0 until n) {
                val xi = x0 + (x1 - x0) * i / (n - 1)
                drawCircle(if (i <= v) RED else TRACK, 4.dp.toPx(), Offset(xi, cy))
            }
            drawCircle(Color.White, 11.dp.toPx(), Offset(xv, cy))
            drawCircle(RED, 6.dp.toPx(), Offset(xv, cy))
        }
    }
}

@Composable
fun Labels(l: List<String>, sel: Int) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        l.forEachIndexed { i, s -> T(s, 10, if (i == sel) RED else GREY, i == sel) }
    }
}

@Composable
fun GameTabs(st: St, names: Array<String>) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        for (i in 0..1) {
            Box(
                Modifier
                    .weight(1f)
                    .clip(chamfer(14f))
                    .background(if (st.game == i) RED else OFF)
                    .clickable { st.game = i }
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                T(names[i], 11, if (st.game == i) Color.White else GREY, st.game == i, true)
            }
        }
    }
}

@Composable
fun Pill(st: St) {
    val label = if (!st.alive) "Shizuku mati" else if (!st.granted) "Beri izin" else "Shizuku aktif"
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(PILL)
            .clickable {
                if (!st.alive) {
                    st.msg = "Start Shizuku dulu lewat Wireless debugging."
                } else if (!st.granted) {
                    Sh.ask()
                }
            }
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        T(label, 12, if (st.granted) Color.White else SOFT, true)
    }
}

@Composable
fun Msg(st: St) {
    val s = if (st.jobs > 0) "Memproses..." else st.msg
    if (s.isNotEmpty()) {
        Box(
            Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(CARD)
                .padding(12.dp)
        ) {
            T(s, 12, SOFT)
        }
    }
}

// ===================== LAYAR =====================
@Composable
fun Home(st: St) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column {
                T("KHDS", 30, RED, true)
                T("Game Optimizer", 12, GREY)
            }
            Spacer(Modifier.weight(1f))
            Pill(st)
        }
        Spacer(Modifier.height(20.dp))
        GameTabs(st, GNAME)
        Card(GNAME[st.game]) {
            T(PKG[st.game], 12, GREY)
            Spacer(Modifier.height(6.dp))
            val ok = installed(st.game)
            T(if (ok) "Terpasang" else "Belum terpasang", 13, if (ok) SOFT else RED, true)
        }
        Btn("OPTIMIZE", true, Modifier.fillMaxWidth()) { st.optimize() }
        Spacer(Modifier.height(10.dp))
        Btn("RESET SEMUA KE DEFAULT", false, Modifier.fillMaxWidth()) { st.resetAll() }
        Msg(st)
    }
}

@Composable
fun Tools(st: St) {
    val f = st.filter
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        T("GameTools", 28, Color.White, true)
        T("By KHDS", 13, GREY)
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("Semua", f == 0) { st.filter = 0 }
            Chip("Visual", f == 1) { st.filter = 1 }
            Chip("Konfigurasi", f == 2) { st.filter = 2 }
        }
        Spacer(Modifier.height(14.dp))

        if (f != 1) {
            Card("Patch Sensitivitas", "1.0", right = { Tog(st.pe) { st.setPatch(it) } }) {
                GameTabs(st, PKG)
                Lvl(5, st.pl[st.game]) {
                    st.pl[st.game] = it
                    if (st.pe) st.applyPatch()
                }
                Labels(listOf("Bawaan", "Rendah", "Sedang", "Tinggi", "Maks"), st.pl[st.game])
                Spacer(Modifier.height(8.dp))
                T("Mengatur pointer_speed sistem. Efeknya kecil.", 11, GREY)
            }

            Card("Akselerator Sentuh", "", right = { Tog(st.te) { st.setTouch(it) } }) {
                T("Klik Batas Waktu", 13, SOFT, true)
                Lvl(3, st.tl) {
                    st.tl = it
                    if (st.te) st.applyTouch()
                }
                Labels(listOf("Terendah", "Sedang", "Tertinggi"), st.tl)
                Spacer(Modifier.height(14.dp))
                T("Batas Waktu Berganda", 13, SOFT, true)
                Lvl(5, st.tm) {
                    st.tm = it
                    if (st.te) st.applyTouch()
                }
                Labels(listOf("Bawaan", "Cepat", "Lebih cepat", "Tercepat", "Peningkat"), st.tm)
            }
        }

        if (f != 2) {
            Card("Pelempar Permukaan", "", right = { Tog(st.se) { st.setSurface(it) } }) {
                T("Kunci refresh rate layar ke maksimum (${maxHz().toInt()} Hz).", 12, GREY)
            }
        }

        if (f != 1) {
            Card("