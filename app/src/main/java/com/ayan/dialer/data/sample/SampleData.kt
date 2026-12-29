package com.ayan.dialer.data.sample

import com.ayan.dialer.model.CallDirection
import com.ayan.dialer.model.CallLogEntry
import com.ayan.dialer.model.Contact
import com.ayan.dialer.model.PhoneNumber
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * Made-up people from the Figma frames, for Compose previews only. The app itself reads the
 * phone's contacts and call log. No photos: the Figma portraits are never bundled.
 */
object SampleData {
    val contacts = listOf(
        person(1, "Aditi Mehta", "+919810044201", starred = true),
        person(2, "Ananya Das", "+919810044202"),
        person(3, "Arjun Rao", "+919810044203"),
        person(4, "Isha Banerjee", "+919810044204"),
        person(5, "Kabir Shah", "+919810044205", starred = true),
        person(6, "Meera Sen", "+919810044218", starred = true),
    )

    private fun person(id: Long, name: String, number: String, starred: Boolean = false) =
        Contact(id, name, listOf(PhoneNumber(number, "Mobile")), starred = starred)

    private fun at(daysAgo: Long, hour: Int, minute: Int): Long =
        LocalDate.now().minusDays(daysAgo).atTime(LocalTime.of(hour, minute))
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun byName(name: String) = contacts.first { it.name == name }

    fun calls(): List<CallLogEntry> = listOf(
        entry(1, "Meera Sen", CallDirection.Incoming, at(0, 9, 12), 156),
        entry(2, "Arjun Rao", CallDirection.Missed, at(0, 8, 48), 0),
        entry(3, "Isha Banerjee", CallDirection.Outgoing, at(0, 8, 15), 64),
        entry(4, "Kabir Shah", CallDirection.Outgoing, at(1, 18, 36), 312),
        entry(5, "Aditi Mehta", CallDirection.Incoming, at(1, 16, 2), 45),
        entry(6, "Meera Sen", CallDirection.Outgoing, at(1, 11, 24), 98),
    )

    private fun entry(id: Long, name: String, dir: CallDirection, time: Long, secs: Long) =
        CallLogEntry(id, byName(name).number, name, dir, time, secs, byName(name).label)
}
