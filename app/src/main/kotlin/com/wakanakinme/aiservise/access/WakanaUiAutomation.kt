package com.wakanakinme.aiservise.access

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import com.wakanakinme.aiservise.core.Dbg
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

/**
 * Real UI automation powered by [WakanaAccessibilityService] (`canRetrieveWindowContent` +
 * `flagReportViewIds` + `flagRetrieveInteractiveWindows` + `canPerformGestures`) so Wakana can:
 * 1. Auto-tap the top YouTube search result video to start playback immediately.
 * 2. Auto-search a WhatsApp contact, type the message, and tap Send (both phone numbers & contact names).
 */
object WakanaUiAutomation {
    private val WS_REGEX = Regex("\\s+")
    private val DURATION_REGEX = Regex("\\b\\d{1,2}:\\d{2}\\b")
    private val mainH = Handler(Looper.getMainLooper())
    private val taskSeq = AtomicLong(0L)
    @Volatile
    private var activeRunnable: Runnable? = null

    fun cancelPending() {
        taskSeq.incrementAndGet()
        activeRunnable?.let { mainH.removeCallbacks(it) }
        activeRunnable = null
    }

    fun scheduleYouTubeAutoPlay(query: String) {
        val cleanQuery = query.trim()
        if (cleanQuery.isEmpty()) return
        if (WakanaAccessibilityService.instance == null) return

        cancelPending()
        val gen = taskSeq.get()
        val startedAt = SystemClock.elapsedRealtime()
        val queryTokens = cleanQuery.lowercase(Locale.ROOT)
            .split(WS_REGEX)
            .filter { it.length >= 2 }

        val task = object : Runnable {
            var ytSeenAt = 0L
            var tapCount = 0
            var lastTapAt = 0L

            override fun run() {
                if (taskSeq.get() != gen) return
                val svc = WakanaAccessibilityService.instance ?: return
                val now = SystemClock.elapsedRealtime()
                val elapsed = now - startedAt
                if (elapsed > 10_000L || tapCount >= 2) {
                    activeRunnable = null
                    return
                }

                val root = findAppWindowRoot(svc) { pkg -> "youtube" in pkg }
                if (root == null) {
                    scheduleNext(this, 320L)
                    return
                }
                if (ytSeenAt == 0L) {
                    ytSeenAt = now
                }

                // Wait ~750ms after YouTube window appears so search results swap in over stale home feed
                if (now - ytSeenAt < 750L) {
                    scheduleNext(this, 320L)
                    return
                }

                // If player/watch controls are already visible after a tap, playback has started!
                if (tapCount > 0 && isYouTubePlayerVisible(root)) {
                    activeRunnable = null
                    return
                }

                if (now - lastTapAt >= 900L) {
                    val candidate = findTopYouTubeVideoNode(svc, root, queryTokens)
                    if (candidate != null) {
                        val rect = Rect()
                        candidate.getBoundsInScreen(rect)
                        // Avoid tapping far-right 3-dot overflow button: tap left-center thumbnail/title area
                        val tapX = (rect.left + rect.width() * 0.36f).coerceAtLeast(10f)
                        val tapY = (rect.top + rect.height() * 0.45f).coerceAtLeast(10f)
                        val ok = if (tapCount == 0 && candidate.isClickable) {
                            clickNodeOrGestureAt(svc, candidate, tapX, tapY)
                        } else {
                            dispatchTap(svc, tapX, tapY)
                        }
                        Dbg.d("a11y_auto", "YouTube tap #$tapCount ok=$ok rect=$rect")
                        if (ok) {
                            tapCount++
                            lastTapAt = now
                            scheduleNext(this, 900L)
                            return
                        }
                    }
                }
                scheduleNext(this, 360L)
            }
        }
        activeRunnable = task
        mainH.postDelayed(task, 420L)
    }

    fun scheduleWhatsAppAutoSend(
        recipient: String,
        message: String,
        isDirectNumber: Boolean,
    ) {
        val cleanRecipient = recipient.trim()
        val cleanMessage = message.trim()
        if (WakanaAccessibilityService.instance == null) return

        cancelPending()
        val gen = taskSeq.get()
        val startedAt = SystemClock.elapsedRealtime()

        val task = object : Runnable {
            var searchOpenedAt = 0L
            var searchTyped = false
            var searchTypedAt = 0L
            var contactClickedAt = 0L
            var messageTypedAt = 0L
            var sendClicks = 0
            var lastSendClickAt = 0L

            override fun run() {
                if (taskSeq.get() != gen) return
                val svc = WakanaAccessibilityService.instance ?: return
                val now = SystemClock.elapsedRealtime()
                val elapsed = now - startedAt
                if (elapsed > 14_000L) {
                    activeRunnable = null
                    return
                }

                val root = findAppWindowRoot(svc) { pkg -> pkg.startsWith("com.whatsapp") }
                if (root == null) {
                    if (sendClicks > 0) {
                        activeRunnable = null
                        return
                    }
                    scheduleNext(this, 320L)
                    return
                }

                // 1. Inside chat screen (entry field visible)
                val entry = findChatEntryNode(root)
                val sendBtn = findWhatsAppSendButton(svc, root)
                if (entry != null) {
                    val currentText = readActualText(entry).trim()
                    if (cleanMessage.isEmpty()) {
                        activeRunnable = null
                        return
                    }
                    if (currentText != cleanMessage) {
                        if (sendClicks > 0 && now - lastSendClickAt >= 450L && currentText.isEmpty()) {
                            activeRunnable = null
                            return
                        }
                        if (now - messageTypedAt >= 500L) {
                            setTextOnNode(entry, cleanMessage)
                            messageTypedAt = now
                        }
                        scheduleNext(this, 320L)
                        return
                    }
                    if (sendBtn != null && now - lastSendClickAt >= 650L) {
                        val clicked = clickNodeOrGesture(svc, sendBtn)
                        Dbg.d("a11y_auto", "WhatsApp chat Send clicked=$clicked")
                        if (clicked) {
                            sendClicks++
                            lastSendClickAt = now
                            scheduleNext(this, 600L)
                            return
                        }
                    }
                    if (sendClicks > 0 && now - lastSendClickAt >= 650L && currentText.isEmpty()) {
                        activeRunnable = null
                        return
                    }
                    scheduleNext(this, 340L)
                    return
                }

                // 2. ContactPicker (ACTION_SEND): green Send FAB after contact selection
                if (contactClickedAt > 0L && sendBtn != null) {
                    if (sendClicks >= 2) {
                        activeRunnable = null
                        return
                    }
                    if (now - lastSendClickAt >= 700L) {
                        val clicked = clickNodeOrGesture(svc, sendBtn)
                        Dbg.d("a11y_auto", "WhatsApp picker Send FAB clicked=$clicked")
                        if (clicked) {
                            sendClicks++
                            lastSendClickAt = now
                            scheduleNext(this, 700L)
                            return
                        }
                    }
                } else if (sendClicks > 0 && now - lastSendClickAt >= 1100L) {
                    activeRunnable = null
                    return
                }

                if (isDirectNumber || cleanRecipient.isEmpty()) {
                    scheduleNext(this, 340L)
                    return
                }

                // 3. ContactPicker / Home search flow
                if (contactClickedAt == 0L || now - contactClickedAt > 4000L) {
                    val searchInput = findTopSearchEditText(svc, root)
                    if (searchInput == null) {
                        if (now - searchOpenedAt >= 650L) {
                            val searchBtn = findSearchTriggerNode(svc, root)
                            if (searchBtn != null) {
                                clickNodeOrGesture(svc, searchBtn)
                                searchOpenedAt = now
                            }
                        }
                        scheduleNext(this, 340L)
                        return
                    }

                    val typedNow = readActualText(searchInput).trim()
                    if (!searchTyped || !typedNow.equals(cleanRecipient, ignoreCase = true)) {
                        setTextOnNode(searchInput, cleanRecipient)
                        searchTyped = true
                        searchTypedAt = now
                        scheduleNext(this, 550L)
                        return
                    }

                    if (now - searchTypedAt < 450L) {
                        scheduleNext(this, 280L)
                        return
                    }

                    val contactRow = findMatchingContactRow(svc, root, cleanRecipient, searchInput)
                    if (contactRow != null) {
                        val ok = clickNodeOrGesture(svc, contactRow)
                        Dbg.d("a11y_auto", "WhatsApp contact row tapped=$ok target=$cleanRecipient")
                        if (ok) {
                            contactClickedAt = now
                            scheduleNext(this, 500L)
                            return
                        }
                    }
                }

                scheduleNext(this, 360L)
            }
        }
        activeRunnable = task
        mainH.postDelayed(task, 420L)
    }

    private fun scheduleNext(r: Runnable, delayMs: Long) {
        if (activeRunnable === r) {
            mainH.postDelayed(r, delayMs)
        }
    }

    /**
     * Inspects interactive application windows first so a floating overlay orb/card
     * never masks the active YouTube or WhatsApp window tree.
     */
    private fun findAppWindowRoot(
        svc: AccessibilityService,
        pkgPredicate: (String) -> Boolean,
    ): AccessibilityNodeInfo? {
        try {
            val wins = svc.windows
            if (!wins.isNullOrEmpty()) {
                for (w in wins) {
                    if (w.type != AccessibilityWindowInfo.TYPE_APPLICATION) continue
                    val root = w.root ?: continue
                    val pkg = root.packageName?.toString()?.lowercase(Locale.ROOT).orEmpty()
                    if (pkg.isNotEmpty() && pkgPredicate(pkg)) {
                        return root
                    }
                }
            }
        } catch (_: Throwable) {
        }
        val active = try {
            svc.rootInActiveWindow
        } catch (_: Throwable) {
            null
        } ?: return null
        val pkg = active.packageName?.toString()?.lowercase(Locale.ROOT).orEmpty()
        return if (pkgPredicate(pkg)) active else null
    }

    // ---- YouTube node matching ----

    private fun isYouTubePlayerVisible(root: AccessibilityNodeInfo): Boolean {
        val all = collectNodes(root, maxCount = 120)
        for (n in all) {
            if (!n.isVisibleToUser) continue
            val id = n.viewIdResourceName?.lowercase(Locale.ROOT).orEmpty()
            if ("player_view" in id || "watch_player" in id || "media_route" in id || "fullscreen_button" in id) {
                return true
            }
            val desc = n.contentDescription?.toString()?.lowercase(Locale.ROOT).orEmpty()
            if ("jeda video" in desc || "pause video" in desc || "layar penuh" in desc || "enter fullscreen" in desc) {
                return true
            }
        }
        return false
    }

    private fun findTopYouTubeVideoNode(
        svc: AccessibilityService,
        root: AccessibilityNodeInfo,
        queryTokens: List<String>,
    ): AccessibilityNodeInfo? {
        val dm = svc.resources.displayMetrics
        val sw = dm.widthPixels.coerceAtLeast(320)
        val sh = dm.heightPixels.coerceAtLeast(480)
        val minTop = (sh * 0.12f).toInt()
        val maxBottom = (sh * 0.90f).toInt()
        val minW = (sw * 0.45f).toInt()
        val minH = (58 * dm.density).toInt()
        val maxH = (sh * 0.56f).toInt()

        val all = collectNodes(root, maxCount = 260)
        var bestNode: AccessibilityNodeInfo? = null
        var bestScore = Int.MIN_VALUE

        for (node in all) {
            if (!node.isVisibleToUser) continue
            val rect = Rect()
            node.getBoundsInScreen(rect)
            if (rect.top < minTop || rect.bottom > maxBottom) continue
            if (rect.width() < minW || rect.height() < minH || rect.height() > maxH) continue

            val cls = node.className?.toString().orEmpty()
            if (cls.contains("RecyclerView") || cls.contains("ScrollView") || cls.contains("DrawerLayout")) continue

            val combined = gatherSubtreeText(node, depthLimit = 3).lowercase(Locale.ROOT)
            if (combined.length < 6) continue
            if (isYouTubeNonVideoItem(combined)) continue

            val viewId = node.viewIdResourceName?.lowercase(Locale.ROOT).orEmpty()
            val hasVideoCue = "video" in viewId ||
                "thumbnail" in viewId ||
                "results" in viewId ||
                "menit" in combined ||
                "detik" in combined ||
                "minute" in combined ||
                "second" in combined ||
                "ditonton" in combined ||
                "views" in combined ||
                "lalu" in combined ||
                "ago" in combined ||
                "live" in combined ||
                DURATION_REGEX.containsMatchIn(combined)

            val inScrollParent = node.parent?.className?.toString()?.let {
                it.contains("RecyclerView") || it.contains("ViewGroup")
            } == true

            if (!node.isClickable && !hasVideoCue && !inScrollParent) continue

            var score = 0
            if (node.isClickable) score += 25
            if (hasVideoCue) score += 45
            if (queryTokens.any { it in combined }) score += 35
            // Prefer the highest result row near the top of the screen
            score -= (rect.top / 35)

            if (score > bestScore) {
                bestScore = score
                bestNode = node
            }
        }
        return bestNode
    }

    private fun isYouTubeNonVideoItem(lower: String): Boolean {
        val blocked = listOf(
            "bersponsor",
            "sponsored",
            "iklan",
            "pelajari lebih lanjut",
            "learn more",
            "instal sekarang",
            "telusuri youtube",
            "search youtube",
            "penelusuran suara",
            "voice search",
            "filter penelusuran",
        )
        return blocked.any { it in lower }
    }

    // ---- WhatsApp node matching ----

    private fun findChatEntryNode(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        val all = collectNodes(root, maxCount = 220)
        for (n in all) {
            if (!n.isVisibleToUser) continue
            val id = n.viewIdResourceName?.lowercase(Locale.ROOT).orEmpty()
            if (id.endsWith(":id/entry")) return n
        }
        for (n in all) {
            if (!n.isVisibleToUser || !n.isEditable) continue
            val id = n.viewIdResourceName?.lowercase(Locale.ROOT).orEmpty()
            if ("search" in id) continue
            val hintOrDesc = (
                (if (Build.VERSION.SDK_INT >= 26) n.hintText?.toString() else null).orEmpty() +
                    " " + n.contentDescription?.toString().orEmpty()
                ).lowercase(Locale.ROOT)
            if ("pesan" in hintOrDesc || "message" in hintOrDesc || "keterangan" in hintOrDesc || "caption" in hintOrDesc) {
                return n
            }
        }
        return null
    }

    private fun findWhatsAppSendButton(
        svc: AccessibilityService,
        root: AccessibilityNodeInfo,
    ): AccessibilityNodeInfo? {
        val dm = svc.resources.displayMetrics
        val sw = dm.widthPixels.coerceAtLeast(320)
        val sh = dm.heightPixels.coerceAtLeast(480)
        val all = collectNodes(root, maxCount = 220)

        for (n in all) {
            if (!n.isVisibleToUser) continue
            val id = n.viewIdResourceName?.lowercase(Locale.ROOT).orEmpty()
            if (id.endsWith(":id/send")) {
                val desc = n.contentDescription?.toString()?.lowercase(Locale.ROOT).orEmpty()
                if ("suara" !in desc && "voice" !in desc && "rekam" !in desc) {
                    return n
                }
            }
        }

        for (n in all) {
            if (!n.isVisibleToUser) continue
            val desc = n.contentDescription?.toString()?.lowercase(Locale.ROOT).orEmpty().trim()
            if (desc == "kirim" || desc == "send" || desc == "kirim pesan" || desc == "send message") {
                val rect = Rect()
                n.getBoundsInScreen(rect)
                if (rect.top > (sh * 0.40f).toInt() && rect.left > (sw * 0.52f).toInt()) {
                    return n
                }
            }
        }
        return null
    }

    private fun findSearchTriggerNode(
        svc: AccessibilityService,
        root: AccessibilityNodeInfo,
    ): AccessibilityNodeInfo? {
        val sh = svc.resources.displayMetrics.heightPixels.coerceAtLeast(480)
        val all = collectNodes(root, maxCount = 180)

        for (n in all) {
            if (!n.isVisibleToUser) continue
            val id = n.viewIdResourceName?.lowercase(Locale.ROOT).orEmpty()
            if (id.endsWith(":id/menuitem_search") ||
                id.endsWith(":id/search_button") ||
                id.endsWith(":id/search_bar") ||
                id.endsWith(":id/my_search_bar")
            ) {
                return n
            }
        }

        for (n in all) {
            if (!n.isVisibleToUser) continue
            val rect = Rect()
            n.getBoundsInScreen(rect)
            if (rect.top > (sh * 0.28f).toInt()) continue
            val desc = (n.contentDescription?.toString().orEmpty() + " " + n.text?.toString().orEmpty())
                .lowercase(Locale.ROOT)
            if (("cari" in desc || "search" in desc) && (n.isClickable || n.parent?.isClickable == true)) {
                return n
            }
        }
        return null
    }

    private fun findTopSearchEditText(
        svc: AccessibilityService,
        root: AccessibilityNodeInfo,
    ): AccessibilityNodeInfo? {
        val sh = svc.resources.displayMetrics.heightPixels.coerceAtLeast(480)
        val all = collectNodes(root, maxCount = 180)
        for (n in all) {
            if (!n.isVisibleToUser) continue
            val id = n.viewIdResourceName?.lowercase(Locale.ROOT).orEmpty()
            if (id.endsWith(":id/search_src_text") || id.endsWith(":id/search_et")) return n
        }
        for (n in all) {
            if (!n.isVisibleToUser || !n.isEditable) continue
            val id = n.viewIdResourceName?.lowercase(Locale.ROOT).orEmpty()
            if (id.endsWith(":id/entry")) continue
            val rect = Rect()
            n.getBoundsInScreen(rect)
            if (rect.top < (sh * 0.32f).toInt()) return n
        }
        return null
    }

    /**
     * WhatsApp ContactPicker uses a ListView where contact rows frequently report `isClickable = false`
     * (ListView handles item taps itself). Match rows by bounds + descendant text and tap via gesture fallback.
     */
    private fun findMatchingContactRow(
        svc: AccessibilityService,
        root: AccessibilityNodeInfo,
        recipient: String,
        searchInput: AccessibilityNodeInfo,
    ): AccessibilityNodeInfo? {
        val searchRect = Rect()
        searchInput.getBoundsInScreen(searchRect)
        val dm = svc.resources.displayMetrics
        val sw = dm.widthPixels.coerceAtLeast(320)
        val sh = dm.heightPixels.coerceAtLeast(480)
        val minTop = searchRect.bottom.coerceAtLeast((sh * 0.11f).toInt())
        val minRowH = (42 * dm.density).toInt()
        val minRowW = (sw * 0.50f).toInt()
        val q = recipient.lowercase(Locale.ROOT)
        val wordRegex = Regex("\\b${Regex.escape(q)}\\b")

        val all = collectNodes(root, maxCount = 280)
        var best: AccessibilityNodeInfo? = null
        var bestScore = Int.MIN_VALUE

        for (n in all) {
            if (!n.isVisibleToUser) continue
            val cls = n.className?.toString().orEmpty()
            if (cls.contains("RecyclerView") || cls.contains("ListView") || cls.contains("ScrollView")) continue

            val rect = Rect()
            n.getBoundsInScreen(rect)
            if (rect.top < minTop || rect.bottom > (sh * 0.94f).toInt()) continue
            if (rect.width() < minRowW || rect.height() < minRowH || rect.height() > (sh * 0.22f).toInt()) continue

            val txt = gatherSubtreeText(n, depthLimit = 3).lowercase(Locale.ROOT)
            if (txt.isBlank() || q !in txt) continue
            if ("hapus kueri" in txt || "clear query" in txt || "tidak ada hasil" in txt || "no results" in txt) continue

            var score = 0
            if (n.isClickable) score += 15
            if (txt.startsWith(q)) score += 30
            if (wordRegex.containsMatchIn(txt)) score += 25
            // Prefer tighter row containers over tall parent wrappers
            score -= (rect.height() / 20)
            score -= (rect.top / 35)
            if (score > bestScore) {
                bestScore = score
                best = n
            }
        }
        return best
    }

    // ---- Common node helpers ----

    private fun readActualText(node: AccessibilityNodeInfo): String {
        if (Build.VERSION.SDK_INT >= 26 && node.isShowingHintText) return ""
        return node.text?.toString().orEmpty()
    }

    private fun setTextOnNode(node: AccessibilityNodeInfo, text: String): Boolean {
        return try {
            node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            node.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
            val args = Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
            }
            node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        } catch (_: Throwable) {
            false
        }
    }

    private fun clickNodeOrGesture(svc: AccessibilityService, target: AccessibilityNodeInfo): Boolean {
        val rect = Rect()
        target.getBoundsInScreen(rect)
        val cx = rect.centerX().toFloat().coerceAtLeast(1f)
        val cy = rect.centerY().toFloat().coerceAtLeast(1f)
        return clickNodeOrGestureAt(svc, target, cx, cy)
    }

    private fun clickNodeOrGestureAt(
        svc: AccessibilityService,
        target: AccessibilityNodeInfo,
        tapX: Float,
        tapY: Float,
    ): Boolean {
        var cur: AccessibilityNodeInfo? = target
        for (depth in 0..3) {
            if (cur == null) break
            if (cur.isClickable) {
                try {
                    if (cur.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                        return true
                    }
                } catch (_: Throwable) {
                }
            }
            cur = cur.parent
        }
        return dispatchTap(svc, tapX, tapY)
    }

    private fun dispatchTap(svc: AccessibilityService, x: Float, y: Float): Boolean {
        if (x <= 0f || y <= 0f) return false
        return try {
            val path = Path().apply { moveTo(x, y) }
            val stroke = GestureDescription.StrokeDescription(path, 0L, 55L)
            val gd = GestureDescription.Builder().addStroke(stroke).build()
            svc.dispatchGesture(gd, null, null)
        } catch (_: Throwable) {
            false
        }
    }

    private fun collectNodes(root: AccessibilityNodeInfo, maxCount: Int): List<AccessibilityNodeInfo> {
        val out = ArrayList<AccessibilityNodeInfo>(64)
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.addLast(root)
        while (queue.isNotEmpty() && out.size < maxCount) {
            val n = queue.removeFirst()
            out.add(n)
            val cnt = n.childCount
            for (i in 0 until cnt) {
                val c = n.getChild(i) ?: continue
                queue.addLast(c)
            }
        }
        return out
    }

    private fun gatherSubtreeText(node: AccessibilityNodeInfo, depthLimit: Int): String {
        val sb = StringBuilder()
        fun walk(n: AccessibilityNodeInfo, depth: Int) {
            val desc = n.contentDescription?.toString()?.trim()
            if (!desc.isNullOrEmpty()) {
                if (sb.isNotEmpty()) sb.append(' ')
                sb.append(desc)
            }
            val txt = if (Build.VERSION.SDK_INT >= 26 && n.isShowingHintText) null else n.text?.toString()?.trim()
            if (!txt.isNullOrEmpty()) {
                if (sb.isNotEmpty()) sb.append(' ')
                sb.append(txt)
            }
            if (depth >= depthLimit) return
            val cnt = n.childCount
            for (i in 0 until cnt) {
                val c = n.getChild(i) ?: continue
                walk(c, depth + 1)
            }
        }
        walk(node, 0)
        return sb.toString().trim()
    }
}
