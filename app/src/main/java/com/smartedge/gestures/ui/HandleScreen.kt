package com.smartedge.gestures.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.smartedge.gestures.SettingsViewModel

private val SWATCHES = listOf(
    0xFF2F7BFF, 0xFFA855F7, 0xFF22C55E, 0xFFEC4899, 0xFFE8B849, 0xFF06B6D4, 0xFFEF4444, 0xFFFFFFFF,
).map { it.toInt() }

/** Everything about one edge handle: preview, its six gesture actions, size/response sliders and colour. */
@Composable
fun HandleScreen(vm: SettingsViewModel, left: Boolean, onBack: () -> Unit) {
    val s = vm.s
    val h = if (left) s.left else s.right
    var advanced by remember { mutableStateOf(false) }

    Screen(if (left) tr("القبضة اليسرى", "Left handle") else tr("القبضة اليمنى", "Right handle"), onBack) {
        // phone preview
        Row(Modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center) {
            Box(
                Modifier.width(120.dp).height(190.dp)
                    .background(Brush.verticalGradient(listOf(Color(0xFF0B1B44), Color(0xFF1B2F6B))), RoundedCornerShape(22.dp))
                    .border(2.dp, Color(0x66FFFFFF), RoundedCornerShape(22.dp))
            ) {
                val barH = (190 * h.length / 100).dp
                val top = (190 * h.position / 100 - 190 * h.length / 200).dp.coerceAtLeast(0.dp)
                Box(
                    Modifier.align(if (left) Alignment.TopStart else Alignment.TopEnd)
                        .offset(y = top).padding(horizontal = 2.dp)
                        .width((h.width / 2.5f).dp.coerceAtLeast(4.dp)).height(barH)
                        .background(Color(h.color).copy(alpha = if (h.indicator) h.opacity / 100f else 0.15f), RoundedCornerShape(6.dp))
                )
            }
        }

        Panel(tr("الإيماءات", "Gestures")) {
            Muted(tr("اضغط على أي إيماءة لاختيار الإجراء الذي تنفّذه هذه القبضة.", "Tap a gesture to choose what this handle does."))
            GestureRows(vm, left)
        }

        Panel(tr("المنطقة والاستجابة", "Area & response")) {
            SliderRow(tr("عرض المنطقة", "Zone width"), h.width, 8..40, " dp") { v -> vm.handle(left) { it.copy(width = v) } }
            SliderRow(tr("الشفافية", "Opacity"), h.opacity, 10..100, "%") { v -> vm.handle(left) { it.copy(opacity = v) } }
            SliderRow(tr("الحساسية", "Sensitivity"), h.sensitivity, 0..100, "%") { v -> vm.handle(left) { it.copy(sensitivity = v) } }
            ColorDots(SWATCHES, h.color) { c ->
                // colour is always per-handle, even when "unify" is on
                vm.update { st -> if (left) st.copy(left = st.left.copy(color = c)) else st.copy(right = st.right.copy(color = c)) }
            }
        }

        OutlinedButton(onClick = { advanced = !advanced }, modifier = Modifier.fillMaxWidth()) {
            Text(if (advanced) tr("إخفاء الإعدادات المتقدمة", "Hide advanced settings") else tr("إعدادات متقدمة", "Advanced settings"))
        }
        if (advanced) {
            Panel {
                SwitchRow(tr("تفعيل القبضة", "Enable handle"), h.enabled) { v -> vm.handle(left) { it.copy(enabled = v) } }
                SwitchRow(tr("توحيد القبضتين", "Unify both handles"), s.unify,
                    sub = tr("أي تعديل يطبّق على اليمين واليسار (اللون يبقى منفصلاً)", "Changes apply to both handles (colour stays separate)")) { v ->
                    vm.update { it.copy(unify = v) }
                }
                SliderRow(tr("الطول", "Zone length"), h.length, 10..80, "%") { v -> vm.handle(left) { it.copy(length = v) } }
                SliderRow(tr("الموضع (الارتفاع)", "Position (height)"), h.position, 10..90, "%") { v -> vm.handle(left) { it.copy(position = v) } }
                SliderRow(tr("قوة الاهتزاز", "Haptic strength"), h.haptic, 0..3) { v -> vm.handle(left) { it.copy(haptic = v) } }
                SwitchRow(tr("السحب الطويل", "Long swipe"), h.longSwipe) { v -> vm.handle(left) { it.copy(longSwipe = v) } }
                SwitchRow(tr("السحب القطري", "Diagonal swipes"), h.diagonal) { v -> vm.handle(left) { it.copy(diagonal = v) } }
                SwitchRow(tr("إظهار المؤشر", "Show indicator"), h.indicator,
                    sub = tr("عند الإيقاف تبقى المنطقة تعمل لكنها شفافة", "When off the zone still works but is invisible")) { v ->
                    vm.handle(left) { it.copy(indicator = v) }
                }
            }
        }
        Muted(tr("تُحفظ التغييرات فوراً وتُطبّق على الخدمة خلال لحظات.", "Changes are saved immediately and applied to the service within a moment."))
    }
}
