package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.navigation.ChartAppShell
import com.example.ui.viewmodel.MainViewModel
import com.example.widget.WidgetUpdater
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.MutableStateFlow

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    private val viewModel: MainViewModel by viewModels()
    private val pendingNavTarget = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingNavTarget.value = intent?.getStringExtra(EXTRA_NAV_TARGET)
        setContent {
            val navTarget by pendingNavTarget.collectAsStateWithLifecycle()
            ChartAppShell(
                viewModel = viewModel,
                deepLinkTarget = navTarget,
                onDeepLinkConsumed = { pendingNavTarget.value = null },
                onRequestBiometric = { onSuccess ->
                    authenticateWithBiometric(onSuccess)
                }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.getStringExtra(EXTRA_NAV_TARGET)?.let { target ->
            pendingNavTarget.value = target
        }
    }

    override fun onResume() {
        super.onResume()
        WidgetUpdater.triggerAsync(this)
    }

    private fun authenticateWithBiometric(onSuccess: () -> Unit) {
        val biometricManager = BiometricManager.from(this)
        val canAuth = biometricManager.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        )
        if (canAuth != BiometricManager.BIOMETRIC_SUCCESS) {
            viewModel.emitMessage("احراز هویت بیومتریک روی این دستگاه در دسترس نیست", isError = true)
            return
        }

        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    onSuccess()
                }
            }
        )
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("ورود به ترمینو (Termino)")
            .setSubtitle("احراز هویت برای باز کردن قفل برنامه")
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
            .build()
        prompt.authenticate(promptInfo)
    }

    companion object {
        const val EXTRA_NAV_TARGET = "extra_nav_target"
        const val NAV_TARGET_DASHBOARD = "dashboard"
        const val NAV_TARGET_EXAMS = "exams"
        const val NAV_TARGET_SCHEDULE = "schedule"
    }
}
