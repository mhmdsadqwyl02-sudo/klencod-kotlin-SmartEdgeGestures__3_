package com.smartedge.gestures.ui

import android.content.Intent
import android.provider.Settings as AndroidSettings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.smartedge.gestures.GestureAccessibilityService
import com.smartedge.gestures.SettingsViewModel

@Composable
fun HomeScreen(vm: SettingsViewModel, go: (String) -> Unit) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    var running by remember { mutableStateOf(GestureAccessibilityService.isEnabled(ctx)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { running = GestureAccessibilityService.isEnabled(ctx) }
    val openAccessibility = {
        ctx.startActivity(Intent(AndroidSettings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    Screen(title = "", onBack = null) {
        // ---- header (title on the start side, framed icon at the end, as in the designs)
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            ThemedBox(Modifier.size(68.dp), radius = 18.dp) {
                Box(Modifier.size(68.dp), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.PhoneAndroid, null, tint = p.gold, modifier = Modifier.size(36.dp))
                }
            }
            Column(Modifier.weight(1f)) {
                Text(tr("التحكم الذكي بالإيماءات", "Smart gesture control"), color = p.title, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
                Text("Smart Edge Gestures", color = p.title, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                Muted(tr("تحكم بيد واحدة ... بكل سهولة واحتراف", "One-handed control, simple and professional"))
            }
        }

        // ---- service status
        ThemedBox(Modifier.fillMaxWidth(), radius = 18.dp) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(12.dp).background(if (running) Color(0xFF22C55E) else Color(0xFFEF4444), CircleShape))
                    Text(if (running) tr("الخدمة مفعّلة", "Service is on") else tr("الخدمة متوقفة", "Service is off"),
                        Modifier.weight(1f).padding(horizontal = 10.dp), fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Switch(checked = running, onCheckedChange = { openAccessibility() })
                }
                if (!running) Muted(tr("اضغط المفتاح وفعّل Smart Edge Gestures من إعدادات إمكانية الوصول.",
                    "Flip the switch and enable Smart Edge Gestures in Accessibility settings."))
            }
        }

        // ---- big tiles (same visual order in both languages: left handle on the left)
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    BigTile(Icons.AutoMirrored.Filled.ArrowBack, p.accent, tr("القبضة اليسرى", "Left handle"), Modifier.weight(1f)) { go("left") }
                    BigTile(Icons.AutoMirrored.Filled.ArrowForward, p.accent, tr("القبضة اليمنى", "Right handle"), Modifier.weight(1f)) { go("right") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    BigTile(Icons.Filled.GridView, p.gold, tr("المشغّل السريع", "Quick launcher"), Modifier.weight(1f)) { go("launcher") }
                    BigTile(Icons.Filled.FiberManualRecord, Color(0xFFEF4444), tr("مسجّل الشاشة", "Screen recorder"), Modifier.weight(1f)) { go("recorder") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    BigTile(Icons.Filled.CloudUpload, p.gold, tr("النسخ الاحتياطي", "Backup"), Modifier.weight(1f)) { go("backup") }
                    BigTile(Icons.Filled.Settings, p.gold, tr("الإعدادات", "Settings"), Modifier.weight(1f)) { go("general") }
                }
            }
        }

        ThemedBox(Modifier.fillMaxWidth(), radius = 16.dp, onClick = { go("help") }) {
            Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Text(tr("المساعدة", "Help"), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Icon(Icons.AutoMirrored.Filled.HelpOutline, null, Modifier.padding(horizontal = 8.dp), tint = p.gold)
            }
        }
        Row(Modifier.fillMaxWidth().clickable { go("permissions") }.padding(8.dp), horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Security, null, tint = p.gold, modifier = Modifier.size(18.dp))
            Text(tr("  الأذونات والأمان", "  Permissions & privacy"), color = p.muted, fontSize = 13.sp)
        }
    }
}

@Composable
private fun BigTile(icon: ImageVector, tint: Color, label: String, modifier: Modifier, onClick: () -> Unit) {
    ThemedBox(modifier.height(118.dp), radius = 20.dp, onClick = onClick) {
        Column(Modifier.fillMaxWidth().height(118.dp).padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(38.dp))
            Text(label, Modifier.padding(top = 8.dp), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
    }
}
