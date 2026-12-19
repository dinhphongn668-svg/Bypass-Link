package com.nigei.bypasskey

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class AutoAccessibilityService : AccessibilityService() {
    companion object {
        var instance: AutoAccessibilityService? = null
        var onUrlFound: ((String) -> Unit)? = null
        var onPageText: ((String) -> Unit)? = null
    }

    override fun onServiceConnected() {
        instance = this
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg.contains("chrome") || pkg.contains("browser") || pkg.contains("traffic") || pkg.contains("link4m")) {
            val root = rootInActiveWindow ?: return
            scanNodes(root)
        }
    }

    override fun onInterrupt() {}

    private fun scanNodes(node: AccessibilityNodeInfo) {
        val t = node.text?.toString() ?: ""
        val d = node.contentDescription?.toString() ?: ""
        val all = "$t $d"
        if (all.contains("http")) {
            Regex("https?://[^\\s\"<>]+").findAll(all).forEach { m ->
                onUrlFound?.invoke(m.value)
            }
        }
        if (t.isNotBlank()) onPageText?.invoke(t)
        for (i in 0 until node.childCount) {
            val c = node.getChild(i) ?: continue
            scanNodes(c)
        }
    }

    fun clickText(keys: List<String>): Boolean {
        val root = rootInActiveWindow ?: return false
        for (k in keys) {
            val n = findFirstWithText(root, k) ?: continue
            if (n.isClickable) { n.performAction(AccessibilityNodeInfo.ACTION_CLICK); return true }
            val parent = n.parent
            if (parent != null && parent.isClickable) {
                parent.performAction(AccessibilityNodeInfo.ACTION_CLICK); return true
            }
            // nếu không click được bằng node thì chạm toạ độ
            val rect = android.graphics.Rect()
            n.getBoundsInScreen(rect)
            val path = Path()
            path.moveTo(rect.centerX().toFloat(), rect.centerY().toFloat())
            val gesture = GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(path, 0, 60))
                .build()
            dispatchGesture(gesture, null, null)
            return true
        }
        return false
    }

    private fun findFirstWithText(node: AccessibilityNodeInfo, key: String): AccessibilityNodeInfo? {
        val t = (node.text?.toString() ?: "") + " " + (node.contentDescription?.toString() ?: "")
        if (t.contains(key, ignoreCase = true) && node.isVisibleToUser) return node
        for (i in 0 until node.childCount) {
            val c = node.getChild(i) ?: continue
            findFirstWithText(c, key)?.let { return it }
        }
        return null
    }
}
