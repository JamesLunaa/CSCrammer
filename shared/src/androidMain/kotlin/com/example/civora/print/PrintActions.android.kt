package com.example.civora.print

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.FileOutputStream

@Composable
actual fun rememberPrintActions(): PrintActions {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val createDocument = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        val doc = PendingSave.doc
        PendingSave.doc = null
        when {
            uri == null -> Unit
            doc != null -> scope.launch { save(context, doc, uri) }
            else -> {
                // The doc was lost (process restarted while picking): don't leave an empty file behind.
                runCatching { DocumentsContract.deleteDocument(context.contentResolver, uri) }
                Toast.makeText(context, "Couldn't save the PDF", Toast.LENGTH_SHORT).show()
            }
        }
    }
    return remember(context, scope) {
        object : PrintActions {
            override fun print(doc: PrintDoc) {
                val manager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
                // Ask for portrait but leave the paper size to the printer's default. Without this some
                // print dialogs (vivo's "Adaptive") start in landscape.
                val attributes = PrintAttributes.Builder()
                    .setMediaSize(PrintAttributes.MediaSize.UNKNOWN_PORTRAIT)
                    .build()
                manager.print("CSCrammer · ${doc.title}", DocPrintAdapter(context.applicationContext, doc), attributes)
            }

            override fun savePdf(doc: PrintDoc) {
                PendingSave.doc = doc
                createDocument.launch(doc.fileName)
            }
        }
    }
}

/** Process-wide, so the doc survives the activity being recreated (e.g. rotation) while the picker is open. */
private object PendingSave {
    @Volatile var doc: PrintDoc? = null
}

private suspend fun save(context: Context, doc: PrintDoc, uri: Uri) {
    val ok = runCatching {
        val fonts = AndroidPdfFonts.get(context)
        withContext(Dispatchers.Default) {
            val pdf = renderAndroidPdf(doc, fonts, PaperSize.Letter.width, PaperSize.Letter.height)
            withContext(Dispatchers.IO) {
                context.contentResolver.openOutputStream(uri)?.use { it.write(pdf.bytes) } ?: error("No output stream")
            }
        }
    }.isSuccess
    Toast.makeText(context, if (ok) "PDF saved" else "Couldn't save the PDF", Toast.LENGTH_SHORT).show()
}

/** Feeds the system print dialog; re-renders whenever the user changes the paper size. */
private class DocPrintAdapter(private val context: Context, private val doc: PrintDoc) : PrintDocumentAdapter() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var layoutJob: Job? = null
    private var rendered: RenderedPdf? = null

    override fun onLayout(
        oldAttributes: PrintAttributes?,
        newAttributes: PrintAttributes,
        cancellationSignal: CancellationSignal,
        callback: LayoutResultCallback,
        extras: Bundle?,
    ) {
        layoutJob?.cancel()
        if (cancellationSignal.isCanceled) {
            callback.onLayoutCancelled()
            return
        }
        // Lay out at exactly the size and orientation the dialog asks for; the layout adapts to any page.
        val media = newAttributes.mediaSize ?: PrintAttributes.MediaSize.NA_LETTER
        val width = media.widthMils * 72f / 1000f
        val height = media.heightMils * 72f / 1000f
        val job = scope.launch {
            val result = runCatching {
                val fonts = AndroidPdfFonts.get(context)
                withContext(Dispatchers.Default) { renderAndroidPdf(doc, fonts, width, height) }
            }
            result.onSuccess { pdf ->
                rendered = pdf
                val info = PrintDocumentInfo.Builder(doc.fileName)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(pdf.pages)
                    .build()
                callback.onLayoutFinished(info, true)
            }.onFailure { callback.onLayoutFailed(it.message) }
        }
        layoutJob = job
        cancellationSignal.setOnCancelListener {
            job.cancel()
            callback.onLayoutCancelled()
        }
    }

    override fun onWrite(
        pages: Array<out PageRange>,
        destination: ParcelFileDescriptor,
        cancellationSignal: CancellationSignal,
        callback: WriteResultCallback,
    ) {
        val pdf = rendered ?: return callback.onWriteFailed("Nothing to print")
        runCatching {
            FileOutputStream(destination.fileDescriptor).use { it.write(pdf.bytes) }
        }.onSuccess {
            // Every page was written; the print system picks the requested ones.
            callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
        }.onFailure { callback.onWriteFailed(it.message) }
    }

    override fun onFinish() {
        scope.cancel()
    }
}
