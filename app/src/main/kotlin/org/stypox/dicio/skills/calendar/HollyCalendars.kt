package org.stypox.dicio.skills.calendar

/**
 * A calendar Holly is allowed to write to.
 *
 * @param displayName how Holly says it
 * @param deviceNames the names it may have on the phone (as shown in DAVx5), ignoring case
 * @param nicknames what can be said before "calendar" to pick it, lowercase
 */
data class HollyCalendar(
    val displayName: String,
    val deviceNames: List<String>,
    val nicknames: List<String>,
)

/**
 * THE ONE SPOT to change which calendars Holly can write to, and their nicknames.
 * Anything not listed here (Bills, Work, Partiful, Mom's and Angela's subscriptions...) is never
 * touched. To add a calendar, add an entry to [ALL] and rebuild.
 */
object HollyCalendars {
    val DEFAULT = HollyCalendar(
        displayName = "PK's Calendar",
        deviceNames = listOf("PK's Calendar", "PKs Calendar", "Personal"),
        // "" is for "my calendar" and "the calendar"
        nicknames = listOf("", "pk's", "pks", "pk", "p k's", "p k", "personal", "main", "default"),
    )

    val ALL = listOf(
        DEFAULT,
        HollyCalendar(
            displayName = "Dr Appt",
            deviceNames = listOf("Dr Appt", "Dr Appts", "Dr. Appt", "Dr. Appts"),
            nicknames = listOf(
                "doctor", "doctors", "doctor's", "dr", "medical",
                "doctor appointment", "doctor appointments", "doctors appointment",
                "doctors appointments", "doctor's appointment", "doctor's appointments",
                "dr appointment", "dr appointments", "dr appt", "dr appts",
                "doctor appt", "doctor appts", "doctor apt",
            ),
        ),
        HollyCalendar(
            displayName = "Recovery",
            deviceNames = listOf("Recovery"),
            nicknames = listOf("recovery"),
        ),
    )
}
