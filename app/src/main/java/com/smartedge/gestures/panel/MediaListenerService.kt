package com.smartedge.gestures.panel

import android.service.notification.NotificationListenerService

/**
 * Empty on purpose. Enabling "Notification access" for the app only lets the quick launcher
 * read the title of the track that is currently playing (via MediaSessionManager).
 * Notifications themselves are never read or stored.
 */
class MediaListenerService : NotificationListenerService()
