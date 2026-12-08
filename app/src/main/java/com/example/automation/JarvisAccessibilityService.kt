package com.example.automation

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AutomationLiveState(
    val isServiceConnected: Boolean = false,
    val isEmergencyStopped: Boolean = false,
    val isExecutingTask: Boolean = false,
    val currentStatusText: String = "Idle",
    val activePackageName: String = "",
    val lastCapturedLines: List<String> = emptyList(),
    val recentNotifications: List<String> = emptyList()
)

object JarvisAccessibilityBridge {
    private val _state = MutableStateFlow(AutomationLiveState())
    val state: StateFlow<AutomationLiveState> = _state.asStateFlow()

    @Volatile
    var serviceInstance: JarvisAccessibilityService? = null
        internal set

    internal fun onConnected(service: JarvisAccessibilityService) {
        serviceInstance = service
        _state.value = _state.value.copy(
            isServiceConnected = true,
            currentStatusText = "Accessibility Connected"
        )
    }

    internal fun onDisconnected() {
        serviceInstance = null
        _state.value = _state.value.copy(
            isServiceConnected = false,
            isExecutingTask = false,
            currentStatusText = "Disconnected"
        )
    }

    internal fun updatePackage(pkg: String) {
        _state.value = _state.value.copy(activePackageName = pkg)
    }

    internal fun appendNotification(text: String) {
        val current = _state.value.recentNotifications
        _state.value = _state.value.copy(
            recentNotifications = (listOf(text) + current).take(15)
        )
    }

    fun setTaskStatus(running: Boolean, description: String) {
        _state.value = _state.value.copy(
            isExecutingTask = running,
            currentStatusText = description
        )
    }

    fun emergencyStop() {
        _state.value = _state.value.copy(
            isEmergencyStopped = true,
            isExecutingTask = false,
            currentStatusText = "Automation Stopped by User"
        )
    }

    fun resumeAutomation() {
        _state.value = _state.value.copy(
            isEmergencyStopped = false,
            currentStatusText = if (_state.value.isServiceConnected) "Ready" else "Enable Accessibility"
        )
    }

    fun readCurrentScreenSafely(): List<String> {
        if (_state.value.isEmergencyStopped) return emptyList()
        val svc = serviceInstance ?: return emptyList()
        val root = svc.rootInActiveWindow ?: return emptyList()
        val lines = mutableListOf<String>()
        collectSafeText(root, lines)
        val trimmed = lines.distinct().take(40)
        _state.value = _state.value.copy(
            lastCapturedLines = trimmed,
            currentStatusText = "Read ${trimmed.size} visible non-sensitive items"
        )
        return trimmed
    }

    fun clickNodeByText(targetText: String): Boolean {
        if (_state.value.isEmergencyStopped) return false
        val svc = serviceInstance ?: return false
        val root = svc.rootInActiveWindow ?: return false
        val matches = root.findAccessibilityNodeInfosByText(targetText)
        for (node in matches) {
            var current: AccessibilityNodeInfo? = node
            while (current != null) {
                if (current.isClickable && !current.isPassword) {
                    val ok = current.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                    if (ok) {
                        _state.value = _state.value.copy(currentStatusText = "Tapped '$targetText'")
                        return true
                    }
                }
                current = current.parent
            }
        }
        return false
    }

    fun enterTextInFocusedField(text: String): Boolean {
        if (_state.value.isEmergencyStopped) return false
        val svc = serviceInstance ?: return false
        val root = svc.rootInActiveWindow ?: return false
        val focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: return false
        if (focused.isPassword) return false
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        val ok = focused.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        if (ok) {
            _state.value = _state.value.copy(currentStatusText = "Entered text into active input")
        }
        return ok
    }

    fun performScrollForward(): Boolean {
        if (_state.value.isEmergencyStopped) return false
        val svc = serviceInstance ?: return false
        val path = Path().apply {
            moveTo(540f, 1400f)
            lineTo(540f, 500f)
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, 280L))
            .build()
        return svc.dispatchGesture(gesture, null, null)
    }

    fun performGlobalBack(): Boolean {
        if (_state.value.isEmergencyStopped) return false
        return serviceInstance?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK) == true
    }

    private fun collectSafeText(node: AccessibilityNodeInfo?, out: MutableList<String>) {
        if (node == null || out.size >= 60) return
        // Security invariant: NEVER read password or sensitive obscured fields
        if (node.isPassword) return
        val txt = node.text?.toString()?.trim()
        if (!txt.isNullOrEmpty() && txt.length > 1) {
            out.add(txt)
        }
        val desc = node.contentDescription?.toString()?.trim()
        if (!desc.isNullOrEmpty() && desc != txt && desc.length > 1) {
            out.add(desc)
        }
        for (i in 0 until node.childCount) {
            collectSafeText(node.getChild(i), out)
        }
    }
}

class JarvisAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        JarvisAccessibilityBridge.onConnected(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (JarvisAccessibilityBridge.state.value.isEmergencyStopped) return

        val pkg = event.packageName?.toString().orEmpty()
        if (pkg.isNotEmpty()) {
            JarvisAccessibilityBridge.updatePackage(pkg)
        }

        if (event.eventType == AccessibilityEvent.TYPE_NOTIFICATION_STATE_CHANGED) {
            val joined = event.text.joinToString(" ") { it?.toString().orEmpty() }.trim()
            if (joined.isNotEmpty() && !joined.contains("OTP", ignoreCase = true) && !joined.contains("password", ignoreCase = true)) {
                val label = if (pkg.contains("whatsapp")) "WhatsApp" else pkg.substringAfterLast('.')
                JarvisAccessibilityBridge.appendNotification("[$label] $joined")
            }
        }
    }

    override fun onInterrupt() {
        JarvisAccessibilityBridge.setTaskStatus(false, "Accessibility Interrupted")
    }

    override fun onDestroy() {
        JarvisAccessibilityBridge.onDisconnected()
        super.onDestroy()
    }
}
