package com.kharcha.app

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.fragment.app.FragmentActivity
import com.kharcha.app.data.Biometrics
import com.kharcha.app.ui.App
import com.kharcha.app.ui.AppViewModel
import com.kharcha.app.ui.KharchaTheme

/** FragmentActivity so the system biometric prompt can attach to it. */
class MainActivity : FragmentActivity() {

    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KharchaTheme {
                App(vm, onBiometric = ::promptBiometric)
            }
        }
    }

    private fun promptBiometric() {
        if (!vm.biometricReady) return
        Biometrics.prompt(this, onSuccess = { vm.unlockWithBiometric() }, onFail = { /* stay on the PIN pad */ })
    }

    override fun onStart() {
        super.onStart()
        vm.onForeground()
    }

    override fun onStop() {
        super.onStop()
        vm.onBackground()
    }
}
