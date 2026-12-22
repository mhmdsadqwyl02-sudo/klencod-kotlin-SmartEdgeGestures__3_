package com.smartedge.gestures.ui

import android.Manifest
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import android.widget.Toast
import com.smartedge.gestures.GestureAccessibilityService
import com.smartedge.gestures.SettingsViewModel
import com.smartedge.gestures.data.Settings
import com.smartedge.gestures.data.SettingsStore

// ------------------------------------------------------------------ General

@Composable
fun GeneralScreen(vm: SettingsViewModel, onBack: () -> Unit) {
    val s = vm.s
    Screen(tr("إعدادات التطبيق", "App settings"), onBack) {
        Panel(tr("اللغة", "Language")) {
            ChipRow(listOf("ar" to "العربية", "en" to "English"), s.lang) { v -> vm.update { it.copy(lang = v) } }
        }
        Panel(tr("الثيم", "Theme")) {
            Muted(tr("اختر مظهر التطبيق. يتغير فوراً.", "Pick the app look. It changes instantly."))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PALETTES.forEach { pal ->
                    ThemeCard(pal, pal.id == s.theme, if (s.ar) pal.ar else pal.en) { vm.update { it.copy(theme = pal.id) } }
                }
            }
        }
        Panel(tr("عام", "General")) {
            SwitchRow(tr("اهتزاز عند الإيماءات", "Haptics on gestures"), s.general.haptics) { v ->
                vm.update { it.copy(general = it.general.copy(haptics = v)) }
            }
            SwitchRow(tr("إخفاء التطبيق من الأخيرة", "Hide app from Recents"), s.general.hideFromRecents) { v ->
                vm.update { it.copy(general = it.general.copy(hideFromRecents = v)) }
            }
        }
        val ctx = LocalContext.current
        val version = remember {
            try { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "1.0.0" } catch (_: Throwable) { "1.0.0" }
        }
        Column(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(tr("إصدار التطبيق $version", "App version $version"), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text("جميع الحقوق محفوظة © Mohmed sadq waeel", fontSize = 12.sp, color = LocalPalette.current.muted)
        }
    }
}

fun applyHideFromRecents(ctx: Context, hide: Boolean) {
    try {
        (ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).appTasks.firstOrNull()?.setExcludeFromRecents(hide)
    } catch (_: Throwable) {}
}

@Composable
private fun ThemeCard(pal: AppPalette, selected: Boolean, name: String, onClick: () -> Unit) {
    Column(Modifier.width(84.dp).clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(84.dp, 116.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Brush.verticalGradient(listOf(pal.bgTop, pal.bgBottom)))
                .border(if (selected) 3.dp else 1.dp, if (selected) pal.gold else pal.borderA.copy(alpha = 0.5f), RoundedCornerShape(16.dp)),
        ) {
            Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(Modifier.fillMaxWidth().height(10.dp).background(pal.title, RoundedCornerShape(3.dp)))
                Box(Modifier.fillMaxWidth().height(20.dp).background(pal.card, RoundedCornerShape(6.dp)).border(1.dp, pal.borderA, RoundedCornerShape(6.dp)))
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(Modifier.weight(1f).height(24.dp).background(pal.card, RoundedCornerShape(6.dp)).border(1.dp, pal.borderA, RoundedCornerShape(6.dp)))
                    Box(Modifier.weight(1f).height(24.dp).background(pal.card, RoundedCornerShape(6.dp)).border(1.dp, pal.borderA, RoundedCornerShape(6.dp)))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(Modifier.weight(1f).height(24.dp).background(pal.card, RoundedCornerShape(6.dp)).border(1.dp, pal.borderA, RoundedCornerShape(6.dp)))
                    Box(Modifier.weight(1f).height(24.dp).background(pal.card, RoundedCornerShape(6.dp)).border(1.dp, pal.borderA, RoundedCornerShape(6.dp)))
                }
            }
            if (selected) Icon(Icons.Filled.Check, null, tint = pal.gold, modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp).size(18.dp))
        }
        Text(name, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp), maxLines = 1)
    }
}

// ------------------------------------------------------------------ Backup

@Composable
fun BackupScreen(vm: SettingsViewModel, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var confirmReset by remember { mutableStateOf(false) }

    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) {
            val ok = try {
                ctx.contentResolver.openOutputStream(uri)?.use { it.write(vm.s.toJson().toString(2).toByteArray()) } != null
            } catch (_: Throwable) { false }
            Toast.makeText(ctx, if (ok) tr0(vm.s, "تم التصدير", "Exported") else tr0(vm.s, "فشل التصدير", "Export failed"), Toast.LENGTH_SHORT).show()
        }
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            val parsed: Settings? = try {
                ctx.contentResolver.openInputStream(uri)?.use { SettingsStore.parse(it.readBytes().toString(Charsets.UTF_8)) }
            } catch (_: Throwable) { null }
            if (parsed != null) vm.replace(parsed)
            Toast.makeText(ctx, if (parsed != null) tr0(vm.s, "تم الاستيراد", "Imported") else tr0(vm.s, "ملف غير صالح", "Invalid file"), Toast.LENGTH_SHORT).show()
        }
    }

    Screen(tr("النسخ الاحتياطي", "Backup"), onBack) {
        Panel {
            Button(onClick = { export.launch("smart-edge-settings.json") }) { Text(tr("تصدير الإعدادات (JSON)", "Export settings (JSON)")) }
            OutlinedButton(onClick = { import.launch(arrayOf("application/json", "text/plain", "*/*")) }) { Text(tr("استيراد إعدادات", "Import settings")) }
            Muted(tr("يقبل الاستيراد أيضاً ملف JSON المُصدَّر من نموذج الويب.", "Import also accepts the JSON exported from the web prototype."))
        }
        Panel(tr("إعادة الضبط", "Reset")) {
            OutlinedButton(onClick = { confirmReset = true }) { Text(tr("استعادة الإعدادات الافتراضية", "Restore default settings")) }
        }
    }
    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text(tr("استعادة الإعدادات الافتراضية؟", "Restore defaults?")) },
            text = { Text(tr("ستُحذف كل تخصيصاتك.", "All your customizations will be removed.")) },
            confirmButton = { TextButton(onClick = { vm.replace(Settings(lang = vm.s.lang)); confirmReset = false }) { Text(tr("استعادة", "Restore")) } },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text(tr("إلغاء", "Cancel")) } },
        )
    }
}

private fun tr0(s: Settings, ar: String, en: String) = if (s.ar) ar else en

// ------------------------------------------------------------------ Permissions

@Composable
fun PermissionsScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    var tick by remember { mutableStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick++ }
    @Suppress("UNUSED_VARIABLE") val observeTick = tick

    val notif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { tick++ }
    val mic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { tick++ }

    fun has(p: String) = ctx.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED
    fun open(i: Intent) { try { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Throwable) {} }

    Screen(tr("الأذونات", "Permissions"), onBack) {
        Panel {
            PermRow(tr("خدمة إمكانية الوصول", "Accessibility service"),
                tr("ضرورية لرسم القبضتين وتنفيذ الإيماءات.", "Required to draw the handles and run gestures."),
                GestureAccessibilityService.isEnabled(ctx)) { open(Intent(AndroidSettings.ACTION_ACCESSIBILITY_SETTINGS)) }
            if (Build.VERSION.SDK_INT >= 33) {
                PermRow(tr("الإشعارات", "Notifications"),
                    tr("لإظهار إشعار التسجيل.", "To show the recording notification."),
                    has(Manifest.permission.POST_NOTIFICATIONS)) { notif.launch(Manifest.permission.POST_NOTIFICATIONS) }
            }
            PermRow(tr("الميكروفون", "Microphone"),
                tr("لتسجيل صوتك مع الشاشة (اختياري).", "To record your voice with the screen (optional)."),
                has(Manifest.permission.RECORD_AUDIO)) { mic.launch(Manifest.permission.RECORD_AUDIO) }
            PermRow(tr("العرض فوق التطبيقات", "Display over other apps"),
                tr("للزر العائم أثناء التسجيل إن لم تكن خدمة الإيماءات مفعّلة.", "For the floating recording button when the gesture service is off."),
                AndroidSettings.canDrawOverlays(ctx)) {
                open(Intent(AndroidSettings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}")))
            }
            PermRow(tr("الوصول إلى الإشعارات", "Notification access"),
                tr("اختياري: لإظهار اسم الأغنية في المشغّل السريع. لا تُقرأ الإشعارات.", "Optional: to show the track title in the quick launcher. Notifications are not read."),
                com.smartedge.gestures.panel.MediaHelper.listenerEnabled(ctx)) {
                open(Intent(AndroidSettings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
            PermRow(tr("تعديل إعدادات النظام", "Modify system settings"),
                tr("لشريط السطوع وتبديل التدوير في المشغّل (اختياري).", "For the brightness slider and rotation toggle in the launcher (optional)."),
                AndroidSettings.System.canWrite(ctx)) {
                open(Intent(AndroidSettings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${ctx.packageName}")))
            }
        }
        Muted(tr(
            "إذا كان خيار إمكانية الوصول رمادياً في أندرويد 13+، افتح «معلومات التطبيق» ثم القائمة (⋮) واختر «السماح بالإعدادات المقيّدة».",
            "On Android 13+, if the Accessibility option is greyed out, open App info, tap the ⋮ menu and choose “Allow restricted settings”."))
        OutlinedButton(onClick = {
            open(Intent(AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}")))
        }) { Text(tr("معلومات التطبيق", "App info")) }
    }
}

@Composable
private fun PermRow(title: String, sub: String, granted: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.foundation.layout.Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            Muted(sub)
        }
        if (granted) Icon(Icons.Filled.Check, null, tint = androidx.compose.ui.graphics.Color(0xFF22C55E))
        else Button(onClick = onClick) { Text(tr("منح", "Grant")) }
    }
}

// ------------------------------------------------------------------ Help

@Composable
fun HelpScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    Screen(tr("المساعدة", "Help"), onBack) {
        Panel(tr("البدء", "Getting started")) {
            Text(tr(
                "1) من الشاشة الرئيسية اضغط «تفعيل» وفعّل Smart Edge Gestures في إعدادات إمكانية الوصول.\n" +
                    "2) ستظهر قبضتان رفيعتان على حافتي الشاشة.\n" +
                    "3) اسحب القبضة نحو داخل الشاشة: قصير، طويل، للأعلى، للأسفل أو قطرياً.",
                "1) On the home screen tap “Enable” and turn on Smart Edge Gestures in Accessibility settings.\n" +
                    "2) Two thin handles appear on the screen edges.\n" +
                    "3) Swipe a handle inward: short, long, up, down or diagonal."), fontSize = 14.sp)
        }
        Panel(tr("الإيماءات الافتراضية", "Default gestures")) {
            Text(tr(
                "قصير: رجوع • طويل: الرئيسية • للأعلى: التطبيقات الأخيرة • للأسفل: الإشعارات • قطري للأعلى: المشغّل السريع • قطري للأسفل: مسجل الشاشة. يمكن تغيير كل ذلك من «تخصيص الإيماءات».",
                "Short: Back • Long: Home • Up: Recents • Down: Notifications • Diagonal up: Quick launcher • Diagonal down: Screen recorder. Change any of them in “Customize gestures”."), fontSize = 14.sp)
        }
        Panel(tr("إن تعارضت مع إيماءات النظام", "If it conflicts with system gestures")) {
            Text(tr(
                "قلّل عرض المنطقة أو طولها، أو انقل موضعها لأعلى/أسفل بعيداً عن منطقة الرجوع في النظام.",
                "Reduce the zone width or length, or move its position away from the system back-gesture area."), fontSize = 14.sp)
        }
        Panel(tr("التواصل", "Contact")) {
            Button(onClick = {
                val mail = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")).apply {
                    putExtra(Intent.EXTRA_EMAIL, arrayOf("mhmdsadqwyl02@gmail.com"))
                    putExtra(Intent.EXTRA_SUBJECT, "Smart Edge Gestures")
                }
                try { ctx.startActivity(mail.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                catch (_: Throwable) { Toast.makeText(ctx, "mhmdsadqwyl02@gmail.com", Toast.LENGTH_LONG).show() }
            }, modifier = Modifier.fillMaxWidth()) { Text(tr("التواصل مع المطور", "Contact the developer")) }
            Muted("mhmdsadqwyl02@gmail.com")
        }
        Panel(tr("الخصوصية", "Privacy")) {
            Text(tr(
                "لا يقرأ التطبيق محتوى الشاشة ولا يرسل أي بيانات خارج الجهاز، ولا يطلب إذن الإنترنت.",
                "The app does not read screen content, sends nothing off the device and does not request the Internet permission."), fontSize = 14.sp)
        }
    }
}
