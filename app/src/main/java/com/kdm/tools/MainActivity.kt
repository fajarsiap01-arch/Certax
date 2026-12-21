package com.kdm.tools

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.delay
import rikka.shizuku.Shizuku

val Bg = Color(0xFF0A0809)
val Cd = Color(0xFF171214)
val Rd = Color(0xFFE5143A)
val RdD = Color(0xFF3B0C16)
val Dm = Color(0xFF8E8589)
val Tx = Color(0xFFF4EFF0)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Rd, onPrimary = Color.White, background = Bg,
                    surface = Cd, onSurface = Tx, onBackground = Tx
                )
            ) { App() }
        }
    }
}

@Composable
fun App() {
    val ctx = LocalContext.current
    val sp = remember {
        ctx.getSharedPreferences("kdm", 0).also {
            if (!it.contains("phys")) it.edit().putInt("phys", ctx.resources.displayMetrics.densityDpi).apply()
        }
    }
    var tab by remember { mutableIntStateOf(1) }
    var run by remember { mutableStateOf(Sh.running()) }
    var ok by remember { mutableStateOf(Sh.granted()) }
    var perm by remember { mutableStateOf(!Settings.canDrawOverlays(ctx) && !sp.getBoolean("asked", false)) }
    LaunchedEffect(Unit) { while (true) { run = Sh.running(); ok = Sh.granted(); delay(1500) } }
    val tabs = listOf("Profile" to Icons.Filled.Person, "Home" to Icons.Filled.Bolt, "Game Tools" to Icons.Filled.Tune)

    Scaffold(containerColor = Bg, bottomBar = {
        NavigationBar(containerColor = Cd) {
            tabs.forEachIndexed { i, (n, ic) ->
                NavigationBarItem(
                    selected = tab == i, onClick = { tab = i },
                    icon = { Icon(ic, n) }, label = { Text(n) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Color.White, selectedTextColor = Rd, indicatorColor = Rd,
                        unselectedIconColor = Dm, unselectedTextColor = Dm
                    )
                )
            }
        }
    }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().padding(horizontal = 16.dp)) {
            Header(tabs[tab].first)
            when (tab) { 0 -> Profile(run, ok); 1 -> Home(sp); else -> Tools(sp, ok) }
        }
    }

    if (perm) AlertDialog(
        onDismissRequest = {}, containerColor = Cd,
        title = { Text("Izin Diperlukan", color = Tx) },
        text = { Text("Izin overlay dipakai untuk Monitor (suhu, baterai, RAM) di atas game.", color = Dm) },
        confirmButton = {
            TextButton(onClick = {
                sp.edit().putBoolean("asked", true).apply(); perm = false
                ctx.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}")))
            }) { Text("Izinkan", color = Rd) }
        },
        dismissButton = {
            TextButton(onClick = { sp.edit().putBoolean("asked", true).apply(); perm = false }) { Text("Nanti", color = Dm) }
        }
    )
}

@Composable
fun Header(title: String) {
    Row(Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = Tx, fontSize = 30.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
        Text(
            "KDM TOOLS", color = Rd, fontSize = 12.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(RdD).padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
    if (St.msg.isNotEmpty()) Text(St.msg, color = Dm, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
}

// ───────────── Profile ─────────────
data class Sys(val ram: Int, val ramT: Float, val sto: Int, val stoT: Float, val temp: Float, val bat: Int)

fun sysInfo(c: Context): Sys {
    val mi = ActivityManager.MemoryInfo()
    (c.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(mi)
    val sf = StatFs(Environment.getDataDirectory().path)
    val b = c.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    return Sys(
        (100 - mi.availMem * 100 / mi.totalMem).toInt(), mi.totalMem / 1e9f,
        (100 - sf.availableBytes * 100 / sf.totalBytes).toInt(), sf.totalBytes / 1e9f,
        (b?.getIntExtra("temperature", 0) ?: 0) / 10f, b?.getIntExtra("level", 0) ?: 0
    )
}

@Composable
fun Stat(label: String, value: String, sub: String, pct: Int, mod: Modifier) {
    Column(mod.clip(RoundedCornerShape(16.dp)).background(Cd).padding(14.dp)) {
        Row { Text(label, color = Dm, modifier = Modifier.weight(1f)); Text(value, color = Rd, fontWeight = FontWeight.Bold) }
        Text(sub, color = Dm, fontSize = 12.sp)
        LinearProgressIndicator(
            progress = { pct.coerceIn(0, 100) / 100f }, color = Rd, trackColor = Color(0xFF2A2A2D),
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
        )
    }
}

@Composable
fun Profile(run: Boolean, ok: Boolean) {
    val ctx = LocalContext.current
    var sec by remember { mutableIntStateOf(0) }
    var s by remember { mutableStateOf(sysInfo(ctx)) }
    LaunchedEffect(Unit) { while (true) { delay(1000); sec++; if (sec % 3 == 0) s = sysInfo(ctx) } }
    val score = (100 - s.ram * 0.5 - maxOf(0f, s.temp - 30f) * 1.5).toInt().coerceIn(0, 100)

    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Rd).padding(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    progress = { score / 100f }, color = Color.White, trackColor = Color(0x55000000),
                    modifier = Modifier.size(72.dp)
                )
                Text("$score", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(16.dp))
            Column {
                Text("Skor Lingkungan", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text("Kesehatan & stabilitas sistem", color = Color(0xFFFFD6DD), fontSize = 13.sp)
            }
        }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Cd).padding(18.dp)) {
            Text("Akses Shizuku", color = Dm, fontSize = 13.sp)
            Text(
                if (ok) "Aktif" else if (run) "Perlu izin" else "Belum jalan",
                color = if (ok) Rd else Tx, fontSize = 26.sp, fontWeight = FontWeight.Bold
            )
            Text("Uptime ${"%02d:%02d:%02d".format(sec / 3600, sec / 60 % 60, sec % 60)}", color = Dm, fontSize = 13.sp)
            Spacer(Modifier.height(12.dp))
            Button(
                enabled = !ok, modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Rd, disabledContainerColor = RdD, disabledContentColor = Rd),
                onClick = {
                    try {
                        if (!run) {
                            val i = ctx.packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")
                            if (i != null) ctx.startActivity(i)
                            else Toast.makeText(ctx, "Install Shizuku dulu, lalu jalankan servicenya", Toast.LENGTH_LONG).show()
                        } else Shizuku.requestPermission(100)
                    } catch (e: Throwable) { St.msg = "Shizuku: ${e.message}" }
                }
            ) { Text(if (ok) "Shizuku aktif" else if (run) "Aktifkan akses Shizuku" else "Buka Shizuku") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Stat("RAM", "${s.ram}%", "Total %.1f GB".format(s.ramT), s.ram, Modifier.weight(1f))
            Stat("Storage", "${s.sto}%", "Total %.0f GB".format(s.stoT), s.sto, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Stat("Suhu", "${s.temp}°C", "Baterai ${s.bat}%", (s.temp * 2).toInt(), Modifier.weight(1f))
            Stat("Layanan", if (ok) "Online" else "Offline", "Shizuku", if (ok) 100 else 0, Modifier.weight(1f))
        }
        Text(
            "${Build.MODEL} • Android ${Build.VERSION.RELEASE} • ${Build.SUPPORTED_ABIS[0]}",
            color = Dm, fontSize = 12.sp, modifier = Modifier.padding(bottom = 12.dp)
        )
    }
}

// ───────────── Home ─────────────
@Composable
fun Home(sp: SharedPreferences) {
    val ctx = LocalContext.current
    var games by remember { mutableStateOf(sp.getStringSet("games", emptySet())!!.toList()) }
    var add by remember { mutableStateOf(false) }
    fun save(l: List<String>) { games = l; sp.edit().putStringSet("games", l.toSet()).apply() }

    Column(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (games.isEmpty()) item {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Cd).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("Belum ada game", color = Tx, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text("Tambahkan game yang mau dioptimasi.", color = Dm, fontSize = 13.sp)
                }
            }
            items(games) { p -> GameRow(p, onBoost = { boost(ctx, p) }, onDel = { save(games - p) }) }
        }
        Button(
            onClick = { add = true }, modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
            colors = ButtonDefaults.buttonColors(containerColor = RdD, contentColor = Rd)
        ) { Icon(Icons.Filled.Add, null); Spacer(Modifier.width(8.dp)); Text("Tambah game") }
    }
    if (add) Picker(games, { add = false }) { save(games + it); add = false }
}

@Composable
fun GameRow(p: String, onBoost: () -> Unit, onDel: () -> Unit) {
    val pm = LocalContext.current.packageManager
    val label = remember(p) { try { pm.getApplicationLabel(pm.getApplicationInfo(p, 0)).toString() } catch (e: Exception) { p } }
    val icon = remember(p) { try { pm.getApplicationIcon(p).toBitmap(96, 96).asImageBitmap() } catch (e: Exception) { null } }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Cd).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        icon?.let { Image(it, null, Modifier.size(48.dp).clip(RoundedCornerShape(12.dp))) }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(label, color = Tx, fontWeight = FontWeight.Bold)
            Text(p, color = Dm, fontSize = 11.sp)
        }
        Button(onClick = onBoost, colors = ButtonDefaults.buttonColors(containerColor = Rd)) { Text("Boost") }
        IconButton(onClick = onDel) { Icon(Icons.Filled.Close, "Hapus", tint = Dm) }
    }
}

@Composable
fun Picker(added: List<String>, onClose: () -> Unit, onPick: (String) -> Unit) {
    val ctx = LocalContext.current
    var q by remember { mutableStateOf("") }
    val apps = remember {
        val pm = ctx.packageManager
        pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
            .distinct().sortedBy { it.second.lowercase() }
    }
    AlertDialog(
        onDismissRequest = onClose, containerColor = Cd, title = { Text("Pilih game", color = Tx) },
        text = {
            Column {
                OutlinedTextField(q, { q = it }, singleLine = true, placeholder = { Text("Cari aplikasi") }, modifier = Modifier.fillMaxWidth())
                LazyColumn(Modifier.height(320.dp)) {
                    items(apps.filter { it.first !in added && (q.isBlank() || it.second.contains(q, true)) }) { (pkg, name) ->
                        Column(Modifier.fillMaxWidth().clickable { onPick(pkg) }.padding(vertical = 10.dp)) {
                            Text(name, color = Tx); Text(pkg, color = Dm, fontSize = 11.sp)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Tutup", color = Rd) } }
    )
}

// ───────────── Game Tools ─────────────
@Composable
fun Tools(sp: SharedPreferences, ok: Boolean) {
    val ctx = LocalContext.current
    val ts = remember { tweaks(sp.getInt("phys", 440)) }
    val on = remember {
        mutableStateMapOf<String, Boolean>().apply {
            ts.forEach { put(it.id, !it.action && it.id != "mon" && sp.getBoolean("on.${it.id}", false)) }
        }
    }
    fun toggle(id: String, v: Boolean) {
        if (id == "mon" && v && !Settings.canDrawOverlays(ctx)) { monitor(ctx, true); return }
        on[id] = v; sp.edit().putBoolean("on.$id", v).apply(); runTweak(ctx, id, v)
    }
    val sw = SwitchDefaults.colors(
        checkedTrackColor = Rd, checkedThumbColor = Color.White,
        uncheckedTrackColor = Color(0xFF2A2A2D), uncheckedThumbColor = Dm, uncheckedBorderColor = Color.Transparent
    )

    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
        if (!ok) item {
            Text(
                "Shizuku belum aktif — buka tab Profile dulu.", color = Rd, fontSize = 13.sp,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(RdD).padding(12.dp)
            )
        }
        items(ts) { t ->
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Cd).padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(t.title, color = Tx, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Text(t.desc, color = Dm, fontSize = 13.sp)
                    }
                    if (t.action) Button(
                        onClick = { runTweak(ctx, t.id, true) },
                        colors = ButtonDefaults.buttonColors(containerColor = Rd)
                    ) { Text("Jalankan") }
                    else Switch(checked = on[t.id] == true, onCheckedChange = { toggle(t.id, it) }, colors = sw)
                }
                t.sliders.forEach { s ->
                    var v by remember { mutableIntStateOf(sp.getInt(s.k, s.def)) }
                    Text("${s.label}: $v", color = Tx, fontSize = 13.sp, modifier = Modifier.padding(top = 10.dp))
                    Slider(
                        value = v.toFloat(), onValueChange = { v = it.toInt() },
                        valueRange = s.min.toFloat()..s.max.toFloat(),
                        onValueChangeFinished = {
                            sp.edit().putInt(s.k, v).apply()
                            if (on[t.id] == true) runTweak(ctx, t.id, true)
                        },
                        colors = SliderDefaults.colors(thumbColor = Rd, activeTrackColor = Rd)
                    )
                }
                t.checks.forEach { (k, l) ->
                    var c by remember { mutableStateOf(sp.getBoolean(k, true)) }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(c, {
                            c = it; sp.edit().putBoolean(k, it).apply()
                            if (on[t.id] == true) runTweak(ctx, t.id, true)
                        }, colors = CheckboxDefaults.colors(checkedColor = Rd))
                        Text(l, color = Tx)
                    }
                }
            }
        }
    }
}
