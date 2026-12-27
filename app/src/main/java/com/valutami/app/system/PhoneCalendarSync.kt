package com.valutami.app.system

import android.Manifest
import android.content.ContentProviderOperation
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.provider.CalendarContract
import android.provider.CalendarContract.Calendars
import android.provider.CalendarContract.Events
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.valutami.app.ValutaMiApplication
import com.valutami.app.data.local.UserPreferencesRepository
import com.valutami.app.data.local.ValutaMiDao
import com.valutami.app.data.local.entities.AgendaEventEntity
import com.valutami.app.data.local.entities.AgendaEventType
import com.valutami.app.data.local.entities.SubjectEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.concurrent.TimeUnit

/** What the phone's calendar shows for one ValutaMi event. */
data class CalendarEntry(
    val id: String,
    val title: String,
    val description: String,
    val place: String,
    val startMillis: Long,
    val endMillis: Long,
    val allDay: Boolean,
    val timeZone: String,
    val color: String?
) {
    /** Kept next to the event, so only what changed is written again. */
    val fingerprint: String get() = listOf(title, description, place, startMillis, endMillis, allDay, timeZone, color).joinToString("\u001F")

    companion object {
        fun from(event: AgendaEventEntity, subject: SubjectEntity?, zone: ZoneId): CalendarEntry {
            val day = LocalDate.ofEpochDay(event.dateEpochDay)
            val start = event.startMinuteOfDay
            val length = if (event.type == AgendaEventType.STUDIO) event.estimatedMinutes.coerceAtLeast(5) else 60
            val end = event.endMinuteOfDay?.takeIf { start != null && it > start } ?: ((start ?: 0) + length)
            fun at(minute: Int) = day.atStartOfDay().plusMinutes(minute.toLong()).atZone(zone).toInstant().toEpochMilli()
            fun midnight(d: LocalDate) = d.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            return CalendarEntry(
                id = event.id,
                title = if (event.isCompleted) "✓ ${event.title}" else event.title,
                description = listOfNotNull(subject?.name, event.description).filter { it.isNotBlank() }.joinToString("\n"),
                place = subject?.defaultRoom.orEmpty(),
                startMillis = if (start == null) midnight(day) else at(start),
                endMillis = if (start == null) midnight(day.plusDays(1)) else at(end),
                allDay = start == null,
                timeZone = if (start == null) "UTC" else zone.id,
                color = subject?.colorHex
            )
        }
    }
}

/**
 * Optional, off until the student turns it on. Events go to a separate calendar named ValutaMi that
 * lives only on this phone: no other calendar is read or changed, and turning it off removes it all.
 */
object PhoneCalendarSync {
    val PERMISSIONS = arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)
    private const val ACCOUNT = "ValutaMi"
    private const val WORK = "valutami_phone_calendar"
    private const val BATCH = 100
    private val mutex = Mutex()

    fun hasPermission(context: Context) =
        PERMISSIONS.all { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }

    fun enqueue(context: Context, prefs: UserPreferencesRepository) {
        if (!prefs.phoneCalendarEnabled.value || !hasPermission(context)) return
        val request = OneTimeWorkRequestBuilder<PhoneCalendarWorker>().setInitialDelay(2, TimeUnit.SECONDS).build()
        // Saving must never fail because of the calendar: the next change tries again.
        runCatching { WorkManager.getInstance(context).enqueueUniqueWork(WORK, ExistingWorkPolicy.REPLACE, request) }
    }

    /** Makes the calendar equal to the agenda. Safe to repeat. */
    suspend fun run(context: Context, dao: ValutaMiDao, prefs: UserPreferencesRepository): Result<Unit> = locked {
        if (!prefs.phoneCalendarEnabled.value || !hasPermission(context)) return@locked
        val subjects = dao.getAllActiveSubjects().associateBy { it.id }
        val zone = ZoneId.systemDefault()
        val wanted = dao.getAllActiveAgendaEvents().map { CalendarEntry.from(it, subjects[it.subjectId], zone) }.associateBy { it.id }
        val calendarId = findCalendar(context) ?: createCalendar(context)
        val operations = ArrayList<ContentProviderOperation>()
        val present = mutableSetOf<String>()
        context.contentResolver.query(
            Events.CONTENT_URI, arrayOf(Events._ID, Events._SYNC_ID, Events.SYNC_DATA1),
            "${Events.CALENDAR_ID} = ? AND ${Events.DELETED} = 0", arrayOf(calendarId.toString()), null
        )?.use { rows ->
            while (rows.moveToNext()) {
                val uri = asOwner(Events.CONTENT_URI).buildUpon().appendPath(rows.getLong(0).toString()).build()
                val entry = wanted[rows.getString(1)]
                when {
                    entry == null || !present.add(entry.id) -> operations += ContentProviderOperation.newDelete(uri).build()
                    entry.fingerprint != rows.getString(2) ->
                        operations += ContentProviderOperation.newUpdate(uri).withValues(entry.values(calendarId)).build()
                }
            }
        }
        wanted.values.filter { it.id !in present }.forEach {
            operations += ContentProviderOperation.newInsert(asOwner(Events.CONTENT_URI)).withValues(it.values(calendarId)).build()
        }
        operations.chunked(BATCH).forEach { context.contentResolver.applyBatch(CalendarContract.AUTHORITY, ArrayList(it)) }
    }

    /** Removes the ValutaMi calendar with everything in it. */
    suspend fun remove(context: Context): Result<Unit> = locked {
        if (!hasPermission(context)) return@locked
        context.contentResolver.delete(
            asOwner(Calendars.CONTENT_URI),
            "${Calendars.ACCOUNT_NAME} = ? AND ${Calendars.ACCOUNT_TYPE} = ?",
            arrayOf(ACCOUNT, CalendarContract.ACCOUNT_TYPE_LOCAL)
        )
    }

    private suspend fun locked(block: suspend () -> Unit): Result<Unit> = withContext(Dispatchers.IO) {
        mutex.withLock {
            try {
                block()
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    private fun findCalendar(context: Context): Long? = context.contentResolver.query(
        Calendars.CONTENT_URI, arrayOf(Calendars._ID),
        "${Calendars.ACCOUNT_NAME} = ? AND ${Calendars.ACCOUNT_TYPE} = ?", arrayOf(ACCOUNT, CalendarContract.ACCOUNT_TYPE_LOCAL), null
    )?.use { if (it.moveToFirst()) it.getLong(0) else null }

    private fun createCalendar(context: Context): Long {
        val values = ContentValues().apply {
            put(Calendars.ACCOUNT_NAME, ACCOUNT)
            put(Calendars.ACCOUNT_TYPE, CalendarContract.ACCOUNT_TYPE_LOCAL)
            put(Calendars.NAME, ACCOUNT)
            put(Calendars.CALENDAR_DISPLAY_NAME, ACCOUNT)
            put(Calendars.CALENDAR_COLOR, Color.parseColor("#4F46E5"))
            // Read-only in the calendar app: a change made there would be lost at the next update.
            put(Calendars.CALENDAR_ACCESS_LEVEL, Calendars.CAL_ACCESS_READ)
            put(Calendars.OWNER_ACCOUNT, ACCOUNT)
            put(Calendars.VISIBLE, 1)
            put(Calendars.SYNC_EVENTS, 1)
        }
        val uri = context.contentResolver.insert(asOwner(Calendars.CONTENT_URI), values)
        return checkNotNull(uri?.lastPathSegment?.toLongOrNull()) { "Calendar not created" }
    }

    private fun CalendarEntry.values(calendarId: Long) = ContentValues().apply {
        put(Events.CALENDAR_ID, calendarId)
        put(Events._SYNC_ID, id)
        put(Events.SYNC_DATA1, fingerprint)
        put(Events.TITLE, title)
        put(Events.DESCRIPTION, description)
        put(Events.EVENT_LOCATION, place)
        put(Events.DTSTART, startMillis)
        put(Events.DTEND, endMillis)
        put(Events.ALL_DAY, if (allDay) 1 else 0)
        put(Events.EVENT_TIMEZONE, timeZone)
        put(Events.AVAILABILITY, if (allDay) Events.AVAILABILITY_FREE else Events.AVAILABILITY_BUSY)
        val argb = color?.let { runCatching { Color.parseColor(it) }.getOrNull() }
        if (argb != null) put(Events.EVENT_COLOR, argb) else putNull(Events.EVENT_COLOR)
        put(Events.HAS_ALARM, 0) // ValutaMi sends its own reminders.
    }

    private fun asOwner(uri: Uri): Uri = uri.buildUpon()
        .appendQueryParameter(CalendarContract.CALLER_IS_SYNCADAPTER, "true")
        .appendQueryParameter(Calendars.ACCOUNT_NAME, ACCOUNT)
        .appendQueryParameter(Calendars.ACCOUNT_TYPE, CalendarContract.ACCOUNT_TYPE_LOCAL)
        .build()
}

class PhoneCalendarWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as? ValutaMiApplication ?: return Result.failure()
        val done = PhoneCalendarSync.run(app, app.database.dao(), app.preferencesRepository)
        return if (done.isSuccess) Result.success() else if (runAttemptCount < 3) Result.retry() else Result.failure()
    }
}
