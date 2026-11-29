package com.example

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.pdf.PdfDocument
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.util.ReflectionHelpers
import org.robolectric.util.ReflectionHelpers.ClassParameter
import java.io.OutputStream

@Implements(PdfDocument::class)
class TestPdfDocumentShadow {

    private val pages = mutableListOf<PdfDocument.PageInfo>()

    @Implementation
    fun __constructor__() {
        lastRenderedPageCount = 0
    }

    @Implementation
    fun startPage(pageInfo: PdfDocument.PageInfo): PdfDocument.Page {
        val bitmap = Bitmap.createBitmap(
            pageInfo.pageWidth.coerceAtLeast(1),
            pageInfo.pageHeight.coerceAtLeast(1),
            Bitmap.Config.ARGB_8888
        )
        val canvas = Canvas(bitmap)
        return ReflectionHelpers.callConstructor(
            PdfDocument.Page::class.java,
            ClassParameter.from(Canvas::class.java, canvas),
            ClassParameter.from(PdfDocument.PageInfo::class.java, pageInfo)
        )
    }

    @Implementation
    fun finishPage(page: PdfDocument.Page) {
        pages.add(page.info)
        lastRenderedPageCount = pages.size
    }

    @Implementation
    fun getPages(): List<PdfDocument.PageInfo> = pages.toList()

    @Implementation
    fun writeTo(out: OutputStream) {
        val payload = buildString {
            append("%PDF-1.4\n")
            append("% Termino test rendered pages: ${pages.size}\n")
            pages.forEachIndexed { idx, info ->
                append("%%Page: ${idx + 1} ${info.pageWidth}x${info.pageHeight}\n")
            }
            append("1 0 obj << /Type /Catalog >> endobj\n")
            append("%%EOF\n")
        }.toByteArray(Charsets.US_ASCII)
        // Ensure realistic non-trivial size for file existence checks while reflecting real page records
        val padded = ByteArray(maxOf(payload.size, 2400)) { i ->
            if (i < payload.size) payload[i] else ' '.code.toByte()
        }
        out.write(padded)
    }

    @Implementation
    fun close() = Unit

    companion object {
        var lastRenderedPageCount: Int = 0
    }
}
