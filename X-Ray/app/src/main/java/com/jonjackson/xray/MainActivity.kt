// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.xray

import android.app.KeyguardManager
import android.content.Intent
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.CancellationSignal
import android.os.SystemClock
import android.view.WindowManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.jonjackson.xray.ui.Root

class MainActivity : ComponentActivity() {
    /** A file handed to us by another app (file manager "Open with", or Share). */
    val incoming = mutableStateOf<Uri?>(null)

    /** A store link shared into X-Ray, or an app a notification asked to open. */
    val incomingText = mutableStateOf<String?>(null)
    val openApp = mutableStateOf<String?>(null)

    /** True while the optional app lock is covering the screen. */
    val locked = mutableStateOf(false)
    private var lockOn = false
    private var lockAfterMs = 0L
    private val app get() = application as XrayApp

    /** Called by the UI whenever the lock setting changes. */
    fun applyLock(enabled: Boolean, afterSeconds: Int) {
        lockOn = enabled; lockAfterMs = afterSeconds * 1000L
        // Mirrored to plain preferences so the next start can lock before the first frame is drawn.
        getSharedPreferences(LOCK_PREFS, MODE_PRIVATE).edit().putBoolean("on", enabled).putInt("after", afterSeconds).apply()
        if (enabled) window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        if (enabled && !app.unlocked) locked.value = true
        if (!enabled) { locked.value = false; app.unlocked = true }
    }

    override fun onStart() {
        super.onStart()
        if (lockOn && app.hiddenAt > 0 && SystemClock.elapsedRealtime() - app.hiddenAt >= lockAfterMs) { app.unlocked = false; locked.value = true }
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) app.hiddenAt = SystemClock.elapsedRealtime()
    }

    fun canLock(): Boolean = (getSystemService(KEYGUARD_SERVICE) as KeyguardManager).isDeviceSecure

    /** Shows the phone's own fingerprint / face / screen-lock prompt. */
    fun authenticate(title: String = "Unlock X-Ray", onResult: (Boolean) -> Unit) {
        val b = BiometricPrompt.Builder(this).setTitle(title).setSubtitle("Use your fingerprint, face or screen lock")
        if (Build.VERSION.SDK_INT >= 30) b.setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL)
        else @Suppress("DEPRECATION") b.setDeviceCredentialAllowed(true)
        runCatching {
            b.build().authenticate(CancellationSignal(), mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) { onResult(true) }
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) { onResult(false) }
            })
        }.onFailure { onResult(false) }
    }

    fun unlock() { app.unlocked = true; locked.value = false }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Locked and hidden from screenshots and the recents preview from the very first frame.
        getSharedPreferences(LOCK_PREFS, MODE_PRIVATE).let { p ->
            if (p.getBoolean("on", false)) {
                lockOn = true; lockAfterMs = p.getInt("after", 0) * 1000L
                window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
                if (!app.unlocked) locked.value = true
            }
        }
        if (savedInstanceState == null) { incoming.value = intent.fileUri(); incomingText.value = intent.sharedText(); openApp.value = intent.getStringExtra(EXTRA_OPEN) }
        setContent { Root(this) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.fileUri()?.let { incoming.value = it }
        intent.sharedText()?.let { incomingText.value = it }
        intent.getStringExtra(EXTRA_OPEN)?.let { openApp.value = it }
    }

    fun applyBars(dark: Boolean) {
        val style = if (dark) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(style, style)
    }

    private fun Intent.sharedText(): String? = if (action == Intent.ACTION_SEND && type == "text/plain") getStringExtra(Intent.EXTRA_TEXT) else null

    override fun onResume() {
        super.onResume()
        resumed.value = resumed.value + 1
    }

    /** Goes up each time X-Ray comes back on screen, so lists and settings can refresh. */
    val resumed = mutableStateOf(0)

    companion object { const val EXTRA_OPEN = "open_app"; private const val LOCK_PREFS = "lock" }

    private fun Intent.fileUri(): Uri? = when (action) {
        Intent.ACTION_VIEW -> data
        Intent.ACTION_SEND -> if (type == "text/plain") null else if (Build.VERSION.SDK_INT >= 33) getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        else @Suppress("DEPRECATION") getParcelableExtra(Intent.EXTRA_STREAM)
        else -> null
    }
}
