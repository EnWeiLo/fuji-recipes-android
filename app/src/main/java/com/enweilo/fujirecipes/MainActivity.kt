package com.enweilo.fujirecipes

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.content.ContextCompat
import com.enweilo.fujirecipes.ui.App

class MainActivity : ComponentActivity() {

    private val controller get() = (application as FujiApp).controller

    private val detachReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            controller.onUsbDetached()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ContextCompat.registerReceiver(
            this, detachReceiver, IntentFilter(UsbManager.ACTION_USB_DEVICE_DETACHED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        if (savedInstanceState == null && intent?.action == UsbManager.ACTION_USB_DEVICE_ATTACHED) {
            controller.onUsbAttached()
        }
        if (savedInstanceState == null) handleShare(intent)
        setContent {
            val c = controller
            BackHandler(enabled = c.stack.isNotEmpty() || c.tab != Tab.Recipes) { c.back() }
            App(c)
        }
    }

    override fun onStart() {
        super.onStart()
        controller.onForeground()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == UsbManager.ACTION_USB_DEVICE_ATTACHED) controller.onUsbAttached()
        handleShare(intent)
    }

    /** Recipe text shared from another app. */
    private fun handleShare(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return
        val text = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return
        controller.importSharedText(text)
    }

    /** Coming back to the app: look for recipe text on the clipboard (Android only allows this while focused). */
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            getSystemService(android.content.ClipboardManager::class.java)?.let { controller.checkClipboard(it) }
        }
    }

    override fun onDestroy() {
        unregisterReceiver(detachReceiver)
        super.onDestroy()
    }
}
