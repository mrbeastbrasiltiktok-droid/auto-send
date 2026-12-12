package com.example.automation

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

data class PasteResult(
    val success: Boolean,
    val errorReason: String? = null
)

data class SendResult(
    val triggered: Boolean,
    val message: String
)

class AutoPasteAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile
        var instance: AutoPasteAccessibilityService? = null
            private set
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        AutomationStateManager.setAccessibilityConnected(true)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Queried on-demand during active loop cycles.
    }

    override fun onInterrupt() {
        // No continuous feedback stream to interrupt.
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        instance = null
        AutomationStateManager.setAccessibilityConnected(false)
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        instance = null
        AutomationStateManager.setAccessibilityConnected(false)
        super.onDestroy()
    }

    suspend fun tapAt(x: Int, y: Int, strokeDurationMs: Long = 10L): Boolean {
        if (x < 0 || y < 0) return false
        val path = Path().apply {
            moveTo(x.toFloat(), y.toFloat())
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, strokeDurationMs.coerceIn(1L, 80L))
        val gesture = GestureDescription.Builder()
            .addStroke(stroke)
            .build()

        return suspendCancellableCoroutine { cont ->
            val dispatched = dispatchGesture(
                gesture,
                object : GestureResultCallback() {
                    override fun onCompleted(gestureDescription: GestureDescription?) {
                        if (cont.isActive) cont.resume(true)
                    }

                    override fun onCancelled(gestureDescription: GestureDescription?) {
                        if (cont.isActive) cont.resume(false)
                    }
                },
                null
            )
            if (!dispatched && cont.isActive) {
                cont.resume(false)
            }
        }
    }

    private var cachedSendViewId: String? = null

    fun findFocusedEditableAt(x: Int, y: Int): AccessibilityNodeInfo? {
        val ownPackage = packageName
        val activeRoot = rootInActiveWindow ?: return null
        if (activeRoot.packageName == ownPackage) return null
        val focused = activeRoot.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: return null
        if (!focused.isEditable || !focused.isVisibleToUser) return null
        val rect = Rect()
        focused.getBoundsInScreen(rect)
        return if (rect.contains(x, y)) focused else null
    }

    fun findEditableNodeAt(x: Int, y: Int): AccessibilityNodeInfo? {
        val ownPackage = packageName
        val activeRoot = rootInActiveWindow

        // Fast-path: check currently focused input node first to avoid full tree walk
        if (activeRoot != null && activeRoot.packageName != ownPackage) {
            val focused = activeRoot.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            if (focused != null && focused.isEditable && focused.isVisibleToUser) {
                val rect = Rect()
                focused.getBoundsInScreen(rect)
                if (rect.contains(x, y)) {
                    return focused
                }
            }
        }

        val candidateRoots = collectExternalRoots(ownPackage, activeRoot)

        val containingHits = mutableListOf<Pair<AccessibilityNodeInfo, Int>>()
        for (root in candidateRoots) {
            collectEditableNodes(root, x, y, containingHits)
        }
        if (containingHits.isNotEmpty()) {
            return containingHits.minByOrNull { it.second }?.first
        }

        for (root in candidateRoots) {
            val focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            if (focused != null && focused.isEditable && focused.packageName != ownPackage) {
                return focused
            }
        }

        var closestNode: AccessibilityNodeInfo? = null
        var bestDistSq = 160L * 160L
        for (root in candidateRoots) {
            val allEditable = mutableListOf<AccessibilityNodeInfo>()
            collectAllEditable(root, allEditable)
            for (node in allEditable) {
                val rect = Rect()
                node.getBoundsInScreen(rect)
                val cx = rect.centerX().toLong()
                val cy = rect.centerY().toLong()
                val dx = cx - x
                val dy = cy - y
                val distSq = dx * dx + dy * dy
                if (distSq < bestDistSq) {
                    bestDistSq = distSq
                    closestNode = node
                }
            }
        }
        return closestNode
    }

    fun focusAndRequestKeyboard(node: AccessibilityNodeInfo): Boolean {
        if (node.isFocused) {
            return true
        }
        val focused = node.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        val clicked = node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        return focused || clicked
    }

    fun insertClipboardText(
        node: AccessibilityNodeInfo,
        fallbackClipboardText: String,
        verifyFirstCycle: Boolean = false
    ): PasteResult {
        if (fallbackClipboardText.isNotBlank() && supportsAction(node, AccessibilityNodeInfo.ACTION_SET_TEXT)) {
            val args = Bundle().apply {
                putCharSequence(
                    AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                    fallbackClipboardText
                )
            }
            if (node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) {
                return PasteResult(success = true)
            }
        }

        if (supportsAction(node, AccessibilityNodeInfo.ACTION_PASTE)) {
            if (node.performAction(AccessibilityNodeInfo.ACTION_PASTE)) {
                if (!verifyFirstCycle) {
                    return PasteResult(success = true)
                }
                node.refresh()
                if (!isNodeEffectivelyEmpty(node)) {
                    return PasteResult(success = true)
                }
            }
        }

        return PasteResult(
            success = false,
            errorReason = "Área de transferência vazia ou campo não aceitou colagem."
        )
    }

    suspend fun executeSend(
        sendX: Int,
        sendY: Int,
        hasSendTarget: Boolean,
        strokeDurationMs: Long = 10L
    ): SendResult {
        if (hasSendTarget && sendX >= 0 && sendY >= 0) {
            val tapped = tapAt(sendX, sendY, strokeDurationMs)
            return if (tapped) {
                SendResult(true, "Enviado")
            } else {
                SendResult(false, "Falha ao tocar no botão Enviar.")
            }
        }

        val ownPackage = packageName
        val activeRoot = rootInActiveWindow

        // Fast-path: lookup cached send button viewId directly
        val sendId = cachedSendViewId
        if (sendId != null && activeRoot != null && activeRoot.packageName != ownPackage) {
            val quickMatches = activeRoot.findAccessibilityNodeInfosByViewId(sendId)
            val quickBtn = quickMatches.firstOrNull { it.isVisibleToUser && it.isClickable }
            if (quickBtn != null && quickBtn.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                return SendResult(true, "Enviado")
            }
        }

        val roots = collectExternalRoots(ownPackage, activeRoot)
        for (root in roots) {
            val sendButton = findSendButtonNode(root)
            if (sendButton != null && sendButton.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                cachedSendViewId = sendButton.viewIdResourceName
                return SendResult(true, "Enviado")
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            for (root in roots) {
                val focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
                if (focused != null && focused.packageName != ownPackage) {
                    val imeActionId = AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id
                    if (focused.actionList.any { it.id == imeActionId } &&
                        focused.performAction(imeActionId)
                    ) {
                        return SendResult(true, "Enviado")
                    }
                }
            }
        }

        return SendResult(
            triggered = false,
            message = "Botão Enviar não encontrado. Configure X/Y do Enviar."
        )
    }

    private fun collectExternalRoots(
        ownPackage: String,
        activeRoot: AccessibilityNodeInfo?
    ): List<AccessibilityNodeInfo> {
        val result = mutableListOf<AccessibilityNodeInfo>()
        if (activeRoot != null && activeRoot.packageName != ownPackage) {
            result.add(activeRoot)
        }
        windows?.forEach { window ->
            val root = window.root
            if (root != null && root.packageName != ownPackage && result.none { it == root }) {
                result.add(root)
            }
        }
        return result
    }

    private fun collectEditableNodes(
        node: AccessibilityNodeInfo,
        x: Int,
        y: Int,
        out: MutableList<Pair<AccessibilityNodeInfo, Int>>
    ) {
        if (!node.isVisibleToUser) return
        val rect = Rect()
        node.getBoundsInScreen(rect)
        if (node.isEditable && rect.contains(x, y)) {
            val area = rect.width().coerceAtLeast(1) * rect.height().coerceAtLeast(1)
            out.add(node to area)
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            collectEditableNodes(child, x, y, out)
        }
    }

    private fun collectAllEditable(
        node: AccessibilityNodeInfo,
        out: MutableList<AccessibilityNodeInfo>
    ) {
        if (!node.isVisibleToUser) return
        if (node.isEditable) {
            out.add(node)
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            collectAllEditable(child, out)
        }
    }

    private fun findSendButtonNode(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        if (!node.isVisibleToUser) return null
        if (node.isClickable && !node.isEditable) {
            val desc = node.contentDescription?.toString()?.trim()?.lowercase().orEmpty()
            val text = node.text?.toString()?.trim()?.lowercase().orEmpty()
            val viewId = node.viewIdResourceName?.lowercase().orEmpty()
            val matchesLabel = desc in SEND_KEYWORDS || text in SEND_KEYWORDS ||
                SEND_KEYWORDS.any { desc.startsWith("$it ") }
            val matchesId = viewId.endsWith(":id/send") || viewId.endsWith(":id/send_button") ||
                viewId.endsWith(":id/btn_send")
            if (matchesLabel || matchesId) {
                return node
            }
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val match = findSendButtonNode(child)
            if (match != null) return match
        }
        return null
    }

    private fun isNodeEffectivelyEmpty(node: AccessibilityNodeInfo): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && node.isShowingHintText) {
            return true
        }
        return node.text.isNullOrEmpty()
    }

    private fun supportsAction(node: AccessibilityNodeInfo, actionId: Int): Boolean {
        return node.actionList.any { it.id == actionId }
    }

    private val SEND_KEYWORDS = setOf(
        "enviar",
        "enviar mensagem",
        "send",
        "send message"
    )
}
