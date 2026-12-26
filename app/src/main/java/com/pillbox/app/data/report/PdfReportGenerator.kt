package com.pillbox.app.data.report

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.pillbox.app.domain.model.ReportData
import com.pillbox.app.util.formatDateLong
import com.pillbox.app.util.formatDateTime
import java.io.IOException

/**
 * Local, offline PDF report writer built on Android's PdfDocument. No library, network or cloud
 * service is involved. The generated document contains exactly the locally stored data.
 */
object PdfReportGenerator {
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 40f
    private const val CONTENT_WIDTH = PAGE_WIDTH - 2 * MARGIN
    private const val BOTTOM = PAGE_HEIGHT - 46f

    private const val COLOR_TEXT = 0xFF10231C.toInt()
    private const val COLOR_SECONDARY = 0xFF62716B.toInt()
    private const val COLOR_PRIMARY = 0xFF0D7A5F.toInt()
    private const val COLOR_LINE = 0xFFDCE7E1.toInt()
    private const val COLOR_WARNING = 0xFFB26A12.toInt()
    private const val COLOR_PANEL = 0xFFF1F7F4.toInt()

    fun writeReport(context: Context, report: ReportData, uri: Uri) {
        val document = buildDocument(report)
        try {
            val stream = context.contentResolver.openOutputStream(uri)
                ?: throw IOException("Could not open the selected file")
            stream.use { out ->
                document.writeTo(out)
            }
        } finally {
            document.close()
        }
    }

    fun buildDocument(report: ReportData): PdfDocument {
        val document = PdfDocument()
        val writer = Writer(document, report)
        writer.start()
        writer.drawPatientAndSummary()
        writer.drawMedications()
        writer.drawInventory()
        writer.drawEvents()
        writer.finish()
        return document
    }

    private class Writer(private val document: PdfDocument, private val report: ReportData) {
        private var page: PdfDocument.Page? = null
        private var canvas: Canvas? = null
        private var y = MARGIN
        private var pageNumber = 0

        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        fun start() = startPage()

        fun finish() {
            finishPage()
        }

        private fun startPage() {
            pageNumber++
            val newPage = document.startPage(
                PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            )
            page = newPage
            canvas = newPage.canvas
            y = MARGIN
            drawTopBanner()
        }

        private fun finishPage() {
            val c = canvas ?: return
            val p = page ?: return
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 0.8f
            paint.color = COLOR_LINE
            c.drawLine(MARGIN, PAGE_HEIGHT - 32f, PAGE_WIDTH - MARGIN, PAGE_HEIGHT - 32f, paint)
            paint.style = Paint.Style.FILL
            paint.color = COLOR_SECONDARY
            paint.textSize = 8.5f
            paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            c.drawText("Generated locally by Pillbox · Offline medication report", MARGIN, PAGE_HEIGHT - 18f, paint)
            val pageLabel = "Page $pageNumber"
            c.drawText(pageLabel, PAGE_WIDTH - MARGIN - paint.measureText(pageLabel), PAGE_HEIGHT - 18f, paint)
            document.finishPage(p)
            page = null
            canvas = null
        }

        private fun ensureSpace(height: Float) {
            if (y + height > BOTTOM) {
                finishPage()
                startPage()
            }
        }

        private fun drawTopBanner() {
            val c = canvas ?: return
            paint.style = Paint.Style.FILL
            paint.color = COLOR_PRIMARY
            c.drawRoundRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 52f, 12f, 12f, paint)
            paint.color = Color.WHITE
            paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            paint.textSize = 19f
            c.drawText("Pillbox", MARGIN + 16f, y + 23f, paint)
            paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            paint.textSize = 10.5f
            c.drawText("Doctor-ready medication report", MARGIN + 16f, y + 39f, paint)
            val period = "${formatDateLong(report.fromDate)} – ${formatDateLong(report.toDate)}"
            val periodWidth = paint.measureText(period)
            c.drawText(period, PAGE_WIDTH - MARGIN - 16f - periodWidth, y + 39f, paint)
            y += 68f
        }

        private fun sectionTitle(title: String) {
            ensureSpace(34f)
            val c = canvas ?: return
            paint.style = Paint.Style.FILL
            paint.color = COLOR_PRIMARY
            paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            paint.textSize = 12.5f
            c.drawText(title.uppercase(), MARGIN, y + 12f, paint)
            y += 19f
            paint.color = COLOR_LINE
            c.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 0.8f, paint)
            y += 9f
        }

        private fun textBlock(
            text: String,
            size: Float = 10f,
            bold: Boolean = false,
            color: Int = COLOR_TEXT,
            indent: Float = 0f,
            spacingAfter: Float = 2f
        ) {
            val c = canvas ?: return
            paint.typeface = Typeface.create(Typeface.SANS_SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
            paint.textSize = size
            paint.color = color
            paint.style = Paint.Style.FILL
            val maxWidth = CONTENT_WIDTH - indent
            val lines = wrap(text, paint, maxWidth)
            val lineHeight = size * 1.35f
            for (line in lines) {
                ensureSpace(lineHeight)
                canvas?.let { cc ->
                    paint.typeface = Typeface.create(Typeface.SANS_SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
                    paint.textSize = size
                    paint.color = color
                    cc.drawText(line, MARGIN + indent, y + size, paint)
                }
                y += lineHeight
            }
            y += spacingAfter
        }

        private fun drawPatientAndSummary() {
            sectionTitle("Patient & reporting period")
            textBlock("Patient / profile: ${report.profileName}", size = 11f, bold = true)
            textBlock("Reporting period: ${formatDateLong(report.fromDate)} – ${formatDateLong(report.toDate)} (${report.periodDays} days)")
            textBlock("Generated: ${formatDateTime(report.generatedAt)}")
            y += 4f

            val s = report.summary
            ensureSpace(88f)
            val c = canvas ?: return
            paint.style = Paint.Style.FILL
            paint.color = COLOR_PANEL
            c.drawRoundRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 82f, 10f, 10f, paint)
            paint.color = COLOR_SECONDARY
            paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            paint.textSize = 9.5f
            c.drawText("Adherence for this period", MARGIN + 14f, y + 17f, paint)
            paint.color = COLOR_PRIMARY
            paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            paint.textSize = 26f
            val percent = s.adherencePercent?.let { "$it%" } ?: "—"
            c.drawText(percent, MARGIN + 14f, y + 46f, paint)
            paint.color = COLOR_SECONDARY
            paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            paint.textSize = 9f
            val formulaTop = if (s.resolved == 0) "No resolved scheduled doses in this period" else "${s.takenTotal} taken ÷ ${s.resolved} resolved doses"
            c.drawText(formulaTop, MARGIN + 14f, y + 61f, paint)
            c.drawText("Taken = on time + late. Pending and as-needed doses are excluded.", MARGIN + 14f, y + 73f, paint)

            val columnX = MARGIN + 215f
            val colWidth = (CONTENT_WIDTH - 225f) / 2f
            val entries = listOf(
                "Taken on time" to s.takenOnTime.toString(),
                "Taken late" to s.takenLate.toString(),
                "Skipped" to s.skipped.toString(),
                "Missed" to s.missed.toString()
            )
            entries.forEachIndexed { index, (label, value) ->
                val col = index % 2
                val row = index / 2
                val x = columnX + col * colWidth
                val yy = y + 22f + row * 30f
                paint.color = COLOR_SECONDARY
                paint.textSize = 9f
                paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                c.drawText(label, x, yy, paint)
                paint.color = if (label == "Missed" && s.missed > 0) COLOR_WARNING else COLOR_TEXT
                paint.textSize = 14f
                paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                c.drawText(value, x, yy + 16f, paint)
            }
            y += 96f
        }

        private fun drawMedications() {
            sectionTitle("Medications (${report.medications.size})")
            if (report.medications.isEmpty()) {
                textBlock("No medications recorded for this profile.", color = COLOR_SECONDARY)
                return
            }
            for (med in report.medications) {
                ensureSpace(76f)
                val title = listOf(med.name, med.strengthLabel).filter { it.isNotBlank() }.joinToString(" ")
                textBlock("${title.ifBlank { "Unnamed medicine" }} · ${med.formLabel} · ${med.statusLabel}", size = 10.8f, bold = true, spacingAfter = 1f)
                textBlock("Prescribed dose: ${med.doseLabel}", size = 9.6f, indent = 10f, spacingAfter = 0.5f)
                textBlock("Schedule: ${med.scheduleText}", size = 9.6f, indent = 10f, spacingAfter = 0.5f)
                textBlock("Instruction: ${med.instruction}", size = 9.6f, indent = 10f, spacingAfter = 0.5f)
                textBlock("Treatment: ${med.startDate} → ${med.endDate} · Stock: ${med.stockText}", size = 9.6f, indent = 10f, color = COLOR_SECONDARY, spacingAfter = 7f)
            }
            y += 2f
        }

        private fun drawInventory() {
            if (report.inventory.isEmpty()) return
            sectionTitle("Inventory / refill summary")
            for (item in report.inventory) {
                ensureSpace(30f)
                val titleColor = if (item.isLow) COLOR_WARNING else COLOR_TEXT
                textBlock("${item.name}: ${item.quantityText} · ${item.daysText}${if (item.isLow) " · LOW STOCK" else ""}", size = 10f, bold = true, color = titleColor, spacingAfter = 0.5f)
                textBlock(item.thresholdText, size = 9.2f, indent = 10f, color = COLOR_SECONDARY, spacingAfter = 5f)
            }
            y += 2f
        }

        private fun drawEvents() {
            sectionTitle("Dose event history (${report.events.size})")
            if (report.events.isEmpty()) {
                textBlock("No resolved dose events in this period.", color = COLOR_SECONDARY)
                return
            }
            for (event in report.events) {
                ensureSpace(34f)
                val title = "${event.dateText} · ${event.medicationName} · ${event.doseLabel} · ${event.statusLabel}"
                val color = when {
                    event.statusLabel.contains("Missed") -> COLOR_WARNING
                    event.statusLabel.contains("Skipped") -> COLOR_SECONDARY
                    else -> COLOR_TEXT
                }
                textBlock(title, size = 9.5f, color = color, spacingAfter = 0.5f)
                if (event.note.isNotBlank()) {
                    textBlock(event.note, size = 8.8f, indent = 10f, color = COLOR_SECONDARY, spacingAfter = 1f)
                }
                paint.style = Paint.Style.FILL
                paint.color = COLOR_LINE
                canvas?.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 0.5f, paint)
                y += 4f
            }
        }

        private fun wrap(text: String, paint: Paint, maxWidth: Float): List<String> {
            if (text.isEmpty()) return listOf("")
            val words = text.split(" ")
            val lines = ArrayList<String>()
            var current = StringBuilder()
            for (word in words) {
                val candidate = if (current.isEmpty()) word else "$current $word"
                if (paint.measureText(candidate) <= maxWidth) {
                    current = StringBuilder(candidate)
                } else {
                    if (current.isNotEmpty()) {
                        lines.add(current.toString())
                        current = StringBuilder()
                    }
                    if (paint.measureText(word) <= maxWidth) {
                        current = StringBuilder(word)
                    } else {
                        // Break a very long token character by character.
                        var chunk = StringBuilder()
                        for (ch in word) {
                            if (paint.measureText("$chunk$ch") > maxWidth && chunk.isNotEmpty()) {
                                lines.add(chunk.toString())
                                chunk = StringBuilder()
                            }
                            chunk.append(ch)
                        }
                        current = chunk
                    }
                }
            }
            if (current.isNotEmpty()) lines.add(current.toString())
            if (lines.isEmpty()) lines.add("")
            return lines
        }
    }
}
