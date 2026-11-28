package com.pureqr.app.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract
import android.widget.Toast
import com.pureqr.app.model.EmailData
import com.pureqr.app.model.EventData
import com.pureqr.app.model.LocationData
import com.pureqr.app.model.QrType
import com.pureqr.app.model.SmsData

/** Turns scanned content into an Android intent the user can confirm in another app. */
object QrActions {

    fun label(type: QrType): String? = when (type) {
        QrType.EMAIL -> "Compose Email"
        QrType.SMS -> "Compose SMS"
        QrType.PHONE -> "Open Dialer"
        QrType.LOCATION -> "Open in Maps"
        QrType.EVENT -> "Add to Calendar"
        else -> null
    }

    fun intentFor(type: QrType, data: Any): Intent? = when (type) {
        QrType.EMAIL -> (data as? EmailData)?.let {
            Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")).apply {
                putExtra(Intent.EXTRA_EMAIL, arrayOf(it.to))
                putExtra(Intent.EXTRA_SUBJECT, it.subject)
                putExtra(Intent.EXTRA_TEXT, it.body)
            }
        }
        QrType.SMS -> (data as? SmsData)?.let {
            Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(it.number)}")).apply {
                putExtra("sms_body", it.message)
            }
        }
        // ACTION_DIAL only opens the dialer; the user still has to press call.
        QrType.PHONE -> (data as? String)?.let {
            Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(it)}"))
        }
        QrType.LOCATION -> (data as? LocationData)?.let {
            val point = "${it.latitude},${it.longitude}"
            Intent(Intent.ACTION_VIEW, Uri.parse("geo:$point?q=$point"))
        }
        QrType.EVENT -> (data as? EventData)?.let {
            Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI).apply {
                putExtra(CalendarContract.Events.TITLE, it.title)
                putExtra(CalendarContract.Events.EVENT_LOCATION, it.location)
                putExtra(CalendarContract.Events.DESCRIPTION, it.description)
                EventDates.toMillis(it.start)?.let { ms ->
                    putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, ms)
                }
                EventDates.toMillis(it.end)?.let { ms ->
                    putExtra(CalendarContract.EXTRA_EVENT_END_TIME, ms)
                }
                putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, EventDates.isAllDay(it.start))
            }
        }
        else -> null
    }

    fun launch(context: Context, type: QrType, data: Any) {
        val intent = intentFor(type, data) ?: return
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(context, "No app available for this action", Toast.LENGTH_SHORT).show()
        }
    }
}
