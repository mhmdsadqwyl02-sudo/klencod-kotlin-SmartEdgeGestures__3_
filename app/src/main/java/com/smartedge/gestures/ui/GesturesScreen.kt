package com.smartedge.gestures.ui

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.smartedge.gestures.SettingsViewModel
import com.smartedge.gestures.data.ACTION_IDS
import com.smartedge.gestures.data.ACTION_LABEL
import com.smartedge.gestures.data.GESTURE_KEYS
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val GESTURE_LABEL = mapOf(
    "short" to ("سحب قصير للداخل" to "Short swipe inward"),
    "long" to ("سحب طويل للداخل" to "Long swipe inward"),
    "up" to ("سحب لأعلى" to "Swipe up"),
    "down" to ("سحب لأسفل" to "Swipe down"),
    "diagUp" to ("سحب قطري لأعلى" to "Diagonal swipe up"),
    "diagDown" to ("سحب قطري لأسفل" to "Diagonal swipe down"),
)

private data class AppInfo(val pkg: String, val label: String)

private fun launchableApps(c: Context): List<AppInfo> {
    val pm = c.packageManager
    val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return pm.queryIntentActivities(i, 0)
        .map { AppInfo(it.activityInfo.packageName, it.loadLabel(pm).toString()) }
        .distinctBy { it.pkg }
        .sortedBy { it.label.lowercase() }
}

/** The six swipe gestures of one handle; tap a row to choose its action (this lives inside each handle's screen). */
@Composable
fun GestureRows(vm: SettingsViewModel, left: Boolean) {
    val ar = vm.s.ar
    val ctx = LocalContext.current
    val h = if (left) vm.s.left else vm.s.right
    var chooseFor by remember { mutableStateOf<String?>(null) }
    var pickAppFor by remember { mutableStateOf<String?>(null) }

    GESTURE_KEYS.forEach { key ->
        val gl = GESTURE_LABEL.getValue(key).let { if (ar) it.first else it.second }
        val action = h.actions[key] ?: "none"
        var al = ACTION_LABEL[action]?.let { if (ar) it.first else it.second } ?: action
        if (action == "openApp") {
            h.apps[key]?.let { p ->
                al += " • " + (try { ctx.packageManager.getApplicationLabel(ctx.packageManager.getApplicationInfo(p, 0)).toString() } catch (_: Throwable) { p })
            }
        }
        ThemedBox(Modifier.fillMaxWidth(), radius = 16.dp, onClick = { chooseFor = key }) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(gl, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Text(al, color = LocalPalette.current.gold, fontSize = 12.sp)
                }
                Icon(if (ar) Icons.AutoMirrored.Filled.KeyboardArrowLeft else Icons.AutoMirrored.Filled.KeyboardArrowRight, null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }

    chooseFor?.let { key ->
        val options = ACTION_IDS
            .filter { !(it == "screenshot" || it == "lock") || Build.VERSION.SDK_INT >= 28 }
            .map { id -> id to ACTION_LABEL.getValue(id).let { if (ar) it.first else it.second } }
        val current = h.actions[key]
        AlertDialog(
            onDismissRequest = { chooseFor = null },
            confirmButton = { TextButton(onClick = { chooseFor = null }) { Text(tr("إغلاق", "Close")) } },
            title = { Text(GESTURE_LABEL.getValue(key).let { if (ar) it.first else it.second }) },
            text = {
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    items(options, key = { it.first }) { (id, label) ->
                        Row(Modifier.fillMaxWidth().clickable {
                            vm.handle(left) { it.copy(actions = it.actions + (key to id)) }
                            chooseFor = null
                            if (id == "openApp") pickAppFor = key
                        }.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(label, Modifier.weight(1f), fontSize = 15.sp)
                            if (id == current) Icon(Icons.Filled.Check, null, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            },
        )
    }

    pickAppFor?.let { key ->
        var apps by remember { mutableStateOf<List<AppInfo>?>(null) }
        LaunchedEffect(Unit) { apps = withContext(Dispatchers.IO) { launchableApps(ctx) } }
        AlertDialog(
            onDismissRequest = { pickAppFor = null },
            confirmButton = { TextButton(onClick = { pickAppFor = null }) { Text(tr("إغلاق", "Close")) } },
            title = { Text(tr("اختر التطبيق", "Choose app")) },
            text = {
                val list = apps
                if (list == null) Text(tr("جارٍ التحميل…", "Loading…"))
                else LazyColumn(Modifier.heightIn(max = 380.dp)) {
                    items(list, key = { it.pkg }) { a ->
                        Text(a.label, Modifier.fillMaxWidth().clickable {
                            vm.handle(left) { it.copy(apps = it.apps + (key to a.pkg)) }
                            pickAppFor = null
                        }.padding(vertical = 12.dp), fontSize = 15.sp)
                    }
                }
            },
        )
    }
}
