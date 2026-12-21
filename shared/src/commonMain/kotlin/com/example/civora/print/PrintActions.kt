package com.example.civora.print

import androidx.compose.runtime.Composable
import com.example.civora.resources.Res

/** Print or save a [PrintDoc]. Each platform uses its own print dialog and file picker. */
interface PrintActions {
    fun print(doc: PrintDoc)
    fun savePdf(doc: PrintDoc)
}

@Composable
expect fun rememberPrintActions(): PrintActions

/** The bundled static Archivo cuts, keyed by face. */
internal suspend fun loadPdfFontBytes(): Map<PdfFont, ByteArray> = PdfFont.entries.associateWith { Res.readBytes(it.file) }
