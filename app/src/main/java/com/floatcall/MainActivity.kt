package com.floatcall

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat

class MainActivity : ComponentActivity() {
    private var tick by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { App(tick) }
    }

    override fun onResume() {
        super.onResume()
        tick++
        try {
            if (NotificationManagerCompat.getEnabledListenerPackages(this).contains(packageName)) {
                NotificationListenerService.requestRebind(ComponentName(this, CallWatcher::class.java))
            }
        } catch (e: Exception) { }
    }
}

private val Muted = Color(0xFF9FB0C8)
private val Accent = Color(0xFF6C8CFF)
private val Good = Color(0xFF3DDC97)
private val Warn = Color(0xFFFFC857)
private val Ink = Color(0xFF0B111B)

@Composable
fun App(tick: Int) {
    val c = LocalContext.current
    val overlay = remember(tick) { Settings.canDrawOverlays(c) }
    val notif = remember(tick) { NotificationManagerCompat.getEnabledListenerPackages(c).contains(c.packageName) }
    val access = remember(tick) {
        Settings.Secure.getString(c.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            ?.contains(c.packageName) == true
    }
    val battery = remember(tick) {
        (c.getSystemService(Context.POWER_SERVICE) as PowerManager).isIgnoringBatteryOptimizations(c.packageName)
    }
    var active by remember { mutableStateOf(Prefs.enabled(c)) }
    var previewOn by remember { mutableStateOf(Bubble.isPreview()) }
    val ready = overlay && notif
    val done = listOf(overlay, notif, access, battery).count { it }

    fun open(i: Intent) { try { c.startActivity(i) } catch (e: Exception) { } }
    val overlayGo: () -> Unit = { open(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${c.packageName}"))) }
    val notifGo: () -> Unit = { open(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
    val accessGo: () -> Unit = { open(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
    val batteryGo: () -> Unit = { open(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${c.packageName}"))) }
    val appInfo: () -> Unit = { open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${c.packageName}"))) }

    val next: Pair<Int, () -> Unit>? = when {
        !overlay -> R.string.step1_title to overlayGo
        !notif -> R.string.step2_title to notifGo
        !battery -> R.string.step4_title to batteryGo
        !access -> R.string.step3_title to accessGo
        else -> null
    }
    val heroColor = if (!ready) Warn else if (!active) Muted else Good
    val heroTitle = if (!ready) R.string.hero_setup else if (!active) R.string.hero_paused else R.string.hero_ready

    MaterialTheme(colorScheme = darkColorScheme(primary = Accent, surface = Color(0xFF141D2E))) {
        Surface(Modifier.fillMaxSize(), color = Ink) {
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(top = 52.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(44.dp).background(Accent, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(painter = painterResource(R.drawable.ic_call), contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Text("FloatCall", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }

                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(22.dp)) {
                    Column(Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(48.dp).background(heroColor.copy(alpha = 0.18f), CircleShape), contentAlignment = Alignment.Center) {
                                Icon(painter = painterResource(R.drawable.ic_shield), contentDescription = null, tint = heroColor, modifier = Modifier.size(26.dp))
                            }
                            Spacer(Modifier.width(14.dp))
                            Column {
                                Text(stringResource(heroTitle), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                                Text(stringResource(R.string.hero_progress, done, 4), color = Muted, fontSize = 13.sp)
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        LinearProgressIndicator(
                            progress = { done / 4f },
                            modifier = Modifier.fillMaxWidth().height(6.dp),
                            color = heroColor,
                            trackColor = Color(0xFF26354D)
                        )
                    }
                }

                if (next != null) {
                    Button(
                        onClick = next.second,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) { Text(stringResource(R.string.cta_next, stringResource(next.first)), fontWeight = FontWeight.SemiBold) }
                }

                if (Build.VERSION.SDK_INT >= 33 && !notif) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF2B2417)),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            Text(stringResource(R.string.restricted_title), color = Warn, fontWeight = FontWeight.SemiBold)
                            Text(stringResource(R.string.restricted_desc), fontSize = 13.sp, color = Muted)
                            TextButton(onClick = appInfo) { Text(stringResource(R.string.open_app_info)) }
                        }
                    }
                }

                Step(R.drawable.ic_layers, stringResource(R.string.step1_title), stringResource(R.string.step1_desc), stringResource(R.string.tag_required), overlay, overlayGo)
                Step(R.drawable.ic_bell, stringResource(R.string.step2_title), stringResource(R.string.step2_desc), stringResource(R.string.tag_required), notif, notifGo)
                Step(R.drawable.ic_split, stringResource(R.string.step3_title), stringResource(R.string.step3_desc), stringResource(R.string.tag_optional), access, accessGo)
                Step(R.drawable.ic_battery, stringResource(R.string.step4_title), stringResource(R.string.step4_desc), stringResource(R.string.tag_optional), battery, batteryGo)

                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(20.dp)) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.active_title), color = Color.White, fontWeight = FontWeight.SemiBold)
                            Text(stringResource(R.string.active_desc), fontSize = 13.sp, color = Muted)
                        }
                        Switch(checked = active, onCheckedChange = {
                            active = it
                            Prefs.setEnabled(c, it)
                            if (!it) { Bubble.hide(c); previewOn = false }
                        })
                    }
                }

                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(20.dp)) {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(painter = painterResource(R.drawable.ic_shield), contentDescription = null, tint = Good, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.safety_title), color = Color.White, fontWeight = FontWeight.SemiBold)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(stringResource(R.string.safety_body), fontSize = 13.sp, color = Muted, lineHeight = 20.sp)
                        TextButton(onClick = appInfo) { Text(stringResource(R.string.safety_review)) }
                    }
                }

                OutlinedButton(
                    onClick = {
                        if (previewOn) {
                            Bubble.hide(c); previewOn = false
                        } else if (!overlay) {
                            Toast.makeText(c, R.string.preview_need_overlay, Toast.LENGTH_SHORT).show()
                        } else {
                            Bubble.show(c, Bubble.previewInfo(c)); previewOn = true
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(16.dp)
                ) { Text(stringResource(if (previewOn) R.string.preview_hide else R.string.preview_show)) }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text(stringResource(R.string.how_title), color = Color.White, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(6.dp))
                        Text(stringResource(R.string.how_desc), fontSize = 13.sp, color = Muted, lineHeight = 20.sp)
                    }
                }

                SettingsCard(c)
            }
        }
    }
}

@Composable
fun SettingsCard(c: Context) {
    var scale by remember { mutableFloatStateOf(Prefs.scale(c)) }
    var alpha by remember { mutableFloatStateOf(Prefs.alpha(c)) }
    var autoHide by remember { mutableStateOf(Prefs.autoHide(c)) }
    var haptics by remember { mutableStateOf(Prefs.haptics(c)) }
    var splitOpens by remember { mutableStateOf(Prefs.splitOpensCall(c)) }
    var startExpanded by remember { mutableStateOf(Prefs.startExpanded(c)) }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(stringResource(R.string.settings_title), color = Color.White, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))

            Text("${stringResource(R.string.set_size)}: ${(scale * 100).toInt()}%", color = Muted, fontSize = 13.sp)
            Slider(
                value = scale,
                onValueChange = { scale = it },
                onValueChangeFinished = { Prefs.setScale(c, scale); Bubble.rebuild(c) },
                valueRange = 0.8f..1.4f
            )
            Text("${stringResource(R.string.set_opacity)}: ${(alpha * 100).toInt()}%", color = Muted, fontSize = 13.sp)
            Slider(
                value = alpha,
                onValueChange = { alpha = it },
                onValueChangeFinished = { Prefs.setAlpha(c, alpha); Bubble.rebuild(c) },
                valueRange = 0.4f..1f
            )

            SwitchRow(stringResource(R.string.set_auto_hide), autoHide) { autoHide = it; Prefs.setAutoHide(c, it) }
            SwitchRow(stringResource(R.string.set_haptics), haptics) { haptics = it; Prefs.setHaptics(c, it) }
            SwitchRow(stringResource(R.string.set_split_opens), splitOpens) { splitOpens = it; Prefs.setSplitOpensCall(c, it) }
            SwitchRow(stringResource(R.string.set_start_expanded), startExpanded) { startExpanded = it; Prefs.setStartExpanded(c, it) }

            TextButton(onClick = { Prefs.resetPos(c); Bubble.rebuild(c) }) { Text(stringResource(R.string.reset_pos)) }
        }
    }
}

@Composable
fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun Step(icon: Int, title: String, desc: String, tag: String, done: Boolean, onClick: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(20.dp)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(40.dp).background(if (done) Good else Color(0xFF26354D), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(if (done) R.drawable.ic_check else icon),
                    contentDescription = null,
                    tint = if (done) Ink else Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = Color.White, fontWeight = FontWeight.SemiBold)
                Text(tag, fontSize = 11.sp, color = if (done) Good else Accent, fontWeight = FontWeight.Medium)
                Text(desc, fontSize = 13.sp, color = Muted)
            }
            if (!done) TextButton(onClick = onClick) { Text(stringResource(R.string.enable)) }
        }
    }
}
