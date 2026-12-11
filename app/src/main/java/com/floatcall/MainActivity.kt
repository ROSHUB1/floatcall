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
    val ready = overlay && notif
    var previewOn by remember { mutableStateOf(Bubble.isPreview()) }

    fun open(i: Intent) { try { c.startActivity(i) } catch (e: Exception) { } }

    MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFF6C8CFF), surface = Color(0xFF182234))) {
        Surface(Modifier.fillMaxSize(), color = Color(0xFF0E1420)) {
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp)
                    .padding(top = 56.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("FloatCall", fontSize = 32.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Text(
                    stringResource(if (ready) R.string.tagline_ready else R.string.tagline_setup),
                    color = if (ready) Color(0xFF3DDC97) else Muted
                )

                if (Build.VERSION.SDK_INT >= 33 && !notif) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF2B2417)),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            Text(stringResource(R.string.restricted_title), color = Color(0xFFFFC857), fontWeight = FontWeight.SemiBold)
                            Text(stringResource(R.string.restricted_desc), fontSize = 13.sp, color = Muted)
                            TextButton(onClick = {
                                open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${c.packageName}")))
                            }) { Text(stringResource(R.string.open_app_info)) }
                        }
                    }
                }

                Step(1, stringResource(R.string.step1_title), stringResource(R.string.step1_desc), overlay) {
                    open(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${c.packageName}")))
                }
                Step(2, stringResource(R.string.step2_title), stringResource(R.string.step2_desc), notif) {
                    open(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                }
                Step(3, stringResource(R.string.step3_title), stringResource(R.string.step3_desc), access) {
                    open(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }
                Step(4, stringResource(R.string.step4_title), stringResource(R.string.step4_desc), battery) {
                    open(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${c.packageName}")))
                }

                Button(
                    onClick = {
                        if (previewOn) {
                            Bubble.hide(c); previewOn = false
                        } else if (!overlay) {
                            Toast.makeText(c, R.string.preview_need_overlay, Toast.LENGTH_SHORT).show()
                        } else {
                            Bubble.show(c, Bubble.previewInfo(c)); previewOn = true
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(if (previewOn) R.string.preview_hide else R.string.preview_show)) }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text(stringResource(R.string.how_title), color = Color.White, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(6.dp))
                        Text(stringResource(R.string.how_desc), fontSize = 13.sp, color = Muted)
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
fun Step(n: Int, title: String, desc: String, done: Boolean, onClick: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(20.dp)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(36.dp).background(if (done) Color(0xFF3DDC97) else Color(0xFF2A3850), CircleShape),
                contentAlignment = Alignment.Center
            ) { Text(if (done) "✓" else "$n", color = if (done) Color.Black else Color.White, fontWeight = FontWeight.Bold) }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = Color.White, fontWeight = FontWeight.SemiBold)
                Text(desc, fontSize = 13.sp, color = Muted)
            }
            if (!done) TextButton(onClick = onClick) { Text(stringResource(R.string.enable)) }
        }
    }
}
