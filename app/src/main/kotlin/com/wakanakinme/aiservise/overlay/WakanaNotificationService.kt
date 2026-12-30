package com.wakanakinme.aiservise.overlay

import android.app.Notification
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.wakanakinme.aiservise.data.Prefs
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Optional NotificationListenerService powering live notifications & media session controls
 * inside the Dynamic Island. Everything falls back safely if the user hasn't granted access.
 */
class WakanaNotificationService : NotificationListenerService() {
    private val main = Handler(Looper.getMainLooper())
    private var msm: MediaSessionManager? = null
    private var activeCtrl: MediaController? = null
    private val activeMirrorKeys = HashSet<String>()

    private val mediaCb = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = refreshFromSessions()
        override fun onMetadataChanged(metadata: MediaMetadata?) = publishMedia()
        override fun onSessionDestroyed() = refreshFromSessions()
    }

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { list ->
        bindBestController(list)
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
        try {
            val mgr = getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
            msm = mgr
            val cn = ComponentName(this, WakanaNotificationService::class.java)
            mgr?.addOnActiveSessionsChangedListener(sessionsListener, cn, main)
            bindBestController(mgr?.getActiveSessions(cn))
        } catch (_: Throwable) {
        }
        refreshScreenShareFromActive()
        refreshRecentNotificationsFromActive()
    }

    override fun onListenerDisconnected() {
        unbindController()
        try {
            msm?.removeOnActiveSessionsChangedListener(sessionsListener)
        } catch (_: Throwable) {
        }
        msm = null
        instance = null
        activeMirrorKeys.clear()
        Bridge.clearRecentNotifs()
        Bridge.updateScreenShare(false)
        Bridge.updateMedia(MediaSnapshot.EMPTY)
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        if (sbn.packageName == packageName) return
        val n = sbn.notification ?: return
        if ((n.flags and Notification.FLAG_ONGOING_EVENT) != 0) {
            if (ScreenMirrorDetector.isScreenMirrorNotification(packageName, sbn)) {
                if (activeMirrorKeys.add(sbn.key)) {
                    Bridge.updateScreenShare(true)
                }
            } else if (activeMirrorKeys.remove(sbn.key)) {
                Bridge.updateScreenShare(activeMirrorKeys.isNotEmpty())
            }
            return
        }
        if ((n.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return
        val extras = n.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString()?.trim().orEmpty()
        if (title.isEmpty() && text.isEmpty()) return

        val appName = loadAppLabel(this, sbn.packageName)
        val iconBmp = loadSmallAppIcon(this, sbn.packageName)
        Bridge.postNotif(
            NotifSnapshot(
                key = sbn.key,
                pkg = sbn.packageName,
                appName = appName,
                title = appName,
                text = "",
                timeMs = sbn.postTime,
                icon = iconBmp,
                contentIntent = n.contentIntent
            )
        )
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (sbn == null) return
        if (activeMirrorKeys.remove(sbn.key)) {
            Bridge.updateScreenShare(activeMirrorKeys.isNotEmpty())
        }
        Bridge.clearIfKey(sbn.key)
    }

    private fun refreshScreenShareFromActive() {
        try {
            activeMirrorKeys.clear()
            val list = activeNotifications
            if (list != null) {
                for (sbn in list) {
                    if (ScreenMirrorDetector.isScreenMirrorNotification(packageName, sbn)) {
                        activeMirrorKeys.add(sbn.key)
                    }
                }
            }
            Bridge.updateScreenShare(activeMirrorKeys.isNotEmpty())
        } catch (_: Throwable) {
            Bridge.updateScreenShare(false)
        }
    }

    private fun refreshRecentNotificationsFromActive() {
        try {
            val list = activeNotifications ?: return
            val collected = ArrayList<NotifSnapshot>(16)
            for (sbn in list.sortedByDescending { it.postTime }) {
                if (sbn.packageName == packageName) continue
                val n = sbn.notification ?: continue
                if ((n.flags and Notification.FLAG_ONGOING_EVENT) != 0) continue
                if ((n.flags and Notification.FLAG_GROUP_SUMMARY) != 0) continue
                val appName = loadAppLabel(this, sbn.packageName)
                val iconBmp = loadSmallAppIcon(this, sbn.packageName)
                collected.add(
                    NotifSnapshot(
                        key = sbn.key,
                        pkg = sbn.packageName,
                        appName = appName,
                        title = appName,
                        text = "",
                        timeMs = sbn.postTime,
                        icon = iconBmp,
                        contentIntent = n.contentIntent,
                    ),
                )
                if (collected.size >= 15) break
            }
            Bridge.replaceRecentNotifs(collected)
        } catch (_: Throwable) {
        }
    }

    private fun refreshFromSessions() {
        try {
            val mgr = msm ?: return
            val cn = ComponentName(this, WakanaNotificationService::class.java)
            bindBestController(mgr.getActiveSessions(cn))
        } catch (_: Throwable) {
            publishMedia()
        }
    }

    private fun bindBestController(list: List<MediaController>?) {
        val includeVideo = Prefs.get(this).islandMediaVideoApps()
        val allowed = list?.filter { c ->
            MediaFilter.isSessionAllowed(this, c.packageName ?: "", includeVideo)
        }
        val chosen = allowed?.firstOrNull { c ->
            c.playbackState?.state == PlaybackState.STATE_PLAYING
        } ?: allowed?.firstOrNull()

        if (chosen?.sessionToken == activeCtrl?.sessionToken) {
            publishMedia()
            return
        }
        unbindController()
        activeCtrl = chosen
        try {
            chosen?.registerCallback(mediaCb, main)
        } catch (_: Throwable) {
        }
        publishMedia()
    }

    private fun unbindController() {
        try {
            activeCtrl?.unregisterCallback(mediaCb)
        } catch (_: Throwable) {
        }
        activeCtrl = null
    }

    private fun publishMedia() {
        val c = activeCtrl
        if (c == null) {
            Bridge.updateMedia(MediaSnapshot.EMPTY)
            return
        }
        val includeVideo = Prefs.get(this).islandMediaVideoApps()
        val pkg = c.packageName ?: ""
        if (!MediaFilter.isSessionAllowed(this, pkg, includeVideo)) {
            Bridge.updateMedia(MediaSnapshot.EMPTY)
            return
        }
        val meta = c.metadata
        val pb = c.playbackState
        val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: loadAppLabel(this, pkg)
        val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: ""
        val playing = pb?.state == PlaybackState.STATE_PLAYING
        val rawArt = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
        val art = rawArt?.let { downscaleBitmap(it, 96) }
        Bridge.updateMedia(
            MediaSnapshot(
                hasSession = true,
                pkg = pkg,
                title = title,
                artist = artist,
                isPlaying = playing,
                art = art
            )
        )
    }

    data class NotifSnapshot(
        val key: String,
        val pkg: String,
        val appName: String,
        val title: String,
        val text: String,
        val timeMs: Long,
        val icon: Bitmap?,
        val contentIntent: PendingIntent?,
    )

    data class MediaSnapshot(
        val hasSession: Boolean,
        val pkg: String,
        val title: String,
        val artist: String,
        val isPlaying: Boolean,
        val art: Bitmap?,
    ) {
        companion object {
            val EMPTY = MediaSnapshot(false, "", "", "", false, null)
        }
    }

    object Bridge {
        interface Listener {
            fun onNotifPosted(notif: NotifSnapshot?) {}
            fun onMediaChanged(media: MediaSnapshot) {}
            fun onScreenShareChanged(active: Boolean) {}
        }

        private val listeners = CopyOnWriteArrayList<Listener>()

        @Volatile
        var lastNotif: NotifSnapshot? = null
            private set

        @Volatile
        var recentNotifs: List<NotifSnapshot> = emptyList()
            private set

        @Volatile
        var media: MediaSnapshot = MediaSnapshot.EMPTY
            private set

        @Volatile
        var screenShareActive: Boolean = false
            private set

        fun isConnected(): Boolean = instance != null

        fun addListener(l: Listener) {
            listeners.addIfAbsent(l)
        }

        fun removeListener(l: Listener) {
            listeners.remove(l)
        }

        internal fun postNotif(n: NotifSnapshot) {
            lastNotif = n
            val next = (listOf(n) + recentNotifs.filterNot { it.key == n.key }).take(15)
            recentNotifs = next
            for (l in listeners) l.onNotifPosted(n)
        }

        internal fun replaceRecentNotifs(items: List<NotifSnapshot>) {
            recentNotifs = items.take(15)
            for (l in listeners) l.onNotifPosted(recentNotifs.firstOrNull())
        }

        internal fun clearRecentNotifs() {
            recentNotifs = emptyList()
            lastNotif = null
            for (l in listeners) l.onNotifPosted(null)
        }

        internal fun clearIfKey(key: String) {
            val next = recentNotifs.filterNot { it.key == key }
            if (next.size != recentNotifs.size) {
                recentNotifs = next
            }
            if (lastNotif?.key == key) {
                lastNotif = next.firstOrNull()
                for (l in listeners) l.onNotifPosted(lastNotif)
            }
        }

        fun dismissNotifByKey(key: String) {
            val inst = instance
            try {
                inst?.cancelNotification(key)
            } catch (_: Throwable) {
            }
            clearIfKey(key)
        }

        fun dismissAllRecent() {
            val inst = instance
            val keys = recentNotifs.map { it.key }
            recentNotifs = emptyList()
            lastNotif = null
            for (k in keys) {
                try {
                    inst?.cancelNotification(k)
                } catch (_: Throwable) {
                }
            }
            for (l in listeners) l.onNotifPosted(null)
        }

        fun dismissNotif() {
            lastNotif = null
            for (l in listeners) l.onNotifPosted(null)
        }

        fun refreshRecentNotifs() {
            val inst = instance ?: return
            inst.main.post { inst.refreshRecentNotificationsFromActive() }
        }

        internal fun updateMedia(m: MediaSnapshot) {
            media = m
            for (l in listeners) l.onMediaChanged(m)
        }

        internal fun updateScreenShare(active: Boolean) {
            if (screenShareActive == active) return
            screenShareActive = active
            for (l in listeners) l.onScreenShareChanged(active)
        }

        fun refreshSessions() {
            val inst = instance ?: return
            inst.main.post { inst.refreshFromSessions() }
        }

        fun refreshScreenShare() {
            val inst = instance ?: return
            inst.main.post { inst.refreshScreenShareFromActive() }
        }

        fun playPause() {
            val c = instance?.activeCtrl ?: return
            val tc = c.transportControls ?: return
            if (media.isPlaying) tc.pause() else tc.play()
        }

        fun next() {
            instance?.activeCtrl?.transportControls?.skipToNext()
        }

        fun prev() {
            instance?.activeCtrl?.transportControls?.skipToPrevious()
        }

        fun openMediaApp(ctx: Context): Boolean {
            val pkg = media.pkg
            if (pkg.isEmpty()) return false
            return try {
                val i = ctx.packageManager.getLaunchIntentForPackage(pkg) ?: return false
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                ctx.startActivity(i)
                true
            } catch (_: Throwable) {
                false
            }
        }
    }

    companion object {
        @Volatile
        private var instance: WakanaNotificationService? = null

        private fun loadAppLabel(ctx: Context, pkg: String): String = try {
            val ai = ctx.packageManager.getApplicationInfo(pkg, 0)
            ctx.packageManager.getApplicationLabel(ai).toString()
        } catch (_: Throwable) {
            pkg
        }

        private fun loadSmallAppIcon(ctx: Context, pkg: String): Bitmap? = try {
            val d = ctx.packageManager.getApplicationIcon(pkg)
            drawableToBitmap(d, 48)
        } catch (_: Throwable) {
            null
        }

        private fun downscaleBitmap(bmp: Bitmap, maxPx: Int): Bitmap {
            if (maxPx <= 0 || bmp.isRecycled) return bmp
            return if (bmp.width > maxPx || bmp.height > maxPx) {
                Bitmap.createScaledBitmap(bmp, maxPx, maxPx, true)
            } else {
                bmp
            }
        }

        private fun drawableToBitmap(d: Drawable, size: Int): Bitmap {
            if (d is BitmapDrawable && d.bitmap != null && !d.bitmap.isRecycled) {
                return Bitmap.createScaledBitmap(d.bitmap, size, size, true)
            }
            val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            d.setBounds(0, 0, size, size)
            d.draw(canvas)
            return bmp
        }
    }
}
