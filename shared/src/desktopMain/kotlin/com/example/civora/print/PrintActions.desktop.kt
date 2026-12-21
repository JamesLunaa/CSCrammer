package com.example.civora.print

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.apache.pdfbox.printing.PDFPageable
import java.awt.FileDialog
import java.awt.Frame
import java.awt.print.PrinterJob
import java.io.File

@Composable
actual fun rememberPrintActions(): PrintActions {
    val scope = rememberCoroutineScope()
    return remember(scope) { DesktopPrintActions(scope) }
}

private class DesktopPrintActions(private val scope: CoroutineScope) : PrintActions {

    override fun print(doc: PrintDoc) {
        scope.launch {
            val fonts = loadPdfFontBytes()
            withContext(Dispatchers.IO) {
                runCatching {
                    buildPdfBoxDocument(doc, fonts, PaperSize.Letter).use { pdf ->
                        val job = PrinterJob.getPrinterJob()
                        job.jobName = "CSCrammer · ${doc.title}"
                        job.setPageable(PDFPageable(pdf))
                        // The native print dialog; the user picks the printer and paper there.
                        if (job.printDialog()) job.print()
                    }
                }.onFailure { System.err.println("Print failed: $it") } // TODO(W3): show in the UI
            }
        }
    }

    override fun savePdf(doc: PrintDoc) {
        scope.launch {
            val target = chooseFile(doc.fileName) ?: return@launch
            val fonts = loadPdfFontBytes()
            withContext(Dispatchers.IO) {
                runCatching {
                    buildPdfBoxDocument(doc, fonts, PaperSize.Letter).use { it.save(target) }
                }.onFailure { System.err.println("Saving PDF failed: $it") } // TODO(W3): show in the UI
            }
        }
    }

    /** Native save dialog (runs on the UI thread, where Compose for Desktop's Main dispatcher is). */
    private suspend fun chooseFile(suggested: String): File? = withContext(Dispatchers.Main) {
        val dialog = FileDialog(null as Frame?, "Save as PDF", FileDialog.SAVE).apply {
            file = suggested
            File(System.getProperty("user.home"), "Documents").takeIf { it.isDirectory }?.let { directory = it.path }
            isVisible = true
        }
        val name = dialog.file ?: return@withContext null
        val file = File(dialog.directory, name)
        if (file.extension.equals("pdf", ignoreCase = true)) file else File(file.path + ".pdf")
    }
}
