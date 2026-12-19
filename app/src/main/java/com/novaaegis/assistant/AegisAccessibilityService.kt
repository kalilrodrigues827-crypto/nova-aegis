package com.novaaegis.assistant

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class AegisAccessibilityService : AccessibilityService() {

    companion object {
        var instance: AegisAccessibilityService? = null
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {}

    override fun onDestroy() {
        instance = null
        super.onDestroy()
    }

    fun clickByIndex(index: Int): Boolean {
        val root = rootInActiveWindow ?: return false
        val clickableNodes = mutableListOf<AccessibilityNodeInfo>()
        collectClickable(root, clickableNodes)

        val target = clickableNodes.getOrNull(index) ?: return false
        return performClickRecursive(target)
    }

    fun clickByText(query: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val matches = root.findAccessibilityNodeInfosByText(query)
        val node = matches?.firstOrNull() ?: return false
        return performClickRecursive(node)
    }

    private fun collectClickable(node: AccessibilityNodeInfo?, list: MutableList<AccessibilityNodeInfo>) {
        if (node == null) return
        if (node.isClickable && node.isVisibleToUser) {
            list.add(node)
        }
        for (i in 0 until node.childCount) {
            collectClickable(node.getChild(i), list)
        }
    }

    private fun performClickRecursive(node: AccessibilityNodeInfo?): Boolean {
        var current = node
        while (current != null) {
            if (current.isClickable) {
                return current.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            }
            current = current.parent
        }
        return false
    }
}
