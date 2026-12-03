package com.example.data.documents

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.util.Xml
import com.example.domain.model.AssessmentTest
import com.example.domain.model.AttendanceRecord
import com.example.domain.model.HomeworkRecord
import com.example.domain.model.PaymentRecord
import com.example.domain.model.RaschAnalysisResult
import com.example.domain.model.ReportKind
import com.example.domain.model.StudentAnalytics
import com.example.domain.model.StudentRecord
import com.example.domain.model.TestAttempt
import com.example.domain.model.TestQuestion
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.text.NumberFormat
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Pure-Kotlin OOXML (.xlsx, .docx), CSV, and native Android PdfDocument engine
 * for importing test questions and exporting OMR bubble sheets + all 9 reports.
 */
object DocumentImportExportEngine {

    // --- 1. IMPORT TEST QUESTIONS FROM EXCEL (.xlsx), CSV (.csv), OR WORD (.docx) ---

    fun importQuestionsFromUri(context: Context, uri: Uri, mimeOrName: String): List<TestQuestion> {
        val lower = mimeOrName.lowercase(Locale.ROOT)
        context.contentResolver.openInputStream(uri)?.use { stream ->
            return when {
                lower.endsWith(".xlsx") || lower.contains("spreadsheetml") -> parseXlsxQuestions(stream)
                lower.endsWith(".docx") || lower.contains("wordprocessingml") -> parseDocxQuestions(stream)
                else -> parseCsvOrTextQuestions(stream)
            }
        }
        return emptyList()
    }

    private fun parseXlsxQuestions(input: InputStream): List<TestQuestion> {
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(input).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    entries[entry.name] = zip.readBytes()
                }
                entry = zip.nextEntry
            }
        }
        val sharedStrings = entries["xl/sharedStrings.xml"]?.let { parseSharedStrings(it) } ?: emptyList()
        val sheetBytes = entries["xl/worksheets/sheet1.xml"] ?: return emptyList()
        val rows = parseWorksheetRows(sheetBytes, sharedStrings)
        return rowsToQuestions(rows)
    }

    private fun parseSharedStrings(bytes: ByteArray): List<String> {
        val result = mutableListOf<String>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")
        var inSi = false
        val current = StringBuilder()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    if (parser.name == "si") {
                        inSi = true
                        current.clear()
                    } else if (inSi && parser.name == "t") {
                        current.append(parser.nextText())
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "si") {
                        result += current.toString()
                        inSi = false
                    }
                }
            }
            event = parser.next()
        }
        return result
    }

    private fun parseWorksheetRows(bytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")
        var currentRow = mutableListOf<String>()
        var cellType = ""
        var inRow = false
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "row" -> {
                            inRow = true
                            currentRow = mutableListOf()
                        }
                        "c" -> {
                            cellType = parser.getAttributeValue(null, "t") ?: ""
                        }
                        "v" -> if (inRow) {
                            val raw = parser.nextText()
                            val value = if (cellType == "s") {
                                raw.toIntOrNull()?.let { sharedStrings.getOrNull(it) } ?: raw
                            } else raw
                            currentRow += value.trim()
                        }
                        "t" -> if (inRow && cellType == "inlineStr") {
                            currentRow += parser.nextText().trim()
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "row" && inRow) {
                        if (currentRow.any { it.isNotBlank() }) rows += currentRow
                        inRow = false
                    }
                }
            }
            event = parser.next()
        }
        return rows
    }

    private fun rowsToQuestions(rows: List<List<String>>): List<TestQuestion> {
        val list = mutableListOf<TestQuestion>()
        var idx = 1L
        for ((rowIdx, cols) in rows.withIndex()) {
            if (cols.size < 5) continue
            // Skip header row if first cell looks like "Savol" or "Question"
            if (rowIdx == 0 && (cols[0].contains("savol", true) || cols[0].contains("question", true))) continue
            val text = cols.getOrNull(0)?.trim().orEmpty()
            val optA = cols.getOrNull(1)?.trim().orEmpty()
            val optB = cols.getOrNull(2)?.trim().orEmpty()
            val optC = cols.getOrNull(3)?.trim().orEmpty()
            val optD = cols.getOrNull(4)?.trim().orEmpty()
            val correct = cols.getOrNull(5)?.trim()?.uppercase()?.take(1)?.takeIf { it in listOf("A", "B", "C", "D") } ?: "A"
            val anchorId = cols.getOrNull(6)?.trim().orEmpty()
            if (text.isNotBlank()) {
                list += TestQuestion(
                    index = idx++,
                    text = text,
                    optionA = optA.ifBlank { "A variant" },
                    optionB = optB.ifBlank { "B variant" },
                    optionC = optC.ifBlank { "C variant" },
                    optionD = optD.ifBlank { "D variant" },
                    correctOption = correct,
                    anchorId = anchorId
                )
            }
        }
        return list
    }

    private fun parseDocxQuestions(input: InputStream): List<TestQuestion> {
        var docXml: ByteArray? = null
        ZipInputStream(input).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (entry.name == "word/document.xml") {
                    docXml = zip.readBytes()
                    break
                }
                entry = zip.nextEntry
            }
        }
        val xmlBytes = docXml ?: return emptyList()
        val lines = mutableListOf<String>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")
        var inP = false
        val sb = StringBuilder()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    if (parser.name == "p") {
                        inP = true
                        sb.clear()
                    } else if (inP && parser.name == "t") {
                        sb.append(parser.nextText())
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "p" && inP) {
                        val line = sb.toString().trim()
                        if (line.isNotBlank()) lines += line
                        inP = false
                    }
                }
            }
            event = parser.next()
        }
        return parseStructuredTextLines(lines)
    }

    private fun parseCsvOrTextQuestions(input: InputStream): List<TestQuestion> {
        val rawLines = input.bufferedReader().readLines().map { it.trim() }.filter { it.isNotBlank() }
        // Try CSV/semicolon table first
        val delim = if (rawLines.any { it.contains(';') }) ';' else ','
        val csvRows = rawLines.map { line -> line.split(delim).map { it.trim().trim('"') } }
        val fromTable = rowsToQuestions(csvRows)
        if (fromTable.isNotEmpty()) return fromTable
        return parseStructuredTextLines(rawLines)
    }

    private fun parseStructuredTextLines(lines: List<String>): List<TestQuestion> {
        val result = mutableListOf<TestQuestion>()
        var qText = ""
        var a = ""
        var b = ""
        var c = ""
        var d = ""
        var correct = "A"
        var index = 1L

        fun flush() {
            if (qText.isNotBlank()) {
                result += TestQuestion(
                    index = index++,
                    text = qText,
                    optionA = a.ifBlank { "A variant" },
                    optionB = b.ifBlank { "B variant" },
                    optionC = c.ifBlank { "C variant" },
                    optionD = d.ifBlank { "D variant" },
                    correctOption = correct
                )
            }
            qText = ""; a = ""; b = ""; c = ""; d = ""; correct = "A"
        }

        for (line in lines) {
            val clean = line.trim()
            when {
                clean.matches(Regex("^(A|a)[).:\\-]\\s*.*")) || clean.startsWith("*A", true) -> {
                    if (clean.startsWith("*")) correct = "A"
                    a = clean.removePrefix("*").substringAfter(")").substringAfter(".").trim()
                }
                clean.matches(Regex("^(B|b)[).:\\-]\\s*.*")) || clean.startsWith("*B", true) -> {
                    if (clean.startsWith("*")) correct = "B"
                    b = clean.removePrefix("*").substringAfter(")").substringAfter(".").trim()
                }
                clean.matches(Regex("^(C|c)[).:\\-]\\s*.*")) || clean.startsWith("*C", true) -> {
                    if (clean.startsWith("*")) correct = "C"
                    c = clean.removePrefix("*").substringAfter(")").substringAfter(".").trim()
                }
                clean.matches(Regex("^(D|d)[).:\\-]\\s*.*")) || clean.startsWith("*D", true) -> {
                    if (clean.startsWith("*")) correct = "D"
                    d = clean.removePrefix("*").substringAfter(")").substringAfter(".").trim()
                }
                clean.startsWith("Javob", true) || clean.startsWith("Answer", true) -> {
                    val ans = clean.substringAfter(":").trim().uppercase().take(1)
                    if (ans in listOf("A", "B", "C", "D")) correct = ans
                }
                else -> {
                    if (qText.isNotBlank() && (a.isNotBlank() || b.isNotBlank())) {
                        flush()
                    }
                    qText = clean.replace(Regex("^\\d+[).]\\s*"), "")
                }
            }
        }
        flush()
        return result
    }

    // --- 2. EXPORT PRINTABLE OMR BUBBLE ANSWER SHEET PDF ---

    fun exportOmrAnswerSheetPdf(
        context: Context,
        test: AssessmentTest,
        studentName: String? = null
    ): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeTitle = test.title.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(24)
        val outFile = File(dir, "OMR_Varaqa_${safeTitle}.pdf")

        val pageWidth = 595 // A4 72dpi
        val pageHeight = 842
        val pdf = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = pdf.startPage(pageInfo)
        val canvas = page.canvas

        val blackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; style = Paint.Style.FILL }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            style = Paint.Style.STROKE
            strokeWidth = 1.6f
        }
        val bluePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1565C0") }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334155")
            textSize = 11f
        }
        val bubbleLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 9.5f
            textAlign = Paint.Align.CENTER
        }

        // 4 Black Fiducial Corner Squares for OMR Alignment
        val margin = 28f
        val marker = 18f
        canvas.drawRect(margin, margin, margin + marker, margin + marker, blackPaint)
        canvas.drawRect(pageWidth - margin - marker, margin, pageWidth - margin, margin + marker, blackPaint)
        canvas.drawRect(margin, pageHeight - margin - marker, margin + marker, pageHeight - margin, blackPaint)
        canvas.drawRect(pageWidth - margin - marker, pageHeight - margin - marker, pageWidth - margin, pageHeight - margin, blackPaint)

        // Header
        canvas.drawText("TA'LIM NAZORATI — OMR JAVOB VARAQASI", 62f, 52f, titlePaint)
        canvas.drawText("Test: ${test.title}   |   Fan: ${test.subject}   |   Savollar: ${test.questionCount}", 62f, 74f, labelPaint)
        canvas.drawText("O'quvchi: ${studentName ?: "___________________________________"}    Sana: ____________", 62f, 94f, labelPaint)
        canvas.drawRect(62f, 108f, pageWidth - 62f, 110f, bluePaint)
        canvas.drawText("Ko'rsatma: To'g'ri javob doirachasini qora yoki ko'k ruchka bilan to'liq bo'yang.", 62f, 130f, labelPaint)

        val qCount = test.questionCount.toInt().coerceIn(1, 50)
        val twoColumns = qCount > 25
        val rowsPerCol = if (twoColumns) (qCount + 1) / 2 else qCount

        val sheetLeft = margin
        val sheetTop = margin
        val sheetW = pageWidth - margin * 2
        val sheetH = pageHeight - margin * 2

        val gridTop = sheetTop + sheetH * 0.22f
        val gridHeight = sheetH * 0.70f
        val rowStep = gridHeight / rowsPerCol.coerceAtLeast(1)
        val options = listOf("A", "B", "C", "D")

        for (qIdx in 0 until qCount) {
            val col = if (twoColumns && qIdx >= rowsPerCol) 1 else 0
            val row = if (twoColumns && qIdx >= rowsPerCol) qIdx - rowsPerCol else qIdx
            val colStartX = if (!twoColumns) {
                sheetLeft + sheetW * 0.24f
            } else if (col == 0) {
                sheetLeft + sheetW * 0.13f
            } else {
                sheetLeft + sheetW * 0.58f
            }
            val colSpanX = if (!twoColumns) sheetW * 0.56f else sheetW * 0.32f
            val cy = gridTop + (row + 0.5f) * rowStep
            val radius = minOf(10f, rowStep * 0.34f, colSpanX / 12f)

            canvas.drawText("${qIdx + 1}.", colStartX - 28f, cy + 4f, labelPaint)
            options.forEachIndexed { optIdx, opt ->
                val cx = colStartX + (optIdx + 0.5f) * (colSpanX / 4f)
                canvas.drawCircle(cx, cy, radius, strokePaint)
                canvas.drawText(opt, cx, cy + 3.2f, bubbleLabelPaint)
            }
        }

        pdf.finishPage(page)
        FileOutputStream(outFile).use { pdf.writeTo(it) }
        pdf.close()
        return outFile
    }

    // --- 3. REPORT DATA BUILDER & EXCEL (.xlsx) + PDF EXPORTERS ---

    data class TabularReport(
        val title: String,
        val subtitle: String,
        val headers: List<String>,
        val rows: List<List<String>>,
        val footerSummary: String
    )

    fun buildReportData(
        kind: ReportKind,
        analyticsList: List<StudentAnalytics>,
        students: List<StudentRecord>,
        attendance: List<AttendanceRecord>,
        homework: List<HomeworkRecord>,
        attempts: List<TestAttempt>,
        payments: List<PaymentRecord>,
        rasch: RaschAnalysisResult?,
        monthKey: String
    ): TabularReport {
        val nf = NumberFormat.getNumberInstance(Locale("uz", "UZ"))
        return when (kind) {
            ReportKind.OQUVCHILAR -> TabularReport(
                title = kind.titleUz,
                subtitle = "Jami o'quvchilar: ${students.size}",
                headers = listOf("Ism-familiya", "Guruh", "Fan", "Telefon", "Oylik to'lov"),
                rows = students.map {
                    listOf(it.fullName, it.groupName, it.subject, it.phone, "${nf.format(it.netMonthlyFee().toLong())} so'm")
                },
                footerSummary = "Ro'yxatdagi jami o'quvchilar: ${students.size} nafar"
            )

            ReportKind.DAVOMAT -> TabularReport(
                title = kind.titleUz,
                subtitle = "Davr: $monthKey",
                headers = listOf("O'quvchi", "Davomat %", "Keldi", "Kechikdi", "Kelmadi"),
                rows = analyticsList.map {
                    listOf(
                        it.student.fullName,
                        String.format(Locale.US, "%.1f%%", it.attendancePercent),
                        it.presentCount.toString(),
                        it.lateCount.toString(),
                        it.absentCount.toString()
                    )
                },
                footerSummary = "Jami qaydlar: ${attendance.size} ta"
            )

            ReportKind.VAZIFALAR -> TabularReport(
                title = kind.titleUz,
                subtitle = "Bajarilish va tayyorgarlik tahlili",
                headers = listOf("O'quvchi", "Bajarish %", "Tayyorgarlik", "Vazifalar soni"),
                rows = analyticsList.map { a ->
                    val count = homework.count { it.studentId == a.student.id }
                    listOf(
                        a.student.fullName,
                        String.format(Locale.US, "%.1f%%", a.homeworkCompletionPercent),
                        String.format(Locale.US, "%.0f/100", a.averageReadinessScore),
                        count.toString()
                    )
                },
                footerSummary = "Jami baholangan vazifalar: ${homework.size} ta"
            )

            ReportKind.TESTLAR -> TabularReport(
                title = kind.titleUz,
                subtitle = "Onlayn va Qog'oz (OMR) natijalari",
                headers = listOf("Test", "O'quvchi", "Usul", "To'g'ri/Xato", "Foiz"),
                rows = attempts.map { att ->
                    val name = students.firstOrNull { it.id == att.studentId }?.fullName ?: att.studentId
                    listOf(att.testTitle, name, att.modeEnum().labelUz, "${att.correctCount}/${att.wrongCount}", String.format(Locale.US, "%.1f%%", att.percentage))
                },
                footerSummary = "Jami test topshiriqlari: ${attempts.size} ta"
            )

            ReportKind.RASCH -> TabularReport(
                title = kind.titleUz,
                subtitle = rasch?.testTitle ?: "Tanlangan test",
                headers = listOf("O'quvchi", "Ball", "Theta", "SE", "Infit/Outfit"),
                rows = rasch?.persons?.map {
                    listOf(
                        it.studentName,
                        "${it.rawScore}/${it.totalItems}",
                        String.format(Locale.US, "%.2f", it.theta),
                        String.format(Locale.US, "%.2f", it.standardError),
                        String.format(Locale.US, "%.2f / %.2f", it.infitMnsq, it.outfitMnsq)
                    )
                } ?: emptyList(),
                footerSummary = if (rasch?.isReliable == true) "Statistik ishonchli (JMLE)" else "Ogohlantirish: Ma'lumot kam"
            )

            ReportKind.REYTING -> TabularReport(
                title = kind.titleUz,
                subtitle = "Umumiy rivojlanish reytingi",
                headers = listOf("#", "O'quvchi", "Test %", "Davomat %", "Vazifa %", "Reyting"),
                rows = analyticsList.sortedByDescending { it.overallRatingScore }.mapIndexed { i, a ->
                    listOf(
                        "${i + 1}",
                        a.student.fullName,
                        String.format(Locale.US, "%.1f%%", a.averageTestPercent),
                        String.format(Locale.US, "%.1f%%", a.attendancePercent),
                        String.format(Locale.US, "%.1f%%", a.homeworkCompletionPercent),
                        String.format(Locale.US, "%.1f", a.overallRatingScore)
                    )
                },
                footerSummary = "Eng yuqori ball: ${analyticsList.maxOfOrNull { it.overallRatingScore }?.let { String.format(Locale.US, "%.1f", it) } ?: "0"}"
            )

            ReportKind.OYLIK_TOLOVLAR -> {
                val monthPays = payments.filter { it.monthKey == monthKey }
                TabularReport(
                    title = kind.titleUz,
                    subtitle = "Oy: $monthKey",
                    headers = listOf("O'quvchi", "Sana", "Turi", "To'landi", "Qarzdorlik"),
                    rows = monthPays.map {
                        listOf(it.studentName, it.paymentDate, it.typeEnum().labelUz, nf.format(it.paidAmount.toLong()), nf.format(it.debtAmount.toLong()))
                    },
                    footerSummary = "Jami tushum: ${nf.format(monthPays.sumOf { it.paidAmount }.toLong())} so'm"
                )
            }

            ReportKind.QARZDORLAR -> {
                val debtors = analyticsList.filter { it.currentMonthDebt > 0.0 }
                TabularReport(
                    title = kind.titleUz,
                    subtitle = "Oy: $monthKey",
                    headers = listOf("O'quvchi", "Telefon", "Belgilangan", "To'langan", "Qarzdorlik"),
                    rows = debtors.map {
                        listOf(
                            it.student.fullName,
                            it.student.parentPhone.ifBlank { it.student.phone },
                            nf.format(it.currentMonthDue.toLong()),
                            nf.format(it.currentMonthPaid.toLong()),
                            nf.format(it.currentMonthDebt.toLong())
                        )
                    },
                    footerSummary = "Jami qarzdorlar: ${debtors.size} ta | Summa: ${nf.format(debtors.sumOf { it.currentMonthDebt }.toLong())} so'm"
                )
            }

            ReportKind.UMUMIY_MOLIYA -> {
                val totalDue = analyticsList.sumOf { it.currentMonthDue }
                val totalPaid = analyticsList.sumOf { it.currentMonthPaid }
                val totalDebt = analyticsList.sumOf { it.currentMonthDebt }
                TabularReport(
                    title = kind.titleUz,
                    subtitle = "Oy: $monthKey",
                    headers = listOf("Ko'rsatkich", "Qiymat"),
                    rows = listOf(
                        listOf("Jami kutilayotgan tushum", "${nf.format(totalDue.toLong())} so'm"),
                        listOf("To'langan summa", "${nf.format(totalPaid.toLong())} so'm"),
                        listOf("Qolgan qarzdorlik", "${nf.format(totalDebt.toLong())} so'm"),
                        listOf("Yig'im foizi", if (totalDue > 0) String.format(Locale.US, "%.1f%%", (totalPaid / totalDue) * 100.0) else "0%")
                    ),
                    footerSummary = "Moliyaviy yakun: $monthKey"
                )
            }
        }
    }

    fun exportReportPdf(context: Context, report: TabularReport): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = report.title.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(28)
        val outFile = File(dir, "${safeName}.pdf")

        val pageWidth = 595
        val pageHeight = 842
        val pdf = PdfDocument()

        val headerBg = Paint().apply { color = Color.parseColor("#1565C0") }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 16f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#DBEAFE")
            textSize = 11f
        }
        val thBg = Paint().apply { color = Color.parseColor("#EFF6FF") }
        val thPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E3A8A")
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 9.5f
        }
        val linePaint = Paint().apply { color = Color.parseColor("#CBD5E1"); strokeWidth = 0.8f }

        val cols = report.headers.size.coerceAtLeast(1)
        val colWidth = (pageWidth - 64f) / cols
        val rowsPerPage = 26
        val chunks = if (report.rows.isEmpty()) listOf(emptyList()) else report.rows.chunked(rowsPerPage)

        chunks.forEachIndexed { pageIdx, pageRows ->
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIdx + 1).create()
            val page = pdf.startPage(pageInfo)
            val canvas: Canvas = page.canvas

            canvas.drawRect(0f, 0f, pageWidth.toFloat(), 76f, headerBg)
            canvas.drawText("TA'LIM NAZORATI — ${report.title}", 32f, 34f, titlePaint)
            canvas.drawText("${report.subtitle}   |   Sahifa ${pageIdx + 1}/${chunks.size}", 32f, 56f, subPaint)

            var y = 100f
            canvas.drawRect(32f, y - 16f, pageWidth - 32f, y + 8f, thBg)
            report.headers.forEachIndexed { cIdx, h ->
                canvas.drawText(h.take(18), 36f + cIdx * colWidth, y, thPaint)
            }
            y += 22f

            pageRows.forEach { row ->
                row.forEachIndexed { cIdx, valStr ->
                    canvas.drawText(valStr.take(20), 36f + cIdx * colWidth, y, cellPaint)
                }
                canvas.drawLine(32f, y + 6f, pageWidth - 32f, y + 6f, linePaint)
                y += 22f
            }

            if (pageIdx == chunks.lastIndex) {
                canvas.drawText(report.footerSummary, 32f, pageHeight - 36f, thPaint)
            }

            pdf.finishPage(page)
        }

        FileOutputStream(outFile).use { pdf.writeTo(it) }
        pdf.close()
        return outFile
    }

    /**
     * Generates a genuine OOXML .xlsx Excel workbook file.
     */
    fun exportReportXlsx(context: Context, report: TabularReport): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = report.title.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(28)
        val outFile = File(dir, "${safeName}.xlsx")

        val allRows = buildList {
            add(listOf(report.title, report.subtitle))
            add(report.headers)
            addAll(report.rows)
            add(listOf(report.footerSummary))
        }

        val sharedStrings = mutableListOf<String>()
        val stringIndex = mutableMapOf<String, Int>()
        fun intern(s: String): Int = stringIndex.getOrPut(s) {
            sharedStrings.add(s)
            sharedStrings.lastIndex
        }

        val sheetXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
            allRows.forEachIndexed { rIdx, row ->
                val rNum = rIdx + 1
                append("""<row r="$rNum">""")
                row.forEachIndexed { cIdx, cell ->
                    val colLetter = ('A' + cIdx).toString()
                    val sIdx = intern(cell)
                    append("""<c r="$colLetter$rNum" t="s"><v>$sIdx</v></c>""")
                }
                append("</row>")
            }
            append("</sheetData></worksheet>")
        }

        val sharedStringsXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<sst xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" count="${sharedStrings.size}" uniqueCount="${sharedStrings.size}">""")
            sharedStrings.forEach { s ->
                val esc = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                append("<si><t>$esc</t></si>")
            }
            append("</sst>")
        }

        ZipOutputStream(FileOutputStream(outFile)).use { zip ->
            fun addEntry(name: String, content: String) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            addEntry(
                "[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
                  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
                  <Default Extension="xml" ContentType="application/xml"/>
                  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
                  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
                  <Override PartName="/xl/sharedStrings.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sharedStrings+xml"/>
                </Types>""".trimIndent()
            )
            addEntry(
                "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
                </Relationships>""".trimIndent()
            )
            addEntry(
                "xl/workbook.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
                  <sheets><sheet name="Hisobot" sheetId="1" r:id="rId1"/></sheets>
                </workbook>""".trimIndent()
            )
            addEntry(
                "xl/_rels/workbook.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
                  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/sharedStrings" Target="sharedStrings.xml"/>
                </Relationships>""".trimIndent()
            )
            addEntry("xl/sharedStrings.xml", sharedStringsXml)
            addEntry("xl/worksheets/sheet1.xml", sheetXml)
        }

        return outFile
    }
}
