package com.projetonirvana.meuremedio.ui.history

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.projetonirvana.meuremedio.data.db.PersonEntity
import com.projetonirvana.meuremedio.util.Fmt
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime

/** Gera o histórico em PDF (A4) e devolve um Intent de compartilhamento. */
object PdfExporter {
    private const val PAGE_W = 595
    private const val PAGE_H = 842
    private const val MARGIN = 40f
    private val COLUMNS = listOf("Remédio" to 0.30f, "Período" to 0.24f, "Idade" to 0.12f, "Dosagem" to 0.20f, "Situação" to 0.14f)

    fun export(context: Context, person: PersonEntity, rows: List<TreatmentRow>, filters: HistoryFilters): Intent {
        val doc = PdfDocument()
        val title = Paint().apply { textSize = 18f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val body = Paint().apply { textSize = 10f; isAntiAlias = true }
        val muted = Paint().apply { textSize = 9f; color = 0xFF55645F.toInt(); isAntiAlias = true }
        val header = Paint().apply { textSize = 9f; typeface = Typeface.DEFAULT_BOLD; color = 0xFF0B5C55.toInt(); isAntiAlias = true }
        val line = Paint().apply { color = 0xFFD9E3E0.toInt(); strokeWidth = 0.8f }

        val width = PAGE_W - 2 * MARGIN
        var pageNumber = 0
        var page: PdfDocument.Page? = null
        var canvas: Canvas? = null
        var y = 0f

        fun drawColumns(c: Canvas, values: List<String>, paint: Paint, top: Float) {
            var x = MARGIN
            COLUMNS.forEachIndexed { i, (_, w) ->
                val colW = width * w - 6
                c.drawText(ellipsize(values[i], paint, colW), x, top, paint)
                x += width * w
            }
        }

        fun newPage() {
            page?.let { doc.finishPage(it) }
            pageNumber++
            page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNumber).create())
            val c = page!!.canvas
            canvas = c
            y = MARGIN + 10
            if (pageNumber == 1) {
                c.drawText("Histórico de remédios — ${person.name}", MARGIN, y, title)
                y += 18
                val birth = LocalDate.ofEpochDay(person.birthEpochDay)
                c.drawText(
                    "Nascimento: ${birth.format(Fmt.date)} (${Fmt.age(birth)}) · Gerado em ${LocalDateTime.now().format(Fmt.date)} pelo app Meu Remédio",
                    MARGIN, y, muted,
                )
                y += 14
                val desc = filters.describe()
                if (desc.isNotEmpty()) {
                    c.drawText(ellipsize("Filtros: $desc", muted, width), MARGIN, y, muted)
                    y += 14
                }
                y += 8
            }
            drawColumns(c, COLUMNS.map { it.first.uppercase() }, header, y)
            y += 6
            c.drawLine(MARGIN, y, PAGE_W - MARGIN, y, line)
            y += 14
        }

        newPage()
        if (rows.isEmpty()) {
            canvas!!.drawText("Nenhum tratamento encontrado.", MARGIN, y, body)
        }
        rows.forEach { r ->
            if (y > PAGE_H - MARGIN - 20) newPage()
            val c = canvas!!
            drawColumns(
                c,
                listOf(
                    r.med.name,
                    "${r.start.format(Fmt.date)} – ${r.end.format(Fmt.date)}",
                    r.ageText,
                    r.dose,
                    r.statusLabel(),
                ),
                body,
                y,
            )
            y += 8
            c.drawLine(MARGIN, y, PAGE_W - MARGIN, y, line)
            y += 14
        }
        canvas?.drawText(
            "O Meu Remédio é uma ferramenta de lembrete e não substitui orientação médica.",
            MARGIN, PAGE_H - MARGIN / 2, muted,
        )
        page?.let { doc.finishPage(it) }

        val dir = File(context.cacheDir, "pdf").apply { mkdirs() }
        val safeName = person.name.replace(Regex("[^A-Za-z0-9À-ÿ]+"), "-").trim('-').ifBlank { "pessoa" }
        val file = File(dir, "historico-$safeName.pdf")
        file.outputStream().use { doc.writeTo(it) }
        doc.close()

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val send = Intent(Intent.ACTION_SEND)
            .setType("application/pdf")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_SUBJECT, "Histórico de remédios — ${person.name}")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return Intent.createChooser(send, "Compartilhar histórico")
    }

    private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 0 && paint.measureText(text, 0, end) + paint.measureText("…") > maxWidth) end--
        return text.substring(0, end) + "…"
    }
}
