package com.spiroganas.whattoignore.engine

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import com.spiroganas.whattoignore.AppContainer
import com.spiroganas.whattoignore.BuildConfig
import com.spiroganas.whattoignore.WhatToIgnoreApp
import com.spiroganas.whattoignore.system.AndroidInstalledApps
import com.spiroganas.whattoignore.system.homeScreenPackages
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * The blocking engine's connection to Android. Watches which apps are on
 * screen and, in supported browsers, the address bar; hands what it sees to
 * [BlockingEngine]; and carries out blocks: "redirect, then cover" (project
 * plan, section 4.5). Nothing it reads is stored or leaves the device.
 */
class BlockerAccessibilityService : AccessibilityService() {
    private val handler = Handler(Looper.getMainLooper())
    private val throttle = EventThrottle(CHECK_INTERVAL_MILLIS)
    private val check = Runnable { runCheck() }

    private lateinit var container: AppContainer
    private var engine: BlockingEngine? = null

    @Volatile private var browserPackages: Set<String> = emptySet()

    @Volatile private var ignoredPackages: Set<String> = emptySet()

    private var receiverRegistered = false
    private val packageReceiver =
        object : BroadcastReceiver() {
            override fun onReceive(
                context: Context,
                intent: Intent,
            ) {
                refreshPackages()
            }
        }

    override fun onServiceConnected() {
        super.onServiceConnected()
        container = (application as WhatToIgnoreApp).container
        ignoredPackages = setOf(packageName, AndroidInstalledApps.SYSTEM_UI, AndroidInstalledApps.ANDROID_SYSTEM)
        engine =
            BlockingEngine(
                clock = container.clock,
                snapshot = { container.ruleSnapshots.snapshot.value },
                categorize = { BrowserRegistry.categorize(it, browserPackages) },
                ignoredPackages = { ignoredPackages },
                onAdapterMiss = { pkg ->
                    if (BuildConfig.DEBUG) Log.d(TAG, "Address bar of $pkg not found by view ID; used the heuristic")
                },
            )
        val filter =
            IntentFilter().apply {
                addAction(Intent.ACTION_PACKAGE_ADDED)
                addAction(Intent.ACTION_PACKAGE_REMOVED)
                addAction(Intent.ACTION_PACKAGE_CHANGED)
                addAction(Intent.ACTION_PACKAGE_REPLACED)
                addDataScheme("package")
            }
        registerReceiver(packageReceiver, filter, RECEIVER_NOT_EXPORTED)
        receiverRegistered = true
        refreshPackages()
        container.sweepNow()
        connected.value = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (engine == null) return
        val urgent = event.eventType != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
        val delay = throttle.onEvent(SystemClock.uptimeMillis(), urgent) ?: return
        handler.removeCallbacks(check)
        if (delay == 0L) runCheck() else handler.postDelayed(check, delay)
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        stop()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        stop()
        super.onDestroy()
    }

    private fun stop() {
        connected.value = false
        engine = null
        handler.removeCallbacksAndMessages(null)
        if (receiverRegistered) {
            unregisterReceiver(packageReceiver)
            receiverRegistered = false
        }
    }

    /** Browsers and launchers change when apps are installed, updated or removed. */
    private fun refreshPackages() {
        val context = applicationContext
        container.appScope.launch(Dispatchers.IO) {
            browserPackages = container.browserDetector.browserPackages()
            ignoredPackages =
                container.installedApps.neverBlockable() + context.homeScreenPackages() +
                AndroidInstalledApps.ANDROID_SYSTEM
        }
    }

    private fun runCheck() {
        val engine = engine ?: return
        val uptime = SystemClock.uptimeMillis()
        throttle.onRun(uptime)
        when (val outcome = engine.check(visibleWindows(), uptime)) {
            CheckOutcome.Clear -> Unit
            is CheckOutcome.Suppressed -> handler.postDelayed(check, outcome.retryInMillis)
            is CheckOutcome.Block -> block(outcome.command)
        }
    }

    /** Every application window on screen, so split-screen and multi-window are covered. */
    private fun visibleWindows(): List<VisibleWindow> {
        val fromWindows =
            windows
                .filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
                .mapNotNull { it.root?.let(::NodeWindow) }
        if (fromWindows.isNotEmpty()) return fromWindows
        return listOfNotNull(rootInActiveWindow?.let(::NodeWindow))
    }

    private fun block(command: BlockCommand) {
        val page = BlockActivity.intent(this, blockPage(command))
        when (command.exit) {
            ExitAction.COVER -> {
                // No global "home" first: the system handles it asynchronously, and a home
                // screen arriving after the block page would hide (and, with noHistory, finish) it.
                startActivity(page)
            }

            ExitAction.GO_BACK -> {
                // Leave the blocked page first, so the browser is usable once the block page is dismissed.
                performGlobalAction(GLOBAL_ACTION_BACK)
                handler.postDelayed({ startActivity(page) }, COVER_DELAY_MILLIS)
            }
        }
    }

    private fun blockPage(command: BlockCommand): BlockPageInfo {
        val block = command.block
        val name =
            when (block.reason) {
                BlockReason.LISTED_SITE -> block.target
                BlockReason.LISTED_APP -> listedAppLabel(block.target) ?: appLabel(block.target)
                BlockReason.UNSUPPORTED_BROWSER -> appLabel(block.target)
            }
        return BlockPageInfo(name, block.reason, block.unblocksAt)
    }

    private fun listedAppLabel(packageName: String): String? =
        container.ruleSnapshots.snapshot.value.apps
            .firstOrNull { it.key == packageName }
            ?.label

    private fun appLabel(packageName: String): String =
        try {
            val info = packageManager.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0L))
            packageManager.getApplicationLabel(info).toString()
        } catch (ignored: PackageManager.NameNotFoundException) {
            packageName
        }

    /** A window backed by live accessibility nodes. */
    private class NodeWindow(
        private val root: AccessibilityNodeInfo,
    ) : VisibleWindow {
        override val packageName: String = root.packageName?.toString().orEmpty()

        override fun urlBarById(adapter: BrowserAdapter): UrlBarReading? {
            val node =
                root.findAccessibilityNodeInfosByViewId("$packageName:id/${adapter.urlBarViewId}").firstOrNull()
                    ?: return null
            val text = node.text?.toString() ?: return null
            return UrlBarReading(text, node.isFocused)
        }

        override fun urlBarByHeuristic(): UrlBarReading? = UrlBarLocator.findByHeuristic(AccessibilityScreenNode(root))
    }

    private class AccessibilityScreenNode(
        private val node: AccessibilityNodeInfo,
    ) : ScreenNode {
        override val viewId: String? get() = node.viewIdResourceName
        override val text: CharSequence? get() = node.text
        override val className: CharSequence? get() = node.className
        override val isFocused: Boolean get() = node.isFocused
        override val isEditable: Boolean get() = node.isEditable
        override val childCount: Int get() = node.childCount

        override fun child(index: Int): ScreenNode? = node.getChild(index)?.let(::AccessibilityScreenNode)
    }

    companion object {
        private const val TAG = "WhatToIgnoreBlocker"

        /** While content keeps changing, the screen is checked at most this often. */
        const val CHECK_INTERVAL_MILLIS = 200L

        /** Time for the browser to handle "back" before the block page covers it. */
        const val COVER_DELAY_MILLIS = 150L

        private val connected = MutableStateFlow(false)

        /** Whether the system has bound the service in this process. */
        val isConnected: StateFlow<Boolean> = connected.asStateFlow()
    }
}
