package com.kharcha.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

@Composable
fun App(vm: AppViewModel, onBiometric: () -> Unit) {
    val k = K
    Box(Modifier.fillMaxSize().background(k.ground)) {
        when (vm.screen) {
            Screen.Setup -> SetupScreen(vm)
            Screen.Lock -> LockScreen(vm, onBiometric)
            Screen.Home -> HomeScreen(vm)
            Screen.Insights -> InsightsScreen(vm)
        }
        ToastHost(vm, Modifier.align(Alignment.TopCenter))
    }

    if (vm.offerBiometric) {
        AlertDialog(
            onDismissRequest = { vm.answerBiometricOffer(false) },
            containerColor = k.card,
            title = { Text("Unlock with fingerprint or face?", style = jakarta(18.sp, FontWeight.ExtraBold, k.ink)) },
            text = { Text("Next time you can skip typing your PIN.", style = jakarta(14.sp, FontWeight.Medium, k.sub2)) },
            confirmButton = {
                TextButton(onClick = { vm.answerBiometricOffer(true) }) { Text("Turn on", style = jakarta(15.sp, FontWeight.Bold, k.violetText)) }
            },
            dismissButton = {
                TextButton(onClick = { vm.answerBiometricOffer(false) }) { Text("Not now", style = jakarta(15.sp, FontWeight.Bold, k.sub)) }
            },
        )
    }
}

@Composable
private fun ToastHost(vm: AppViewModel, modifier: Modifier) {
    val toast = vm.toast ?: return
    val k = K
    LaunchedEffect(toast) {
        delay(if (toast.action != null) 5000 else 3000)
        if (vm.toast == toast) vm.toast = null
    }
    Row(
        modifier
            .statusBarsPadding()
            .padding(top = 64.dp, start = 16.dp, end = 16.dp)
            .widthIn(max = 420.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(k.ink)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(toast.text, style = jakarta(14.sp, FontWeight.SemiBold, k.card), modifier = Modifier.weight(1f, fill = false))
        if (toast.actionLabel != null && toast.action != null) {
            Spacer(Modifier.width(16.dp))
            Text(
                toast.actionLabel,
                style = jakarta(14.sp, FontWeight.ExtraBold, if (k.dark) k.violet else k.pastColumn),
                modifier = Modifier.clickable {
                    vm.toast = null
                    toast.action.invoke()
                }.padding(4.dp),
            )
        }
    }
}
