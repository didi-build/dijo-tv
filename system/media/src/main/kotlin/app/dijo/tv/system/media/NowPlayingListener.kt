package app.dijo.tv.system.media

import android.service.notification.NotificationListenerService

/**
 * Holds dijo-tv's notification access, which Android requires before it shares other apps' media
 * sessions. It ignores every notification.
 */
class NowPlayingListener : NotificationListenerService()
