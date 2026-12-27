package com.valutami.app.data.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.valutami.app.ValutaMiApplication
import com.valutami.app.data.ValutaMiRepository
import com.valutami.app.data.local.AutoBackupState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Keeps one file up to date every day, in the place the student picked with the system file picker
 * (Google Drive, OneDrive, a memory card…). No account or key is needed: the picker gives access to
 * that file only.
 */
object AutoBackup {
    private const val WORK_NAME = "valutami_auto_backup"
    private const val SNAPSHOTS_TO_KEEP = 5
    private val mutex = Mutex()

    fun suggestedFileName(): String = "ValutaMi backup.json"

    suspend fun enable(context: Context, repository: ValutaMiRepository, uri: Uri): Result<Unit> {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        try {
            context.contentResolver.takePersistableUriPermission(uri, flags)
        } catch (e: SecurityException) {
            return Result.failure(IOException("Qui la copia non si può aggiornare da sola. Scegli Drive o una cartella del telefono."))
        }
        repository.prefs.autoBackupState().value.uri?.takeIf { it != uri.toString() }?.let { release(context, it) }
        val name = withContext(Dispatchers.IO) { displayName(context, uri) }
        repository.prefs.setAutoBackup(AutoBackupState(uri = uri.toString(), fileName = name))
        schedule(context)
        return run(context, repository)
    }

    fun disable(context: Context, repository: ValutaMiRepository) {
        repository.prefs.autoBackupState().value.uri?.let { release(context, it) }
        repository.prefs.setAutoBackup(AutoBackupState())
        cancel(context)
    }

    fun cancel(context: Context) {
        runCatching { WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME) }
    }

    /** Writes the copy now and reads it back, so "saved" always means that the file is really there. */
    suspend fun run(context: Context, repository: ValutaMiRepository): Result<Unit> = mutex.withLock {
        val state = repository.prefs.autoBackupState().value
        val uri = state.uri?.let(Uri::parse) ?: return Result.failure(IllegalStateException("Nessuna copia automatica attiva."))
        // An empty app must never replace a full copy.
        if (!repository.hasData()) return Result.success(Unit)
        val error: String? = try {
            val json = repository.buildBackupJson()
            withContext(Dispatchers.IO) {
                saveSnapshot(context, "giornaliera", json)
                val stream = context.contentResolver.openOutputStream(uri, "wt") ?: throw IOException("no stream")
                stream.bufferedWriter().use { it.write(json) }
                val written = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                if (written != json) throw IOException("incomplete copy")
            }
            null
        } catch (e: CancellationException) {
            throw e
        } catch (e: SecurityException) {
            "Non posso più aprire il file. Scegli di nuovo dove salvarlo."
        } catch (e: java.io.FileNotFoundException) {
            "Il file non c'è più. Scegli di nuovo dove salvarlo."
        } catch (e: Exception) {
            "L'ultima copia non è riuscita. Riprovo da solo più tardi."
        }
        repository.prefs.setAutoBackup(
            if (error == null) state.copy(lastSuccessMillis = System.currentTimeMillis(), lastError = null) else state.copy(lastError = error)
        )
        return if (error == null) Result.success(Unit) else Result.failure(IOException(error))
    }

    /** Copies kept inside the app, in case an import or a restore goes wrong. */
    fun saveSnapshot(context: Context, reason: String, json: String) {
        val dir = snapshotDir(context).apply { mkdirs() }
        val target = File(dir, "${System.currentTimeMillis()}-$reason.json")
        val temp = File(dir, target.name + ".tmp")
        temp.writeText(json)
        temp.renameTo(target)
        dir.listFiles()?.filter { it.extension == "json" }?.sortedByDescending { it.name }?.drop(SNAPSHOTS_TO_KEEP)?.forEach { it.delete() }
    }

    fun deleteSnapshots(context: Context) {
        snapshotDir(context).deleteRecursively()
    }

    private fun snapshotDir(context: Context) = File(context.noBackupFilesDir, "copie")

    private fun schedule(context: Context) {
        val request = PeriodicWorkRequestBuilder<AutoBackupWorker>(1, TimeUnit.DAYS).setInitialDelay(1, TimeUnit.DAYS).build()
        runCatching {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
        }
    }

    private fun release(context: Context, uri: String) {
        runCatching {
            context.contentResolver.releasePersistableUriPermission(
                Uri.parse(uri),
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }
    }

    private fun displayName(context: Context, uri: Uri): String = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        }
    }.getOrNull() ?: suggestedFileName()
}

class AutoBackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as? ValutaMiApplication ?: return Result.failure()
        if (app.preferencesRepository.autoBackupState().value.uri == null) return Result.success()
        return if (AutoBackup.run(app, app.repository).isSuccess || runAttemptCount >= 3) Result.success() else Result.retry()
    }
}
