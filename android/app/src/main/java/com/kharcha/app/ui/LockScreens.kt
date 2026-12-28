package com.kharcha.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

private enum class SetupStep { Create, Confirm }

@Composable
fun SetupScreen(vm: AppViewModel) {
    if (vm.setupBioOffer) {
        BiometricOffer(vm)
        return
    }
    val k = K
    var step by rememberSaveable { mutableStateOf(SetupStep.Create) }
    var first by remember { mutableStateOf("") }
    var entry by remember { mutableStateOf("") }
    val shake = remember { Animatable(0f) }
    val haptics = rememberHaptics()

    // Confirm step can't survive process death without the first PIN.
    if (step == SetupStep.Confirm && first.isEmpty() && !vm.setupExisting) step = SetupStep.Create

    LaunchedEffect(vm.setupErrorTick) {
        if (vm.setupErrorTick == 0) return@LaunchedEffect
        haptics.reject()
        shake.shake()
        entry = ""
    }

    LaunchedEffect(entry) {
        if (entry.length < 6) return@LaunchedEffect
        delay(140)
        when {
            vm.setupExisting -> vm.register(entry)
            step == SetupStep.Create -> {
                first = entry
                entry = ""
                step = SetupStep.Confirm
            }
            entry == first -> vm.register(entry)
            else -> vm.setupMismatch()
        }
    }

    fun press(d: Char) {
        if (vm.busy || entry.length >= 6) return
        if (entry.isEmpty()) vm.clearSetupError()
        entry += d
    }

    fun startOver() {
        first = ""
        entry = ""
        step = SetupStep.Create
        vm.clearSetupError()
    }

    val (title, subtitle) = when {
        vm.setupExisting -> "Enter your PIN" to "Your account already has a PIN. Use it to add this phone."
        step == SetupStep.Create -> "Create your PIN" to "6 digits to unlock kharcha on this phone."
        else -> "Confirm your PIN" to "Type the same 6 digits again."
    }

    Column(
        Modifier.fillMaxSize().background(k.ground).systemBarsPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(1f))
        Wordmark(28)
        Spacer(Modifier.height(24.dp))
        if (!vm.setupExisting) {
            StepBar(if (step == SetupStep.Create) 0 else 1)
            Spacer(Modifier.height(20.dp))
        }
        Text(title, style = jakarta(24.sp, FontWeight.ExtraBold, k.ink, -0.02f))
        Spacer(Modifier.height(8.dp))
        Text(
            subtitle,
            style = jakarta(14.sp, FontWeight.Medium, k.sub2),
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 280.dp),
        )
        Spacer(Modifier.height(24.dp))
        PinDots(entry.length, Modifier.offset { IntOffset(shake.value.dp.roundToPx(), 0) })
        Spacer(Modifier.height(16.dp))
        Text(
            vm.setupError ?: if (vm.busy) "Setting up…" else " ",
            style = jakarta(14.sp, FontWeight.SemiBold, if (vm.setupError != null) k.warnInk else k.sub),
            textAlign = TextAlign.Center,
        )
        if (step == SetupStep.Confirm && !vm.setupExisting && !vm.busy) {
            Text(
                "Start over",
                style = jakarta(14.sp, FontWeight.Bold, k.violetText),
                modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button) { startOver() }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
        Spacer(Modifier.weight(1f))
        PinPad(
            onDigit = ::press,
            onDelete = { if (entry.isNotEmpty() && !vm.busy) entry = entry.dropLast(1) },
        )
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun StepBar(active: Int) {
    val k = K
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(2) { i ->
            val color by animateColorAsState(if (i <= active) k.violet else k.track, label = "step")
            Box(Modifier.width(28.dp).height(5.dp).clip(CircleShape).background(color))
        }
    }
}

@Composable
private fun BiometricOffer(vm: AppViewModel) {
    val k = K
    Column(
        Modifier.fillMaxSize().background(k.ground).systemBarsPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(1f))
        Box(
            Modifier.size(112.dp).clip(CircleShape).background(Brush.linearGradient(listOf(k.circleA, k.circleB))),
            contentAlignment = Alignment.Center,
        ) { Icon(KIcons.Fingerprint, null, Modifier.size(52.dp), tint = Color.White) }
        Spacer(Modifier.height(28.dp))
        Text("You're all set", style = jakarta(24.sp, FontWeight.ExtraBold, k.ink, -0.02f))
        Spacer(Modifier.height(8.dp))
        Text(
            "Unlock with your fingerprint or face next time instead of typing your PIN.",
            style = jakarta(15.sp, FontWeight.Medium, k.sub2),
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 300.dp),
        )
        Spacer(Modifier.weight(1f))
        Column(Modifier.widthIn(max = 360.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            PrimaryButton("Turn on fingerprint / face", onClick = { vm.answerSetupBiometric(true) }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            Text(
                "Not now",
                style = jakarta(15.sp, FontWeight.Bold, k.sub),
                modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button) { vm.answerSetupBiometric(false) }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            )
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
fun LockScreen(vm: AppViewModel, onBiometric: () -> Unit) {
    val k = K
    var pin by remember { mutableStateOf("") }
    val shake = remember { Animatable(0f) }
    val haptics = rememberHaptics()

    LaunchedEffect(Unit) {
        vm.warmUp()
        if (vm.biometricReady) onBiometric()
    }
    LaunchedEffect(vm.lockError) {
        if (vm.lockError != null) {
            pin = ""
            haptics.reject()
            shake.shake()
        }
    }

    fun press(d: Char) {
        if (vm.busy || pin.length >= 6) return
        pin += d
        if (pin.length == 6) vm.unlockWithPin(pin)
    }

    Column(
        Modifier.fillMaxSize().background(k.ground).systemBarsPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(1f))
        Wordmark(28)
        Spacer(Modifier.height(28.dp))
        Text("Enter your PIN", style = jakarta(20.sp, FontWeight.ExtraBold, k.ink))
        Spacer(Modifier.height(20.dp))
        PinDots(pin.length, Modifier.offset { IntOffset(shake.value.dp.roundToPx(), 0) })
        Spacer(Modifier.height(16.dp))
        Text(
            vm.lockError ?: if (vm.busy) "Unlocking…" else " ",
            style = jakarta(14.sp, FontWeight.SemiBold, if (vm.lockError != null) k.warnInk else k.sub),
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.weight(1f))
        PinPad(
            onDigit = ::press,
            onDelete = { if (pin.isNotEmpty()) pin = pin.dropLast(1) },
            left = if (vm.biometricReady) ({ PadIcon(KIcons.Fingerprint, "Unlock with fingerprint or face", onBiometric) }) else null,
        )
        Spacer(Modifier.height(24.dp))
    }
}

private suspend fun Animatable<Float, *>.shake() {
    animateTo(0f, keyframes {
        durationMillis = 420
        -16f at 50
        16f at 110
        -12f at 170
        12f at 230
        -6f at 300
        6f at 360
    })
}

@Composable
private fun PinDots(filled: Int, modifier: Modifier = Modifier) {
    val k = K
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        repeat(6) { i ->
            val on = i < filled
            val fill by animateColorAsState(if (on) k.violet else k.card, label = "dot")
            val edge by animateColorAsState(if (on) k.violet else k.dashed, label = "dotEdge")
            Box(Modifier.size(14.dp).clip(CircleShape).background(fill).border(1.5.dp, edge, CircleShape))
        }
    }
}

@Composable
private fun PinPad(onDigit: (Char) -> Unit, onDelete: () -> Unit, left: (@Composable () -> Unit)? = null) {
    val haptics = rememberHaptics()
    Column(Modifier.widthIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        listOf("123", "456", "789").forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                row.forEach { d -> PadKey(d.toString()) { haptics.tap(); onDigit(d) } }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            if (left != null) left() else Spacer(Modifier.size(72.dp))
            PadKey("0") { haptics.tap(); onDigit('0') }
            PadIcon(KIcons.Backspace, "Delete digit") { haptics.tap(); onDelete() }
        }
    }
}

@Composable
private fun PadKey(label: String, onClick: () -> Unit) {
    val k = K
    Box(
        Modifier.size(72.dp).clip(CircleShape).background(k.card).border(1.dp, k.line, CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(label, style = jakarta(26.sp, FontWeight.Bold, k.ink)) }
}

@Composable
private fun PadIcon(icon: ImageVector, description: String, onClick: () -> Unit) {
    val k = K
    Box(
        Modifier.size(72.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, description, Modifier.size(28.dp), tint = k.violetText) }
}
