package com.example.civora.print

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
    var notice by remember { mutableStateOf<Notice?>(null) }
    val actions = remember(scope) { DesktopPrintActions(scope) { notice = it } }
    // The outcome, since the native dialogs give no feedback of their own once they close.
    notice?.let { n ->
        AlertDialog(
            onDismissRequest = { notice = null },
            confirmButton = { TextButton(onClick = { notice = null }) { Text("OK") } },
            title = { Text(n.title) },
            text = { Text(n.text) },
        )
    }
    return actions
}

private class Notice(val title: String, val text: String)

private class DesktopPrintActions(
    private val scope: CoroutineScope,
    private val notify: (Notice) -> Unit,
) : PrintActions {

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
                }
            }.onFailure { notify(Notice("Couldn't print", it.message ?: it.toString())) }
        }
    }

    override fun savePdf(doc: PrintDoc) {
        scope.launch {
            val target = chooseFile(doc.fileName) ?: return@launch
            val fonts = loadPdfFontBytes()
            withContext(Dispatchers.IO) {
                runCatching { buildPdfBoxDocument(doc, fonts, PaperSize.Letter).use { it.save(target) } }
            }.onSuccess { notify(Notice("PDF saved", target.path)) }
                .onFailure { notify(Notice("Couldn't save the PDF", it.message ?: it.toString())) }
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
