package com.example.export

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.local.DailySlipEntity
import com.example.data.local.FullDailySlip
import com.example.data.local.SlipLineWithDetails
import com.example.domain.DateUtils
import com.example.domain.UnitEngine
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object ExportService {

    fun createExportFileUri(context: Context, fileName: String, bytes: ByteArray): Uri {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, fileName)
        FileOutputStream(file).use { it.write(bytes) }
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    fun shareFile(context: Context, uri: Uri, mimeType: String, title: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }

    fun writeToUri(context: Context, uri: Uri, bytes: ByteArray) {
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(bytes)
        }
    }

    /**
     * Tostmatik & Gurme FR-08-03 A4 Yatay PDF olusturur (bos Teslim Eden / Teslim Alan imza alanlariyla).
     */
    fun generateFr0803Pdf(fullSlip: FullDailySlip): ByteArray {
        val pageWidth = 842 // A4 Landscape points
        val pageHeight = 595
        val margin = 26f
        val contentWidth = pageWidth - margin * 2

        val doc = PdfDocument()
        val lines = fullSlip.lines
            .filter { it.product.isActive || it.dispatches.isNotEmpty() || it.line.targetQtyMilli > 0L }
            .sortedBy { it.line.sortOrder }
        val rowsPerPage = 12
        val chunks = if (lines.isEmpty()) listOf(emptyList()) else lines.chunked(rowsPerPage)

        val borderPaint = Paint().apply {
            color = Color.parseColor("#1A1A1A")
            style = Paint.Style.STROKE
            strokeWidth = 0.9f
        }
        val thickBorderPaint = Paint().apply {
            color = Color.parseColor("#C62828")
            style = Paint.Style.STROKE
            strokeWidth = 1.6f
        }
        val headerBgPaint = Paint().apply {
            color = Color.parseColor("#FDECEC")
            style = Paint.Style.FILL
        }
        val subHeaderBgPaint = Paint().apply {
            color = Color.parseColor("#F3F3F3")
            style = Paint.Style.FILL
        }
        val zebraPaint = Paint().apply {
            color = Color.parseColor("#FAFAFA")
            style = Paint.Style.FILL
        }
        val brandPaint = Paint().apply {
            color = Color.parseColor("#C62828")
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val titlePaint = Paint().apply {
            color = Color.parseColor("#111111")
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val boldSmallPaint = Paint().apply {
            color = Color.parseColor("#111111")
            textSize = 8.1f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val textPaint = Paint().apply {
            color = Color.parseColor("#111111")
            textSize = 8.6f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            isAntiAlias = true
        }
        val mutedPaint = Paint().apply {
            color = Color.parseColor("#525252")
            textSize = 7.4f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            isAntiAlias = true
        }

        // 8 sutun genislikleri (toplam ~790f)
        val colWidths = floatArrayOf(158f, 94f, 82f, 82f, 82f, 96f, 110f, 86f)
        val colX = FloatArray(colWidths.size + 1)
        colX[0] = margin
        for (i in colWidths.indices) {
            colX[i + 1] = colX[i] + colWidths[i]
        }

        chunks.forEachIndexed { pageIndex, pageLines ->
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIndex + 1).create()
            val page = doc.startPage(pageInfo)
            val c = page.canvas

            var y = margin

            // Ust kurumsal baslik kutusu
            val topBoxH = 52f
            c.drawRect(margin, y, colX[2], y + topBoxH, borderPaint)
            c.drawRect(colX[2], y, colX[6], y + topBoxH, borderPaint)
            c.drawRect(colX[6], y, colX[8], y + topBoxH, borderPaint)

            c.drawText("TOSTMATİK", margin + 12f, y + 24f, brandPaint)
            c.drawText("GURME • HIZLI TÜKETİM ÜRÜNLERİ", margin + 12f, y + 39f, mutedPaint)

            val formTitle = "HAMMADDE DEPO ÇIKIŞ VE TESLİM FİŞİ"
            val titleW = titlePaint.measureText(formTitle)
            c.drawText(
                formTitle,
                colX[2] + ((colX[6] - colX[2]) - titleW) / 2f,
                y + 30f,
                titlePaint
            )

            // Sag metadata gridi
            val metaX = colX[6]
            val metaMidX = colX[6] + 78f
            val metaRowH = topBoxH / 4f
            val metaRows = listOf(
                "DOK. NO" to fullSlip.slip.docNo,
                "YAY. TARİHİ" to fullSlip.slip.publishDate,
                "REV. TARİHİ" to fullSlip.slip.revDate,
                "REV. NO" to fullSlip.slip.revNo
            )
            metaRows.forEachIndexed { idx, (k, v) ->
                val ry = y + idx * metaRowH
                if (idx > 0) c.drawLine(metaX, ry, colX[8], ry, borderPaint)
                c.drawText(k, metaX + 6f, ry + 9.5f, boldSmallPaint)
                c.drawText(v, metaMidX + 6f, ry + 9.5f, textPaint)
            }
            c.drawLine(metaMidX, y, metaMidX, y + topBoxH, borderPaint)

            y += topBoxH

            // Uretim Tarihi ve Durum satiri
            val dateBarH = 21f
            c.drawRect(margin, y, colX[8], y + dateBarH, subHeaderBgPaint)
            c.drawRect(margin, y, colX[8], y + dateBarH, borderPaint)
            val dateStr = DateUtils.formatIsoToDisplay(fullSlip.slip.productionDateIso)
            val statusStr = if (fullSlip.slip.status == DailySlipEntity.STATUS_CLOSED) {
                "KAPATILDI (STOKTAN DÜŞÜLDÜ)"
            } else {
                "AÇIK (DEVAM EDİYOR)"
            }
            c.drawText("ÜRETİM TARİHİ: $dateStr", margin + 8f, y + 14f, boldSmallPaint)
            val rightMeta = "DURUM: $statusStr   |   Sayfa ${pageIndex + 1}/${chunks.size}"
            val rmW = boldSmallPaint.measureText(rightMeta)
            c.drawText(rightMeta, colX[8] - rmW - 8f, y + 14f, boldSmallPaint)

            y += dateBarH

            // 1. PLANLAMA / 2. PARCALI DEPO SEVKIYATLARI / 3. IZLENEBILIRLIK ust basliklar
            val groupH = 19f
            c.drawRect(colX[0], y, colX[2], y + groupH, headerBgPaint)
            c.drawRect(colX[2], y, colX[5], y + groupH, headerBgPaint)
            c.drawRect(colX[5], y, colX[8], y + groupH, headerBgPaint)
            c.drawRect(colX[0], y, colX[2], y + groupH, borderPaint)
            c.drawRect(colX[2], y, colX[5], y + groupH, borderPaint)
            c.drawRect(colX[5], y, colX[8], y + groupH, borderPaint)

            drawCentered(c, "1. PLANLAMA / GÜNLÜK TOPLAM EMİR", colX[0], colX[2], y + 13f, boldSmallPaint)
            drawCentered(c, "2. PARÇALI DEPO SEVKİYATLARI", colX[2], colX[5], y + 13f, boldSmallPaint)
            drawCentered(c, "3. İZLENEBİLİRLİK", colX[5], colX[8], y + 13f, boldSmallPaint)

            y += groupH

            // Sutun basliklari
            val colHeaderH = 26f
            val headers = listOf(
                "ÜRÜN / HAMMADDE ADI",
                "GÜNLÜK TOPLAM\nEMİR (HEDEF)",
                "1. SEVK",
                "2. SEVK",
                "3. SEVK\n(FİRE / EK)",
                "TOPLAM\nTESLİM EDİLEN",
                "PARTİ NO",
                "SKT"
            )
            c.drawRect(margin, y, colX[8], y + colHeaderH, subHeaderBgPaint)
            for (i in headers.indices) {
                c.drawRect(colX[i], y, colX[i + 1], y + colHeaderH, borderPaint)
                val hLines = headers[i].split("\n")
                if (hLines.size == 1) {
                    drawCentered(c, hLines[0], colX[i], colX[i + 1], y + 16f, boldSmallPaint)
                } else {
                    drawCentered(c, hLines[0], colX[i], colX[i + 1], y + 10.5f, boldSmallPaint)
                    drawCentered(c, hLines[1], colX[i], colX[i + 1], y + 21f, boldSmallPaint)
                }
            }
            y += colHeaderH

            // Veri satirlari
            val rowH = 24f
            for (r in 0 until rowsPerPage) {
                val item = pageLines.getOrNull(r)
                if (r % 2 == 1) {
                    c.drawRect(margin, y, colX[8], y + rowH, zebraPaint)
                }
                for (i in colWidths.indices) {
                    c.drawRect(colX[i], y, colX[i + 1], y + rowH, borderPaint)
                }
                if (item != null) {
                    drawSlipRow(c, item, colX, y, rowH, textPaint, boldSmallPaint)
                }
                y += rowH
            }

            // Onay Tablosu Basligi
            val approvalTitleH = 18f
            c.drawRect(margin, y, colX[8], y + approvalTitleH, headerBgPaint)
            c.drawRect(margin, y, colX[8], y + approvalTitleH, borderPaint)
            drawCentered(
                c,
                "GÜNLÜK VE PARÇALI TESLİM ZİNCİRİ ONAY TABLOSU",
                margin,
                colX[8],
                y + 12.5f,
                boldSmallPaint
            )
            y += approvalTitleH

            // Bos Imza / Teslim Eden - Teslim Alan Kutulari (resimlerdeki gibi)
            val footerH = 74f
            val fWidths = floatArrayOf(
                contentWidth * 0.25f,
                contentWidth * 0.25f,
                contentWidth * 0.25f,
                contentWidth * 0.25f
            )
            var fx = margin
            val footerBlocks = listOf(
                Triple(
                    "1. GÜNLÜK EMRİ VEREN\n(Planlama / Kalite)",
                    "Ad Soyad / Tarih-Saat:",
                    "İmza:"
                ),
                Triple(
                    "2.1. SEVK:\n(Depo Sorumlusu)",
                    "Teslim Eden İmza:",
                    "Teslim Alan İmza:"
                ),
                Triple(
                    "2.2. & 2.3. SEVK:\n(Depo Sorumlusu)",
                    "Teslim Eden İmza:",
                    "Teslim Alan İmza:"
                ),
                Triple(
                    "3. TESLİM ALAN & POSTAYI KAPATAN\n(Üretim Şefi)",
                    "Ad Soyad / Tarih-Saat:",
                    "İmza:"
                )
            )
            footerBlocks.forEachIndexed { idx, (head, line1, line2) ->
                val fw = fWidths[idx]
                c.drawRect(fx, y, fx + fw, y + footerH, borderPaint)
                val hParts = head.split("\n")
                drawCentered(c, hParts[0], fx, fx + fw, y + 12f, boldSmallPaint)
                if (hParts.size > 1) {
                    drawCentered(c, hParts[1], fx, fx + fw, y + 22f, mutedPaint)
                }
                c.drawText("$line1 ....................", fx + 8f, y + 44f, mutedPaint)
                c.drawText("$line2 ....................", fx + 8f, y + 63f, mutedPaint)
                fx += fw
            }

            // Dis kalin cerceve
            c.drawRect(margin, margin, colX[8], y + footerH, thickBorderPaint)

            doc.finishPage(page)
        }

        val out = ByteArrayOutputStream()
        doc.writeTo(out)
        doc.close()
        return out.toByteArray()
    }

    private fun drawSlipRow(
        c: Canvas,
        item: SlipLineWithDetails,
        colX: FloatArray,
        y: Float,
        rowH: Float,
        textPaint: Paint,
        boldPaint: Paint
    ) {
        val unit = item.product.baseUnit
        val target = item.line.targetQtyMilli
        val s1 = item.dispatches.filter { it.shipmentRound == 1 }.sumOf { it.quantityMilli }
        val s2 = item.dispatches.filter { it.shipmentRound == 2 }.sumOf { it.quantityMilli }
        val s3 = item.dispatches.filter { it.shipmentRound == 3 }.sumOf { it.quantityMilli }
        val total = s1 + s2 + s3

        val batchNos = item.dispatches.map { it.batchNoSnapshot }.filter { it.isNotBlank() }.distinct().joinToString(" / ")
        val skts = item.dispatches.map { it.expirySnapshot }.filter { it.isNotBlank() }.distinct().joinToString(" / ")

        val baseline = y + rowH * 0.64f
        c.drawText(fitText(item.product.name, textPaint, colX[1] - colX[0] - 10f), colX[0] + 6f, baseline, boldPaint)
        drawCentered(c, if (target > 0L) UnitEngine.formatBase(target, unit) else "-", colX[1], colX[2], baseline, textPaint)
        drawCentered(c, if (s1 > 0L) UnitEngine.formatBase(s1, unit) else "-", colX[2], colX[3], baseline, textPaint)
        drawCentered(c, if (s2 > 0L) UnitEngine.formatBase(s2, unit) else "-", colX[3], colX[4], baseline, textPaint)
        drawCentered(c, if (s3 > 0L) UnitEngine.formatBase(s3, unit) else "-", colX[4], colX[5], baseline, textPaint)
        drawCentered(c, if (total > 0L) UnitEngine.formatBase(total, unit) else "-", colX[5], colX[6], baseline, boldPaint)
        drawCentered(c, fitText(batchNos.ifBlank { "-" }, textPaint, colX[7] - colX[6] - 8f), colX[6], colX[7], baseline, textPaint)
        drawCentered(c, fitText(skts.ifBlank { "-" }, textPaint, colX[8] - colX[7] - 8f), colX[7], colX[8], baseline, textPaint)
    }

    private fun drawCentered(c: Canvas, text: String, x1: Float, x2: Float, y: Float, paint: Paint) {
        val w = paint.measureText(text)
        c.drawText(text, x1 + ((x2 - x1) - w) / 2f, y, paint)
    }

    private fun fitText(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + "…") > maxWidth) {
            end--
        }
        return text.substring(0, end) + "…"
    }

    /**
     * Excel uyumlu gercek .xlsx (OpenXML) dosyasi uretir.
     * Alt kisimda resimlerdeki gibi bos Teslim Eden / Teslim Alan imza alanlari yer alir.
     */
    fun generateFr0803Xlsx(fullSlip: FullDailySlip): ByteArray {
        val rows = mutableListOf<List<String>>()
        val dateStr = DateUtils.formatIsoToDisplay(fullSlip.slip.productionDateIso)
        val statusStr = if (fullSlip.slip.status == DailySlipEntity.STATUS_CLOSED) "KAPATILDI" else "AÇIK"

        rows += listOf(
            "TOSTMATİK / GURME - HAMMADDE DEPO ÇIKIŞ VE TESLİM FİŞİ",
            "", "", "", "",
            "DOK. NO",
            fullSlip.slip.docNo,
            "REV. NO: ${fullSlip.slip.revNo}",
            "", ""
        )
        rows += listOf(
            "ÜRETİM TARİHİ",
            dateStr,
            "DURUM",
            statusStr,
            "YAY. TARİHİ",
            fullSlip.slip.publishDate,
            "REV. TARİHİ",
            fullSlip.slip.revDate,
            "", ""
        )
        rows += listOf(
            "1. PLANLAMA / GÜNLÜK TOPLAM EMİR",
            "", "",
            "2. PARÇALI DEPO SEVKİYATLARI",
            "", "",
            "3. İZLENEBİLİRLİK",
            "", "", ""
        )
        rows += listOf(
            "ÜRÜN / HAMMADDE ADI",
            "BİRİM",
            "GÜNLÜK TOPLAM EMİR (HEDEF)",
            "1. SEVK",
            "2. SEVK",
            "3. SEVK (FİRE/EK)",
            "TOPLAM TESLİM EDİLEN",
            "PARTİ NO",
            "SKT",
            "KALAN / FARK"
        )

        val activeLines = fullSlip.lines
            .filter { it.product.isActive || it.dispatches.isNotEmpty() || it.line.targetQtyMilli > 0L }
            .sortedBy { it.line.sortOrder }

        activeLines.forEach { item ->
            val s1 = item.dispatches.filter { it.shipmentRound == 1 }.sumOf { it.quantityMilli }
            val s2 = item.dispatches.filter { it.shipmentRound == 2 }.sumOf { it.quantityMilli }
            val s3 = item.dispatches.filter { it.shipmentRound == 3 }.sumOf { it.quantityMilli }
            val total = s1 + s2 + s3
            val diff = total - item.line.targetQtyMilli
            val batches = item.dispatches.map { it.batchNoSnapshot }.filter { it.isNotBlank() }.distinct().joinToString(" / ")
            val skts = item.dispatches.map { it.expirySnapshot }.filter { it.isNotBlank() }.distinct().joinToString(" / ")

            rows += listOf(
                item.product.name,
                item.product.baseUnit,
                if (item.line.targetQtyMilli > 0L) UnitEngine.formatNumber(item.line.targetQtyMilli) else "",
                if (s1 > 0L) UnitEngine.formatNumber(s1) else "",
                if (s2 > 0L) UnitEngine.formatNumber(s2) else "",
                if (s3 > 0L) UnitEngine.formatNumber(s3) else "",
                if (total > 0L) UnitEngine.formatNumber(total) else "",
                batches,
                skts,
                if (item.line.targetQtyMilli > 0L) UnitEngine.formatNumber(diff) else ""
            )
        }

        // Kagit formdaki gibi 2 bos ek satir
        rows += listOf("", "", "", "", "", "", "", "", "", "")
        rows += listOf("", "", "", "", "", "", "", "", "", "")

        // Onay ve bos imza tablosu (Teslim Eden / Teslim Alan)
        rows.add(emptyList())
        rows += listOf(
            "GÜNLÜK VE PARÇALI TESLİM ZİNCİRİ ONAY TABLOSU",
            "", "", "", "", "", "", "", "", ""
        )
        rows += listOf(
            "1. GÜNLÜK EMRİ VEREN (Planlama / Kalite)",
            "",
            "2.1. SEVK (Depo Sorumlusu)",
            "",
            "2.2. & 2.3. SEVK (Depo Sorumlusu)",
            "",
            "3. TESLİM ALAN & POSTAYI KAPATAN (Üretim Şefi)",
            "", "", ""
        )
        rows += listOf(
            "Ad Soyad / Tarih-Saat:",
            "",
            "Teslim Eden (Depo Sor.) İmza:",
            "",
            "Teslim Eden (Depo Sor.) İmza:",
            "",
            "Ad Soyad / Tarih-Saat:",
            "", "", ""
        )
        rows += listOf(
            "İmza:",
            "",
            "Teslim Alan İmza:",
            "",
            "Teslim Alan İmza:",
            "",
            "İmza:",
            "", "", ""
        )
        // Bos imza kutusu satiri
        rows += listOf("", "", "", "", "", "", "", "", "", "")

        val signatureHeaderRowIndex = rows.size - 5
        return buildMinimalXlsx(rows, headerRowIndex = 3, signatureHeaderRowIndex = signatureHeaderRowIndex)
    }

    private fun buildMinimalXlsx(
        rows: List<List<String>>,
        headerRowIndex: Int,
        signatureHeaderRowIndex: Int
    ): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            writeZipEntry(zip, "[Content_Types].xml", """
                <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
                  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
                  <Default Extension="xml" ContentType="application/xml"/>
                  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
                  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
                  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
                </Types>
            """.trimIndent())

            writeZipEntry(zip, "_rels/.rels", """
                <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
                </Relationships>
            """.trimIndent())

            writeZipEntry(zip, "xl/workbook.xml", """
                <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"
                          xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
                  <sheets>
                    <sheet name="FR-08-03" sheetId="1" r:id="rId1"/>
                  </sheets>
                </workbook>
            """.trimIndent())

            writeZipEntry(zip, "xl/_rels/workbook.xml.rels", """
                <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
                  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
                </Relationships>
            """.trimIndent())

            writeZipEntry(zip, "xl/styles.xml", """
                <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
                  <fonts count="3">
                    <font><sz val="11"/><name val="Calibri"/></font>
                    <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
                    <font><b/><sz val="11"/><color rgb="FF111111"/><name val="Calibri"/></font>
                  </fonts>
                  <fills count="4">
                    <fill><patternFill patternType="none"/></fill>
                    <fill><patternFill patternType="gray125"/></fill>
                    <fill><patternFill patternType="solid"><fgColor rgb="FFC62828"/></patternFill></fill>
                    <fill><patternFill patternType="solid"><fgColor rgb="FFF3F3F3"/></patternFill></fill>
                  </fills>
                  <borders count="2">
                    <border><left/><right/><top/><bottom/><diagonal/></border>
                    <border>
                      <left style="thin"><color rgb="FFBFBFBF"/></left>
                      <right style="thin"><color rgb="FFBFBFBF"/></right>
                      <top style="thin"><color rgb="FFBFBFBF"/></top>
                      <bottom style="thin"><color rgb="FFBFBFBF"/></bottom>
                    </border>
                  </borders>
                  <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
                  <cellXfs count="4">
                    <xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyBorder="1"/>
                    <xf numFmtId="0" fontId="1" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1"/>
                    <xf numFmtId="0" fontId="2" fillId="3" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1"/>
                    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
                  </cellXfs>
                </styleSheet>
            """.trimIndent())

            val sheetXml = buildString {
                append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
                append("<cols>")
                append("""<col min="1" max="1" width="26" customWidth="1"/>""")
                append("""<col min="2" max="10" width="17" customWidth="1"/>""")
                append("</cols>")
                append("<sheetData>")
                rows.forEachIndexed { rIdx, rowCells ->
                    val rNum = rIdx + 1
                    append("""<row r="$rNum">""")
                    val styleIdx = when {
                        rIdx == headerRowIndex || rIdx == signatureHeaderRowIndex -> 1
                        rIdx == 0 || rIdx == 2 || rIdx == signatureHeaderRowIndex + 1 -> 2
                        rowCells.isEmpty() -> 3
                        else -> 0
                    }
                    rowCells.forEachIndexed { cIdx, cellVal ->
                        val ref = "${colLetter(cIdx)}$rNum"
                        append("""<c r="$ref" t="inlineStr" s="$styleIdx"><is><t>${escapeXml(cellVal)}</t></is></c>""")
                    }
                    append("</row>")
                }
                append("</sheetData></worksheet>")
            }
            writeZipEntry(zip, "xl/worksheets/sheet1.xml", sheetXml)
        }
        return out.toByteArray()
    }

    private fun writeZipEntry(zip: ZipOutputStream, name: String, content: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun colLetter(index: Int): String {
        var n = index
        val sb = StringBuilder()
        while (n >= 0) {
            sb.insert(0, ('A' + (n % 26)))
            n = (n / 26) - 1
        }
        return sb.toString()
    }

    private fun escapeXml(s: String): String =
        s.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
}
