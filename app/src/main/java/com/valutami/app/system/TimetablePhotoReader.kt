package com.valutami.app.system

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.valutami.app.domain.timetable.ImportedLesson
import com.valutami.app.domain.timetable.OcrWord
import com.valutami.app.domain.timetable.TimetableOcrLayout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File

data class PhotoReadResult(val lessons: List<ImportedLesson>, val rawText: String)

/** Reads a photo of a timetable entirely on the device: the picture never leaves the phone. */
object TimetablePhotoReader {
    suspend fun read(context: Context, image: Uri): PhotoReadResult = withContext(Dispatchers.Default) {
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            val text = recognizer.process(InputImage.fromFilePath(context, image)).await()
            val words = text.textBlocks.flatMap { it.lines }.flatMap { it.elements }.mapNotNull { element ->
                element.boundingBox?.let { OcrWord(element.text, it.left, it.top, it.right, it.bottom) }
            }
            PhotoReadResult(TimetableOcrLayout.parse(words), TimetableOcrLayout.asText(words))
        } finally {
            recognizer.close()
        }
    }

    private fun captureFile(context: Context) = File(File(context.cacheDir, "camera").apply { mkdirs() }, "orario.jpg")

    fun newCaptureUri(context: Context): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", captureFile(context))

    fun deleteCapture(context: Context) {
        captureFile(context).delete()
    }
}
