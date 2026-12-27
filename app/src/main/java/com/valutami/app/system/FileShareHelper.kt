package com.valutami.app.system

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File

object FileShareHelper {
    fun writeExportFile(context: Context, fileName: String, content: String): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        return File(dir, fileName).apply { writeText(content) }
    }

    /** Exports hold grades and names: once shared, the private copy has no reason to stay. */
    fun deleteExports(context: Context, olderThanMillis: Long) {
        val limit = System.currentTimeMillis() - olderThanMillis
        listOf("exports", "camera").forEach { dir ->
            File(context.cacheDir, dir).listFiles()?.filter { it.lastModified() <= limit }?.forEach { it.delete() }
        }
    }

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}
