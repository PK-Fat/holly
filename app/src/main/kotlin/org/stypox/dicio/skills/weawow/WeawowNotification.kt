package org.stypox.dicio.skills.weawow

import android.app.Notification
import android.content.Context
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.stypox.dicio.skills.notify.NotifyHandler

/**
 * Weawow has no way for other apps to ask it for the weather, but it can keep the weather in an
 * ongoing notification, which comes from the data source that is selected in Weawow.
 */
object WeawowNotification {
    const val PACKAGE = "com.weawow"
    private val TAG = WeawowNotification::class.simpleName

    sealed interface Result {
        /** @param lines everything that was found, including the address */
        data class Weather(val weather: WeawowWeather, val lines: List<String>) : Result
        /** Holly is not allowed to read notifications */
        data object NoAccess : Result
        /** Weawow's ongoing notification is turned off */
        data object NoNotification : Result
        /** @param lines everything that was found, none of which looks like the weather */
        data class NotUnderstood(val lines: List<String>) : Result
    }

    fun isInstalled(context: Context): Boolean =
        context.packageManager.getLaunchIntentForPackage(PACKAGE) != null

    suspend fun read(context: Context): Result {
        val handler = NotifyHandler.Instance ?: return Result.NoAccess
        val notifications = try {
            handler.activeNotifications.orEmpty().filter { it.packageName == PACKAGE }
        } catch (e: RuntimeException) { // the listener is not connected (yet)
            Log.e(TAG, "Could not get the notifications", e)
            return Result.NoAccess
        }
        if (notifications.isEmpty()) return Result.NoNotification

        val allLines = ArrayList<String>()
        for (notification in notifications) {
            val title = WeawowText.clean(readTitle(notification.notification))
            val layout = WeawowText.clean(readLayout(context, notification.notification))
            // keep repeated lines, since many hours may have the same temperature
            WeawowText.parse(layout)?.let { return Result.Weather(it, layout) }
            allLines.addAll((title + layout).distinct())
        }
        return Result.NotUnderstood(allLines)
    }

    private fun readTitle(notification: Notification): List<String> =
        listOf(Notification.EXTRA_TITLE, Notification.EXTRA_TEXT, Notification.EXTRA_SUB_TEXT)
            .mapNotNull { notification.extras.getCharSequence(it)?.toString() }

    /** Custom layouts don't expose their texts, so build the layout to look at what's in it. */
    @Suppress("DEPRECATION") // these are still how apps provide custom layouts
    private suspend fun readLayout(context: Context, notification: Notification): List<String> =
        withContext(Dispatchers.Main) {
            // the collapsed layout first, since it's the one about the current weather
            listOfNotNull(notification.contentView, notification.bigContentView).flatMap { layout ->
                try {
                    val lines = ArrayList<String>()
                    collectTexts(layout.apply(context, FrameLayout(context)), lines)
                    lines
                } catch (e: Exception) { // whatever may be wrong in the layout of another app
                    Log.e(TAG, "Could not read the layout", e)
                    listOf()
                }
            }
        }

    private fun collectTexts(view: View, lines: MutableList<String>) {
        if (view.visibility != View.VISIBLE) return
        if (view is TextView) {
            lines.add(view.text.toString())
        } else {
            // e.g. the icon of the current conditions
            view.contentDescription?.let { lines.add(it.toString()) }
        }
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                collectTexts(view.getChildAt(i), lines)
            }
        }
    }
}
