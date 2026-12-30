package com.ayan.dialer.call

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Person
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import com.ayan.dialer.DialerApp
import com.ayan.dialer.R
import com.ayan.dialer.ui.call.CallActivity

/**
 * The call notification. Incoming calls use the system CallStyle with a full-screen intent, as
 * the InCallService docs ask: a banner with Answer / Decline while the phone is in use, the full
 * call screen when it's locked or asleep. Placed and live calls get a quiet ongoing notification
 * with a timer and "End call". Telecom plays the ringtone, so neither channel makes a sound.
 */
class CallNotifications(
    private val context: Context,
    /** Ask the phone to show the call as its own status bar chip (Settings > Call island). */
    private val chip: () -> Boolean = { false },
) {
    private val manager = context.getSystemService(NotificationManager::class.java)
    private var posted: Triple<CallSnapshot.Phase, CallParty, Boolean>? = null

    init {
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_INCOMING, context.getString(R.string.channel_incoming), NotificationManager.IMPORTANCE_HIGH).apply {
                description = context.getString(R.string.channel_incoming_body)
                setSound(null, null)
                enableVibration(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            },
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ONGOING, context.getString(R.string.channel_ongoing), NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = context.getString(R.string.channel_ongoing_body)
                setSound(null, null)
                enableVibration(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            },
        )
    }

    /**
     * Whether an incoming call can ring through the full-screen notification. Not when notifications
     * or the "Incoming calls" category are turned off, or (Android 14+) full-screen notifications
     * aren't allowed: the call screen then opens directly instead.
     */
    fun canRingThrough(): Boolean {
        if (!manager.areNotificationsEnabled()) return false
        if ((manager.getNotificationChannel(CHANNEL_INCOMING)?.importance ?: 0) < NotificationManager.IMPORTANCE_HIGH) return false
        return Build.VERSION.SDK_INT < 34 || manager.canUseFullScreenIntent()
    }

    /** Shows the notification for [call], or removes it when there is no live call. */
    fun show(call: CallSnapshot?) {
        val phase = when (call?.phase) {
            CallSnapshot.Phase.Ringing -> CallSnapshot.Phase.Ringing
            CallSnapshot.Phase.Dialing, CallSnapshot.Phase.ChoosingSim -> CallSnapshot.Phase.Dialing
            CallSnapshot.Phase.Active, CallSnapshot.Phase.Holding -> call.phase
            else -> null
        }
        if (call == null || phase == null) return cancel()
        // Only post again when something shown changes, so the banner doesn't pop up again.
        val key = Triple(phase, call.party, call.video.on)
        if (key == posted) return
        posted = key
        if (phase == CallSnapshot.Phase.Ringing) return manager.notify(ID, incoming(call.party, call.video.on))
        val chip = chip() && canRingThrough()
        try {
            manager.notify(ID, ongoing(call, phase, chip))
        } catch (e: IllegalArgumentException) {
            // This phone doesn't take the call style here: the plain notification always works.
            if (!chip) throw e
            manager.notify(ID, ongoing(call, phase, chip = false))
        }
    }

    fun cancel() {
        posted = null
        manager.cancel(ID)
    }

    private fun title(party: CallParty) = CallerText.label(context.resources, party)

    private fun incoming(party: CallParty, video: Boolean): Notification {
        val person = Person.Builder().setName(title(party)).setImportant(true).build()
        val decline = broadcast(CallActionReceiver.DECLINE, 2)
        val answer = PendingIntent.getActivity(
            context, 1, CallActivity.intent(context).setAction(CallActivity.ACTION_ANSWER),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        // The network's name takes the number's place in the title, so the number goes below it.
        val source = listOfNotNull(
            context.getString(R.string.call_status_incoming_video).takeIf { video },
            context.getString(R.string.call_name_from_network).takeIf { party.isNamedByNetwork },
            CallerText.detail(context.resources, party).takeIf { party.isNamedByNetwork },
        ).joinToString(" · ").ifEmpty { null } // CallStyle says "Incoming call" itself.
        return Notification.Builder(context, CHANNEL_INCOMING)
            .setContentText(source)
            .setSmallIcon(R.drawable.ic_answer)
            .setStyle(Notification.CallStyle.forIncomingCall(person, decline, answer))
            .setContentIntent(openCall())
            .setFullScreenIntent(openCall(), true)
            .setCategory(Notification.CATEGORY_CALL)
            .setOngoing(true)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOnlyAlertOnce(true)
            .build()
    }

    private fun ongoing(call: CallSnapshot, phase: CallSnapshot.Phase, chip: Boolean): Notification {
        val status = when (phase) {
            CallSnapshot.Phase.Dialing -> R.string.call_status_calling
            CallSnapshot.Phase.Holding -> R.string.call_status_on_hold
            else -> R.string.call_status_active
        }
        val hangUp = broadcast(CallActionReceiver.HANG_UP, 3)
        val builder = Notification.Builder(context, CHANNEL_ONGOING)
            .setSmallIcon(R.drawable.ic_phone)
            .setContentTitle(title(call.party))
            .setContentText(
                listOfNotNull(
                    context.getString(status),
                    context.getString(R.string.call_name_from_network).takeIf { call.party.isNamedByNetwork },
                ).joinToString(" · "),
            )
            .setContentIntent(openCall())
            .setCategory(Notification.CATEGORY_CALL)
            .setOngoing(true)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOnlyAlertOnce(true)
        if (chip) {
            // Android draws the chip for a call-style notification. It accepts that style only from a
            // foreground service or with a full-screen intent, which this quiet channel never launches.
            builder.setStyle(Notification.CallStyle.forOngoingCall(Person.Builder().setName(title(call.party)).setImportant(true).build(), hangUp))
                .setFullScreenIntent(openCall(), false)
                .addExtras(Bundle().apply { putBoolean(EXTRA_PROMOTE, true) })
        } else {
            builder.addAction(
                Notification.Action.Builder(Icon.createWithResource(context, R.drawable.ic_call_end), context.getString(R.string.call_end), hangUp).build(),
            )
        }
        if (call.connectedAt > 0) {
            // The chronometer counts from a wall-clock time.
            builder.setUsesChronometer(true).setShowWhen(true)
                .setWhen(System.currentTimeMillis() - (SystemClock.elapsedRealtime() - call.connectedAt))
        }
        return builder.build()
    }

    private fun openCall() = PendingIntent.getActivity(
        context, 0, CallActivity.intent(context),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun broadcast(action: String, code: Int) = PendingIntent.getBroadcast(
        context, code, Intent(context, CallActionReceiver::class.java).setAction(action),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private companion object {
        const val ID = 1
        /** Notification.EXTRA_REQUEST_PROMOTED_ONGOING (Android 16: a "Live Update"); ignored by older versions. */
        const val EXTRA_PROMOTE = "android.requestPromotedOngoing"
        const val CHANNEL_INCOMING = "calls_incoming"
        const val CHANNEL_ONGOING = "calls_ongoing"
    }
}

/** "Decline" and "End call" from the notification. Not exported: only our own PendingIntents reach it. */
class CallActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val actions = (context.applicationContext as DialerApp).container.callActions
        when (intent.action) {
            DECLINE -> actions.decline()
            HANG_UP -> actions.hangUp()
        }
    }

    companion object {
        const val DECLINE = "com.ayan.dialer.action.DECLINE"
        const val HANG_UP = "com.ayan.dialer.action.HANG_UP"
    }
}
