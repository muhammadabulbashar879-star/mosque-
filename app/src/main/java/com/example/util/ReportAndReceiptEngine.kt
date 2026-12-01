package com.example.util

import android.content.ActivityNotFoundException
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.Committee
import com.example.data.CommitteeFinancialSummary
import com.example.data.CommitteeTransaction
import com.example.data.ContributionStatus
import com.example.data.CurrencyFmt
import com.example.data.DhakaTime
import com.example.data.Member
import com.example.data.MemberContact
import com.example.data.MemberLedgerEntry
import com.example.data.MemberMonthlyReceiptPage
import com.example.data.MonthlyCashflowReport
import com.example.data.MonthlyContribution
import com.example.data.ReceiptPreviewBundle
import com.example.data.ReceiptSlipHelper
import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class ImportedMemberRow(
    val fullName: String,
    val mobile: String,
    val category: String,
    val monthlyContribution: Long,
    val address: String
)

object ReportAndReceiptEngine {

    private fun reportsDir(context: Context): File {
        return File(context.cacheDir, "reports").apply { mkdirs() }
    }

    private fun saveToDeviceDownloads(context: Context, sourceFile: File, mimeType: String) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, sourceFile.name)
                    put(MediaStore.Downloads.MIME_TYPE, mimeType)
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/MasjidCare")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return
                resolver.openOutputStream(uri)?.use { out ->
                    FileInputStream(sourceFile).use { input -> input.copyTo(out) }
                }
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            } else {
                val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: return
                dir.mkdirs()
                val dest = File(dir, sourceFile.name)
                sourceFile.copyTo(dest, overwrite = true)
            }
        }
    }

    private fun shareFile(context: Context, file: File, mimeType: String, subject: String, body: String, emailTarget: String? = null) {
        saveToDeviceDownloads(context, file, mimeType)
        runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, body)
                if (!emailTarget.isNullOrBlank()) {
                    putExtra(Intent.EXTRA_EMAIL, arrayOf(emailTarget))
                }
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, subject))
        }.onFailure { err ->
            if (err !is ActivityNotFoundException) {
                err.printStackTrace()
            }
        }
    }

    private fun openOrSharePdf(context: Context, file: File, subject: String, body: String): Boolean {
        saveToDeviceDownloads(context, file, "application/pdf")
        return try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/pdf")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(viewIntent, subject))
            true
        } catch (_: ActivityNotFoundException) {
            shareFile(context, file, "application/pdf", subject, body)
            false
        } catch (err: Exception) {
            err.printStackTrace()
            shareFile(context, file, "application/pdf", subject, body)
            false
        }
    }

    fun generateReceiptPdf(
        context: Context,
        committee: Committee,
        contribution: MonthlyContribution
    ): File {
        val bundle = ReceiptSlipHelper.buildFromContributions(
            primary = contribution,
            slipItems = listOf(contribution),
            allMemberContribs = listOf(contribution)
        )
        return generateReceiptPdf(context, committee, bundle)
    }

    fun generateReceiptPdf(
        context: Context,
        committee: Committee,
        bundle: ReceiptPreviewBundle
    ): File {
        val contribution = bundle.primary
        val doc = PdfDocument()
        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
        var canvas: Canvas = page.canvas

        val greenPaint = Paint().apply { color = Color.rgb(9, 72, 51) }
        val greenTintPaint = Paint().apply { color = Color.rgb(236, 246, 240) }
        val goldPaint = Paint().apply {
            color = Color.rgb(200, 155, 43)
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        val titlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 19f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subWhitePaint = Paint().apply {
            color = Color.rgb(225, 240, 232)
            textSize = 11.5f
        }
        val sectionPaint = Paint().apply {
            color = Color.rgb(9, 72, 51)
            textSize = 13.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val labelPaint = Paint().apply {
            color = Color.rgb(80, 95, 88)
            textSize = 12f
        }
        val valuePaint = Paint().apply {
            color = Color.rgb(16, 36, 28)
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val highlightPaint = Paint().apply {
            color = Color.rgb(9, 105, 62)
            textSize = 14.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val dividerPaint = Paint().apply {
            color = Color.rgb(210, 224, 216)
            strokeWidth = 1.2f
        }

        fun drawHeader(isContinuation: Boolean): Float {
            canvas.drawRect(28f, 28f, 567f, 814f, goldPaint)
            canvas.drawRect(32f, 32f, 563f, 136f, greenPaint)
            val logoBitmap = BitmapFactory.decodeResource(context.resources, R.drawable.img_masjid_care_logo)
            if (logoBitmap != null) {
                val destRect = Rect(48, 44, 120, 116)
                canvas.drawBitmap(logoBitmap, null, destRect, null)
            }
            canvas.drawText(committee.name.take(36), 136f, 68f, titlePaint)
            canvas.drawText("${committee.fullAddress.take(44)} (${committee.committeeCode})", 136f, 90f, subWhitePaint)
            val subTitle = if (isContinuation) {
                "চাঁদা আদায়ের রশিদ — চলমান পাতা ($pageNum)"
            } else {
                "মাসিক / বকেয়া / অগ্রিম চাঁদা আদায়ের রশিদ (Pay Slip)"
            }
            canvas.drawText(subTitle, 136f, 114f, subWhitePaint)
            return 170f
        }

        var y = drawHeader(isContinuation = false)

        fun ensureSpace(needed: Float) {
            if (y + needed > 775f) {
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
                canvas = page.canvas
                y = drawHeader(isContinuation = true)
            }
        }

        fun drawRow(label: String, value: String, valuePainter: Paint = valuePaint) {
            val maxChars = 36
            val chunks = if (value.length <= maxChars) listOf(value) else value.chunked(maxChars)
            val blockHeight = 28f + ((chunks.size - 1).coerceAtLeast(0)) * 16f
            ensureSpace(blockHeight + 6f)
            canvas.drawText(label, 48f, y, labelPaint)
            chunks.forEachIndexed { idx, lineText ->
                canvas.drawText(lineText, 232f, y + (idx * 16f), valuePainter)
            }
            val blockOffset = ((chunks.size - 1).coerceAtLeast(0)) * 16f
            canvas.drawLine(48f, y + 10f + blockOffset, 547f, y + 10f + blockOffset, dividerPaint)
            y += 30f + blockOffset
        }

        drawRow("রশিদ নম্বর (Receipt No):", contribution.receiptNumber.ifBlank { "N/A" })
        drawRow("তারিখ (Payment Date):", contribution.paymentDateStr.ifBlank { DhakaTime.todayDateStr() })
        drawRow("সদস্যের নাম (Member Name):", contribution.memberName)
        drawRow("সদস্য আইডি (Member ID):", contribution.memberCode)
        drawRow("পেমেন্ট মাধ্যম (Method):", contribution.methodEnum.bnLabel)
        drawRow("আদায়কারী (Collector):", contribution.collectorName.ifBlank { committee.secretaryName })

        y += 8f
        ensureSpace(56f)
        canvas.drawText("পরিশোধিত মাসের বিবরণ (${bundle.lines.size} টি খাত/মাস):", 48f, y, sectionPaint)
        y += 20f

        bundle.lines.forEach { line ->
            ensureSpace(28f)
            val lineTitle = "• ${line.monthLabel} (${line.typeTagBn})"
            val lineAmt = "পরিশোধ: ${CurrencyFmt.formatBdt(line.paidAmountBdt)}" +
                if (line.outstandingBdt > 0L) " • বাকি: ${CurrencyFmt.formatBdt(line.outstandingBdt)}" else ""
            canvas.drawText(lineTitle.take(36), 54f, y, labelPaint)
            canvas.drawText(lineAmt, 290f, y, valuePaint)
            canvas.drawLine(54f, y + 8f, 543f, y + 8f, dividerPaint)
            y += 24f
        }

        y += 6f
        val slipSubRows = buildList {
            if (bundle.pastDuePaidBdt > 0L) {
                add("বকেয়া পরিশোধ (${CurrencyFmt.formatBdt(bundle.pastDuePaidBdt)}): ${bundle.pastDuePaidDetails}")
            }
            if (bundle.currentMonthPaidBdt > 0L) {
                add("চলতি মাস (${CurrencyFmt.formatBdt(bundle.currentMonthPaidBdt)}): ${bundle.currentMonthPaidDetails}")
            }
            if (bundle.advancePaidNowBdt > 0L) {
                add("অগ্রিম পরিশোধ (${CurrencyFmt.formatBdt(bundle.advancePaidNowBdt)}): ${bundle.advancePaidNowDetails}")
            }
        }.flatMap { it.chunked(56) }

        val greenBoxHeight = 46f + (slipSubRows.size * 15f)
        ensureSpace(greenBoxHeight + 18f)
        canvas.drawRect(44f, y - 16f, 551f, y + greenBoxHeight, greenTintPaint)
        canvas.drawText("এই রশিদে সর্বমোট পরিশোধিত টাকা:", 56f, y + 4f, sectionPaint)
        canvas.drawText(CurrencyFmt.formatBdt(bundle.totalPaidNowBdt), 370f, y + 4f, highlightPaint)
        canvas.drawText(
            "মোট নির্ধারিত: ${CurrencyFmt.formatBdt(bundle.totalDueBdt)}   |   এই মাসগুলোর বাকি: ${CurrencyFmt.formatBdt(bundle.totalRemainingBdt)}",
            56f,
            y + 24f,
            labelPaint
        )
        var subY = y + 42f
        slipSubRows.forEach { subLine ->
            canvas.drawText(subLine, 56f, subY, labelPaint)
            subY += 15f
        }
        y += greenBoxHeight + 22f

        ensureSpace(92f)
        canvas.drawText("সদস্যের সামগ্রিক হিসাব (বকেয়া ও অগ্রিমসহ):", 48f, y, sectionPaint)
        y += 22f
        drawRow("এ পর্যন্ত সর্বমোট পরিশোধিত:", CurrencyFmt.formatBdt(bundle.memberTotalPaidBdt), highlightPaint)
        if (bundle.memberTotalAdvanceBdt > 0L) {
            drawRow(
                "মোট অগ্রিম পরিশোধিত:",
                "${CurrencyFmt.formatBdt(bundle.memberTotalAdvanceBdt)} (${bundle.memberAdvanceDetails})"
            )
        }
        drawRow(
            "মোট অবশিষ্ট বকেয়া:",
            if (bundle.memberTotalOutstandingBdt > 0L) {
                "${CurrencyFmt.formatBdt(bundle.memberTotalOutstandingBdt)} (${bundle.memberDueDetails})"
            } else {
                "৳0 (কোনো বকেয়া নেই)"
            }
        )

        ensureSpace(64f)
        y += 14f
        canvas.drawText("মসজিদ কেয়ার (Masjid Care) — ডিজিটাল যাচাইকৃত রশিদ", 48f, y, labelPaint)
        canvas.drawText("স্বাক্ষর / অনুমোদিত আদায়কারী: ${contribution.collectorName}", 48f, y + 26f, valuePaint)

        doc.finishPage(page)
        val safeReceipt = contribution.receiptNumber.ifBlank { contribution.id }.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val outFile = File(reportsDir(context), "receipt_${safeReceipt}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        saveToDeviceDownloads(context, outFile, "application/pdf")
        return outFile
    }

    fun printReceiptPdf(context: Context, committee: Committee, bundle: ReceiptPreviewBundle) {
        val pdfFile = generateReceiptPdf(context, committee, bundle)
        printPdfFile(context, pdfFile, "রশিদ_${bundle.primary.receiptNumber}")
    }

    fun printPdfFile(context: Context, pdfFile: File, jobName: String) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        printManager.print(jobName, object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(pdfFile.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                try {
                    FileInputStream(pdfFile).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }
        }, null)
    }

    fun shareReceiptByEmail(
        context: Context,
        committee: Committee,
        bundle: ReceiptPreviewBundle,
        recipientEmail: String? = null
    ) {
        val contribution = bundle.primary
        val pdfFile = generateReceiptPdf(context, committee, bundle)
        val subject = "${committee.name} - চাঁদা আদায়ের রশিদ (${contribution.receiptNumber})"
        val monthsBreakdown = bundle.lines.joinToString("\n") {
            "• ${it.monthLabel} (${it.typeTagBn}): ${CurrencyFmt.formatBdt(it.paidAmountBdt)}"
        }
        val body = buildString {
            appendLine("আসসালামু আলাইকুম ${contribution.memberName},")
            appendLine("${committee.name}-এর পক্ষ থেকে আপনার চাঁদা পরিশোধের ডিজিটাল রশিদ সংযুক্ত করা হলো।")
            appendLine("রশিদ নম্বর: ${contribution.receiptNumber}")
            appendLine("তারিখ: ${contribution.paymentDateStr}")
            appendLine("পরিশোধিত বিবরণ:")
            appendLine(monthsBreakdown)
            if (bundle.pastDuePaidBdt > 0L) {
                appendLine("বকেয়া পরিশোধ (${CurrencyFmt.formatBdt(bundle.pastDuePaidBdt)}): ${bundle.pastDuePaidDetails}")
            }
            if (bundle.currentMonthPaidBdt > 0L) {
                appendLine("চলতি মাস (${CurrencyFmt.formatBdt(bundle.currentMonthPaidBdt)}): ${bundle.currentMonthPaidDetails}")
            }
            if (bundle.advancePaidNowBdt > 0L) {
                appendLine("অগ্রিম পরিশোধ (${CurrencyFmt.formatBdt(bundle.advancePaidNowBdt)}): ${bundle.advancePaidNowDetails}")
            }
            appendLine("এই রশিদে মোট পরিশোধিত: ${CurrencyFmt.formatBdt(bundle.totalPaidNowBdt)}")
            appendLine("এ পর্যন্ত সর্বমোট পরিশোধিত: ${CurrencyFmt.formatBdt(bundle.memberTotalPaidBdt)}")
            if (bundle.memberTotalAdvanceBdt > 0L) {
                appendLine("মোট অগ্রিম পরিশোধিত: ${CurrencyFmt.formatBdt(bundle.memberTotalAdvanceBdt)} (${bundle.memberAdvanceDetails})")
            }
            appendLine("মোট অবশিষ্ট বকেয়া: ${CurrencyFmt.formatBdt(bundle.memberTotalOutstandingBdt)}")
        }
        shareFile(context, pdfFile, "application/pdf", subject, body, recipientEmail ?: contribution.memberEmail)
    }

    fun exportMemberLedgerPdf(
        context: Context,
        committee: Committee,
        member: Member,
        contact: MemberContact?,
        isPoorProtected: Boolean,
        entries: List<MemberLedgerEntry>,
        totalDueBdt: Long,
        totalPaidBdt: Long,
        totalOutstandingBdt: Long,
        totalAdvanceBdt: Long,
        filterLabel: String = "সকল",
        filterTagKey: String = "all",
        openImmediately: Boolean = true
    ): File {
        val doc = PdfDocument()
        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
        var canvas = page.canvas

        val greenPaint = Paint().apply { color = Color.rgb(9, 72, 51) }
        val tintPaint = Paint().apply { color = Color.rgb(236, 246, 240) }
        val whiteBold = Paint().apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val whiteSub = Paint().apply {
            color = Color.rgb(220, 240, 230)
            textSize = 11f
        }
        val boldPaint = Paint().apply {
            color = Color.rgb(9, 72, 51)
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val textPaint = Paint().apply {
            color = Color.rgb(16, 36, 28)
            textSize = 11f
        }
        val dividerPaint = Paint().apply {
            color = Color.rgb(210, 224, 216)
            strokeWidth = 1f
        }

        fun drawHeader(isContinuation: Boolean): Float {
            canvas.drawRect(24f, 24f, 571f, 96f, greenPaint)
            val title = if (isContinuation) {
                "${committee.name} — সদস্য লেজার [$filterLabel] (পাতা $pageNum)"
            } else {
                "${committee.name} — সদস্য লেজার ($filterLabel)"
            }
            canvas.drawText(title.take(54), 38f, 54f, whiteBold)
            canvas.drawText(
                "সদস্য: ${member.fullName} (${member.memberCode}) • ধরন: $filterLabel • তারিখ: ${DhakaTime.todayDateStr()}",
                38f,
                78f,
                whiteSub
            )
            return 118f
        }

        var y = drawHeader(isContinuation = false)

        val mobileLine = when {
            isPoorProtected -> "মোবাইল: গোপনীয়তা সুরক্ষিত"
            !contact?.mobile.isNullOrBlank() -> "মোবাইল: ${contact!!.mobile}"
            else -> "মোবাইল: যুক্ত নেই"
        }
        canvas.drawText(
            "ধরন: ${member.categoryEnum.bnLabel}  |  মাসিক নির্ধারিত: ${CurrencyFmt.formatBdt(member.monthlyContribution)}  |  $mobileLine",
            30f,
            y,
            textPaint
        )
        y += 18f

        val filteredDue = entries.sumOf { it.dueAmountBdt }
        val filteredPaid = entries.sumOf { it.paidAmountBdt }
        val filteredOutstanding = entries.sumOf { it.outstandingBdt }
        val showFilteredRow = filterTagKey != "all"

        canvas.drawRect(26f, y - 6f, 569f, y + if (showFilteredRow) 54f else 36f, tintPaint)
        canvas.drawText(
            "মোট নির্ধারিত: ${CurrencyFmt.formatBdt(totalDueBdt)}   |   মোট পরিশোধ: ${CurrencyFmt.formatBdt(totalPaidBdt)}",
            36f,
            y + 11f,
            boldPaint
        )
        canvas.drawText(
            "মোট বকেয়া: ${CurrencyFmt.formatBdt(totalOutstandingBdt)}   |   মোট অগ্রিম: ${CurrencyFmt.formatBdt(totalAdvanceBdt)}",
            36f,
            y + 28f,
            boldPaint
        )
        if (showFilteredRow) {
            canvas.drawText(
                "$filterLabel এন্ট্রি (${entries.size} টি): নির্ধারিত ${CurrencyFmt.formatBdt(filteredDue)}  |  পরিশোধ ${CurrencyFmt.formatBdt(filteredPaid)}  |  বকেয়া ${CurrencyFmt.formatBdt(filteredOutstanding)}",
                36f,
                y + 46f,
                textPaint
            )
            y += 70f
        } else {
            y += 52f
        }

        fun drawTableHeader() {
            canvas.drawText("মাস ও ধরন", 30f, y, boldPaint)
            canvas.drawText("অবস্থা", 195f, y, boldPaint)
            canvas.drawText("নির্ধারিত", 275f, y, boldPaint)
            canvas.drawText("পরিশোধ", 345f, y, boldPaint)
            canvas.drawText("বকেয়া", 415f, y, boldPaint)
            canvas.drawText("রশিদ / তারিখ", 475f, y, boldPaint)
            canvas.drawLine(28f, y + 6f, 567f, y + 6f, dividerPaint)
            y += 20f
        }

        drawTableHeader()

        entries.forEach { entry ->
            if (y > 785f) {
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
                canvas = page.canvas
                y = drawHeader(isContinuation = true)
                drawTableHeader()
            }
            val statusStr = when {
                entry.isAdvance && entry.status == ContributionStatus.PAID -> "অগ্রিম"
                entry.isAdvance && entry.status == ContributionStatus.PARTIAL -> "আংশিক অগ্রিম"
                else -> entry.status.bnLabel
            }
            canvas.drawText("${entry.monthLabel} (${entry.typeTagBn})".take(25), 30f, y, textPaint)
            canvas.drawText(statusStr, 195f, y, textPaint)
            canvas.drawText(CurrencyFmt.formatBdt(entry.dueAmountBdt), 275f, y, textPaint)
            canvas.drawText(CurrencyFmt.formatBdt(entry.paidAmountBdt), 345f, y, textPaint)
            canvas.drawText(CurrencyFmt.formatBdt(entry.outstandingBdt), 415f, y, textPaint)
            val recInfo = listOf(entry.receiptNumber.take(16), entry.paymentDateStr)
                .filter { it.isNotBlank() }
                .joinToString(" ")
                .ifBlank { "—" }
            canvas.drawText(recInfo.take(18), 475f, y, textPaint)
            canvas.drawLine(28f, y + 6f, 567f, y + 6f, dividerPaint)
            y += 18f
        }

        doc.finishPage(page)
        val safeCode = member.memberCode.ifBlank { member.id }.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val safeFilterKey = filterTagKey.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val file = File(reportsDir(context), "ledger_${safeCode}_${safeFilterKey}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        if (openImmediately) {
            openOrSharePdf(
                context = context,
                file = file,
                subject = "${committee.name} - সদস্য লেজার ($filterLabel) — ${member.fullName}",
                body = "${member.fullName} (${member.memberCode})-এর $filterLabel লেজার সংযুক্ত করা হলো।"
            )
        } else {
            saveToDeviceDownloads(context, file, "application/pdf")
        }
        return file
    }

    fun printMemberLedgerPdf(
        context: Context,
        committee: Committee,
        member: Member,
        contact: MemberContact?,
        isPoorProtected: Boolean,
        entries: List<MemberLedgerEntry>,
        totalDueBdt: Long,
        totalPaidBdt: Long,
        totalOutstandingBdt: Long,
        totalAdvanceBdt: Long,
        filterLabel: String = "সকল",
        filterTagKey: String = "all"
    ): File {
        val file = exportMemberLedgerPdf(
            context = context,
            committee = committee,
            member = member,
            contact = contact,
            isPoorProtected = isPoorProtected,
            entries = entries,
            totalDueBdt = totalDueBdt,
            totalPaidBdt = totalPaidBdt,
            totalOutstandingBdt = totalOutstandingBdt,
            totalAdvanceBdt = totalAdvanceBdt,
            filterLabel = filterLabel,
            filterTagKey = filterTagKey,
            openImmediately = false
        )
        printPdfFile(context, file, "সদস্য_লেজার_${member.memberCode}_${filterTagKey}")
        return file
    }

    fun exportFinancialReportPdf(
        context: Context,
        committee: Committee,
        summary: CommitteeFinancialSummary,
        transactions: List<CommitteeTransaction>,
        outstandingList: List<com.example.viewmodel.MemberOutstandingSummary> = emptyList()
    ): File {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val greenPaint = Paint().apply { color = Color.rgb(9, 72, 51) }
        val whiteBold = Paint().apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val textPaint = Paint().apply {
            color = Color.rgb(16, 36, 28)
            textSize = 11.5f
        }
        val boldPaint = Paint().apply {
            color = Color.rgb(9, 72, 51)
            textSize = 12.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        canvas.drawRect(24f, 24f, 571f, 96f, greenPaint)
        canvas.drawText("${committee.name} — আর্থিক প্রতিবেদন", 40f, 58f, whiteBold)
        canvas.drawText("তারিখ: ${DhakaTime.todayDateStr()} | কোড: ${committee.committeeCode}", 40f, 80f, Paint().apply {
            color = Color.rgb(220, 240, 230)
            textSize = 11f
        })

        var y = 126f
        canvas.drawText("মোট আয়: ${CurrencyFmt.formatBdt(summary.totalIncome)}   |   মোট ব্যয়: ${CurrencyFmt.formatBdt(summary.totalExpenses)}   |   নিট: ${CurrencyFmt.formatBdt(summary.netBalance)}", 32f, y, boldPaint)
        y += 20f
        canvas.drawText("নগদ তহবিল: ${CurrencyFmt.formatBdt(summary.cashBalance)}   |   ব্যাংক/মোবাইল: ${CurrencyFmt.formatBdt(summary.bankBalance)}", 32f, y, boldPaint)
        y += 20f
        canvas.drawText("আদায়কৃত চাঁদা: ${CurrencyFmt.formatBdt(summary.totalCollectedContributions)} (অগ্রিম: ${CurrencyFmt.formatBdt(summary.totalAdvanceContributions)}) | বকেয়া: ${CurrencyFmt.formatBdt(summary.totalOutstandingContributions)}", 32f, y, boldPaint)
        y += 26f

        val dueMembers = outstandingList.filter { it.totalOutstandingBdt > 0L }.sortedByDescending { it.totalOutstandingBdt }
        if (dueMembers.isNotEmpty() && y < 740f) {
            canvas.drawText("বকেয়া চাঁদা (সদস্যের নামসহ — ${dueMembers.size} জন):", 32f, y, boldPaint)
            y += 18f
            dueMembers.take(10).forEach { dm ->
                if (y > 780f) return@forEach
                val months = (dm.pastDueItems + listOfNotNull(dm.currentMonthDueItem)).joinToString(", ") { it.first }
                canvas.drawText("• ${dm.member.fullName}: ${CurrencyFmt.formatBdt(dm.totalOutstandingBdt)} ($months)".take(78), 32f, y, textPaint)
                y += 16f
            }
            y += 10f
        }

        val advMembers = outstandingList.filter { it.advancePaidItems.isNotEmpty() }
        if (advMembers.isNotEmpty() && y < 740f) {
            canvas.drawText("অগ্রিম চাঁদা (সদস্যের নামসহ — ${advMembers.size} জন):", 32f, y, boldPaint)
            y += 18f
            advMembers.take(10).forEach { am ->
                if (y > 780f) return@forEach
                val advAmt = am.advancePaidItems.sumOf { it.second }
                val months = am.advancePaidItems.joinToString(", ") { it.first }
                canvas.drawText("• ${am.member.fullName}: ${CurrencyFmt.formatBdt(advAmt)} ($months)".take(78), 32f, y, textPaint)
                y += 16f
            }
            y += 10f
        }

        if (y < 760f) {
            canvas.drawText("সাম্প্রতিক লেনদেনসমূহ:", 32f, y, boldPaint)
            y += 18f
            transactions.take(18).forEach { tx ->
                if (y > 805f) return@forEach
                val line = "${tx.transactionDateStr} | ${tx.typeEnum.bnLabel} | ${tx.title.take(26)} | ${CurrencyFmt.formatBdt(tx.amountBdt)} (${tx.channelEnum.bnLabel})"
                canvas.drawText(line, 32f, y, textPaint)
                y += 16f
            }
        }

        doc.finishPage(page)
        val file = File(reportsDir(context), "financial_report_${committee.committeeCode}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        shareFile(context, file, "application/pdf", "${committee.name} - আর্থিক প্রতিবেদন (PDF)", "সংযুক্ত আর্থিক প্রতিবেদন দেখুন।")
        return file
    }

    fun generateMonthlyCashflowPdf(
        context: Context,
        committee: Committee,
        report: MonthlyCashflowReport
    ): File {
        val headerColor = if (report.isIncome) Color.rgb(9, 72, 51) else Color.rgb(120, 26, 26)
        val accentTintColor = if (report.isIncome) Color.rgb(236, 246, 240) else Color.rgb(253, 239, 239)
        val accentTextColor = if (report.isIncome) Color.rgb(9, 105, 62) else Color.rgb(168, 28, 28)

        val bannerPaint = Paint().apply { color = headerColor }
        val tintPaint = Paint().apply { color = accentTintColor }
        val goldBorderPaint = Paint().apply {
            color = Color.rgb(200, 155, 43)
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        }
        val whiteBold = Paint().apply {
            color = Color.WHITE
            textSize = 17f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val whiteSub = Paint().apply {
            color = Color.rgb(235, 244, 238)
            textSize = 11f
        }
        val sectionPaint = Paint().apply {
            color = headerColor
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val boldPaint = Paint().apply {
            color = Color.rgb(16, 36, 28)
            textSize = 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val accentBoldPaint = Paint().apply {
            color = accentTextColor
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val textPaint = Paint().apply {
            color = Color.rgb(34, 46, 40)
            textSize = 11f
        }
        val mutedPaint = Paint().apply {
            color = Color.rgb(92, 105, 98)
            textSize = 10f
        }
        val dividerPaint = Paint().apply {
            color = Color.rgb(212, 224, 218)
            strokeWidth = 1f
        }

        val typeHeading = if (report.isIncome) {
            "চলতি মাসের আয়-বিবরণী"
        } else {
            "চলতি মাসের ব্যয়-বিবরণী"
        }

        val totalReceiptsCount = report.memberReceipts.size
        val rowAltPaint = Paint().apply { color = Color.rgb(245, 250, 247) }
        val smallBoldPaint = Paint().apply {
            color = Color.rgb(16, 36, 28)
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val smallTextPaint = Paint().apply {
            color = Color.rgb(34, 46, 40)
            textSize = 10f
        }
        val tagDuePaint = Paint().apply {
            color = Color.rgb(180, 83, 9)
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val tagAdvPaint = Paint().apply {
            color = Color.rgb(14, 116, 144)
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val tagCurPaint = Paint().apply {
            color = Color.rgb(9, 105, 62)
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        val doc = PdfDocument()
        var pageNum = 0

        // 1. For Current Month Income: Dedicated page(s) in serial order for EACH member (1 member per page)
        if (report.isIncome && report.memberReceipts.isNotEmpty()) {
            report.memberReceipts.forEach { mr: MemberMonthlyReceiptPage ->
                pageNum++
                var page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
                var canvas = page.canvas

                fun drawMemberReceiptHeader(isContinuation: Boolean): Float {
                    canvas.drawRect(24f, 24f, 571f, 818f, goldBorderPaint)
                    canvas.drawRect(28f, 28f, 567f, 122f, bannerPaint)
                    val logoBitmap = BitmapFactory.decodeResource(context.resources, R.drawable.img_masjid_care_logo)
                    if (logoBitmap != null) {
                        canvas.drawBitmap(logoBitmap, null, Rect(40, 38, 106, 104), null)
                    }
                    canvas.drawText(committee.name.take(36), 118f, 54f, whiteBold)
                    canvas.drawText(
                        "${committee.fullAddress.take(44)} (${committee.committeeCode})",
                        118f,
                        74f,
                        whiteSub
                    )
                    val serialTitle = if (isContinuation) {
                        "সদস্য রসিদ — ক্রমিক: ${mr.serialNumber}/$totalReceiptsCount (${mr.memberName.take(18)}) [চলমান]"
                    } else {
                        "সদস্য চাঁদা আদায়ের রসিদ — ${report.monthLabel} (ক্রমিক নং: ${mr.serialNumber} / $totalReceiptsCount)"
                    }
                    canvas.drawText(serialTitle, 118f, 96f, whiteSub)
                    return 142f
                }

                var ry = drawMemberReceiptHeader(isContinuation = false)

                fun ensureMemberSpace(needed: Float) {
                    if (ry + needed > 785f) {
                        doc.finishPage(page)
                        pageNum++
                        page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
                        canvas = page.canvas
                        ry = drawMemberReceiptHeader(isContinuation = true)
                    }
                }

                // Member Metadata Box
                val receiptWrap = mr.receiptNumbersSummary.chunked(52)
                val boxHeight = 82f + ((receiptWrap.size - 1).coerceAtLeast(0) * 14f)
                canvas.drawRect(36f, ry - 10f, 559f, ry + boxHeight, tintPaint)
                canvas.drawText("সদস্যের নাম: ${mr.memberName}", 48f, ry + 8f, sectionPaint)
                canvas.drawText("সদস্য আইডি: ${mr.memberCode}", 370f, ry + 8f, boldPaint)
                canvas.drawText(
                    "ধরন: ${mr.memberCategoryBn}   |   মাসিক নির্ধারিত: ${CurrencyFmt.formatBdt(mr.monthlyFeeBdt)}",
                    48f,
                    ry + 26f,
                    textPaint
                )
                canvas.drawText(
                    "তারিখ: ${mr.paymentDatesSummary}   |   মাধ্যম: ${mr.paymentMethodsSummary}".take(76),
                    48f,
                    ry + 43f,
                    textPaint
                )
                canvas.drawText(
                    "আদায়কারী: ${mr.collectorSummary}".take(72),
                    48f,
                    ry + 60f,
                    textPaint
                )
                receiptWrap.forEachIndexed { rIdx, line ->
                    val prefix = if (rIdx == 0) "রশিদ নম্বর: " else "            "
                    canvas.drawText("$prefix$line", 48f, ry + 77f + (rIdx * 14f), mutedPaint)
                }
                ry += boxHeight + 20f

                // Month-by-month breakdown table (only this member's months)
                ensureMemberSpace(48f)
                canvas.drawText(
                    "পরিশোধিত মাসের বিস্তারিত হিসাব (বকেয়া, চলতি ও অগ্রিমসহ — মোট ${mr.lines.size} টি মাস):",
                    38f,
                    ry,
                    sectionPaint
                )
                ry += 18f

                fun drawReceiptTableHeader() {
                    canvas.drawRect(36f, ry - 12f, 559f, ry + 8f, tintPaint)
                    canvas.drawText("ক্রম", 42f, ry, smallBoldPaint)
                    canvas.drawText("মাসের নাম ও সাল", 72f, ry, smallBoldPaint)
                    canvas.drawText("ধরন", 206f, ry, smallBoldPaint)
                    canvas.drawText("নির্ধারিত", 288f, ry, smallBoldPaint)
                    canvas.drawText("পরিশোধিত", 354f, ry, smallBoldPaint)
                    canvas.drawText("বাকি", 424f, ry, smallBoldPaint)
                    canvas.drawText("তারিখ / রশিদ", 476f, ry, smallBoldPaint)
                    canvas.drawLine(36f, ry + 8f, 559f, ry + 8f, dividerPaint)
                    ry += 22f
                }

                drawReceiptTableHeader()

                mr.lines.forEachIndexed { lineIdx, line ->
                    if (ry + 24f > 785f) {
                        doc.finishPage(page)
                        pageNum++
                        page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
                        canvas = page.canvas
                        ry = drawMemberReceiptHeader(isContinuation = true)
                        drawReceiptTableHeader()
                    }
                    if (lineIdx % 2 == 1) {
                        canvas.drawRect(36f, ry - 12f, 559f, ry + 8f, rowAltPaint)
                    }
                    val typePainter = when {
                        line.typeTagBn.contains("অগ্রিম") -> tagAdvPaint
                        line.typeTagBn.contains("বকেয়া") -> tagDuePaint
                        else -> tagCurPaint
                    }
                    canvas.drawText("${lineIdx + 1}", 45f, ry, smallTextPaint)
                    canvas.drawText(line.monthLabel.take(22), 72f, ry, smallBoldPaint)
                    canvas.drawText(line.typeTagBn.take(14), 206f, ry, typePainter)
                    canvas.drawText(CurrencyFmt.formatBdt(line.dueAmountBdt), 288f, ry, smallTextPaint)
                    canvas.drawText(CurrencyFmt.formatBdt(line.paidAmountBdt), 354f, ry, smallBoldPaint)
                    canvas.drawText(CurrencyFmt.formatBdt(line.outstandingBdt), 424f, ry, smallTextPaint)
                    val dateOrRec = line.paymentDateStr.ifBlank { line.receiptNumber.takeLast(10) }
                    canvas.drawText(dateOrRec.take(14), 476f, ry, mutedPaint)
                    canvas.drawLine(36f, ry + 8f, 559f, ry + 8f, dividerPaint)
                    ry += 22f
                }

                ry += 12f
                // Member Payment Breakdown Totals Box at Bottom (with explicit month names for due, current & advance)
                val dueMonthsWrapped = if (mr.pastDuePaidBdt > 0L && mr.pastDuePaidMonthNames.isNotBlank()) {
                    "   বকেয়া মাসের নাম: ${mr.pastDuePaidMonthNames}".chunked(56)
                } else emptyList()
                val curMonthsWrapped = if (mr.currentMonthPaidBdt > 0L && mr.currentMonthPaidMonthNames.isNotBlank()) {
                    "   চলতি মাসের নাম: ${mr.currentMonthPaidMonthNames}".chunked(56)
                } else emptyList()
                val advMonthsWrapped = if (mr.advancePaidBdt > 0L && mr.advancePaidMonthNames.isNotBlank()) {
                    "   অগ্রিম মাসের নাম: ${mr.advancePaidMonthNames}".chunked(56)
                } else emptyList()

                val dueRemText = if (mr.memberTotalOutstandingBdt > 0L) {
                    "${CurrencyFmt.formatBdt(mr.memberTotalOutstandingBdt)} (${mr.memberRemainingDueDetails})"
                } else {
                    "৳0 (কোনো বকেয়া নেই)"
                }
                val remChunks = dueRemText.chunked(46)

                val extraDetailLinesCount = dueMonthsWrapped.size + curMonthsWrapped.size + advMonthsWrapped.size
                val summaryBoxH = 114f + (extraDetailLinesCount * 14f) + ((remChunks.size - 1).coerceAtLeast(0) * 14f)
                ensureMemberSpace(summaryBoxH + 46f)

                var boxY = ry
                canvas.drawRect(36f, boxY - 10f, 559f, boxY + summaryBoxH, tintPaint)

                canvas.drawText("পূর্বের / বকেয়া চাঁদা পরিশোধ:", 48f, boxY + 8f, textPaint)
                canvas.drawText(CurrencyFmt.formatBdt(mr.pastDuePaidBdt), 370f, boxY + 8f, boldPaint)
                boxY += 20f
                dueMonthsWrapped.forEach { lineText ->
                    canvas.drawText(lineText, 52f, boxY + 4f, tagDuePaint)
                    boxY += 14f
                }

                canvas.drawText("চলতি মাসের চাঁদা পরিশোধ:", 48f, boxY + 6f, textPaint)
                canvas.drawText(CurrencyFmt.formatBdt(mr.currentMonthPaidBdt), 370f, boxY + 6f, boldPaint)
                boxY += 20f
                curMonthsWrapped.forEach { lineText ->
                    canvas.drawText(lineText, 52f, boxY + 2f, tagCurPaint)
                    boxY += 14f
                }

                canvas.drawText("অগ্রিম চাঁদা পরিশোধ:", 48f, boxY + 4f, textPaint)
                canvas.drawText(CurrencyFmt.formatBdt(mr.advancePaidBdt), 370f, boxY + 4f, boldPaint)
                boxY += 18f
                advMonthsWrapped.forEach { lineText ->
                    canvas.drawText(lineText, 52f, boxY + 2f, tagAdvPaint)
                    boxY += 14f
                }

                canvas.drawLine(48f, boxY + 6f, 547f, boxY + 6f, dividerPaint)
                canvas.drawText("এই সদস্যের সর্বমোট পরিশোধিত টাকা:", 48f, boxY + 24f, sectionPaint)
                canvas.drawText(CurrencyFmt.formatBdt(mr.totalPaidBdt), 370f, boxY + 24f, accentBoldPaint)

                remChunks.forEachIndexed { idx, chunk ->
                    val label = if (idx == 0) "সদস্যের অবশিষ্ট বকেয়া: " else "                        "
                    canvas.drawText("$label$chunk", 48f, boxY + 42f + (idx * 14f), mutedPaint)
                }

                ry += summaryBoxH + 26f
                ensureMemberSpace(38f)
                canvas.drawText(
                    "মসজিদ কেয়ার — ডিজিটাল যাচাইকৃত রসিদ  |  ক্রমিক নং: ${mr.serialNumber}/$totalReceiptsCount (প্রিন্ট কপি)",
                    44f,
                    ry,
                    mutedPaint
                )
                canvas.drawText(
                    "আদায়কারীর স্বাক্ষর / নাম: ${mr.collectorSummary}".take(60),
                    44f,
                    ry + 18f,
                    boldPaint
                )

                doc.finishPage(page)
            }
        }

        // 2. Overall Summary & Donations/Expenses Page(s) (Separate page so member receipt pages stay clean 1-per-member)
        pageNum++
        var page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
        var canvas = page.canvas

        fun drawSummaryHeader(isContinuation: Boolean): Float {
            canvas.drawRect(24f, 24f, 571f, 818f, goldBorderPaint)
            canvas.drawRect(28f, 28f, 567f, 118f, bannerPaint)
            val logoBitmap = BitmapFactory.decodeResource(context.resources, R.drawable.img_masjid_care_logo)
            if (logoBitmap != null) {
                canvas.drawBitmap(logoBitmap, null, Rect(40, 38, 104, 102), null)
            }
            canvas.drawText(committee.name.take(36), 118f, 56f, whiteBold)
            val subLine = when {
                report.isIncome && isContinuation -> "চলতি মাসের আয়ের সারসংক্ষেপ — ${report.monthLabel} (পাতা $pageNum)"
                report.isIncome -> "চলতি মাসের আয়ের সারসংক্ষেপ ও দান — ${report.monthLabel}"
                isContinuation -> "$typeHeading — ${report.monthLabel} (পাতা $pageNum)"
                else -> "$typeHeading — ${report.monthLabel}"
            }
            canvas.drawText(subLine, 118f, 78f, whiteSub)
            canvas.drawText(
                "কমিটি কোড: ${committee.committeeCode}  |  তারিখ: ${DhakaTime.todayDateStr()}",
                118f,
                98f,
                whiteSub
            )
            return 140f
        }

        var y = drawSummaryHeader(isContinuation = false)

        fun ensureSummarySpace(needed: Float) {
            if (y + needed > 792f) {
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
                canvas = page.canvas
                y = drawSummaryHeader(isContinuation = true)
            }
        }

        // Summary Card
        ensureSummarySpace(60f)
        canvas.drawRect(36f, y - 12f, 559f, y + 38f, tintPaint)
        val totalLabel = if (report.isIncome) "চলতি মাসের সর্বমোট আয়:" else "চলতি মাসের সর্বমোট ব্যয়:"
        canvas.drawText(totalLabel, 48f, y + 8f, sectionPaint)
        canvas.drawText(CurrencyFmt.formatBdt(report.totalAmountBdt), 240f, y + 8f, accentBoldPaint)
        val memberCountMeta = if (report.isIncome && report.memberReceipts.isNotEmpty()) {
            "   |   আলাদা সদস্য রসিদ: ${report.memberReceipts.size} জন"
        } else {
            ""
        }
        canvas.drawText(
            "মোট লেনদেন: ${report.transactions.size} টি   |   মাস: ${report.monthLabel}$memberCountMeta",
            48f,
            y + 26f,
            mutedPaint
        )
        y += 60f

        // Section 1: Category Breakdown
        ensureSummarySpace(44f)
        val catTitle = if (report.isIncome) {
            "১. খাতভিত্তিক আয়ের উৎস (কোথায় / কোন খাত থেকে আয়):"
        } else {
            "১. খাতভিত্তিক ব্যয়ের বিবরণ (কোথায় / কোন খাতে ব্যয়):"
        }
        canvas.drawText(catTitle, 38f, y, sectionPaint)
        y += 18f

        if (report.categoryBreakdown.isEmpty()) {
            canvas.drawText("• এই মাসে এখনো কোনো খাতভিত্তিক লেনদেন নেই।", 44f, y, mutedPaint)
            y += 20f
        } else {
            val denom = report.totalAmountBdt.coerceAtLeast(1L).toDouble()
            report.categoryBreakdown.forEach { item ->
                ensureSummarySpace(22f)
                val pct = ((item.totalBdt * 100.0) / denom)
                val pctStr = String.format(java.util.Locale.US, "%.1f%%", pct)
                canvas.drawText("• ${item.category.take(34)} (${item.count} টি)", 44f, y, textPaint)
                canvas.drawText("${CurrencyFmt.formatBdt(item.totalBdt)} ($pctStr)", 395f, y, boldPaint)
                canvas.drawLine(44f, y + 6f, 551f, y + 6f, dividerPaint)
                y += 20f
            }
        }

        y += 8f
        // Section 2: Payment Channel Breakdown
        ensureSummarySpace(44f)
        val chTitle = if (report.isIncome) {
            "২. মাধ্যমভিত্তিক হিসাব (কীভাবে আয় আদায় হয়েছে):"
        } else {
            "২. মাধ্যমভিত্তিক হিসাব (কীভাবে ব্যয় পরিশোধ হয়েছে):"
        }
        canvas.drawText(chTitle, 38f, y, sectionPaint)
        y += 18f

        if (report.channelBreakdown.isEmpty()) {
            canvas.drawText("• কোনো পেমেন্ট মাধ্যম পাওয়া যায়নি।", 44f, y, mutedPaint)
            y += 20f
        } else {
            report.channelBreakdown.forEach { ch ->
                ensureSummarySpace(22f)
                canvas.drawText("• ${ch.channel.bnLabel} (${ch.count} টি লেনদেন)", 44f, y, textPaint)
                canvas.drawText(CurrencyFmt.formatBdt(ch.totalBdt), 395f, y, boldPaint)
                canvas.drawLine(44f, y + 6f, 551f, y + 6f, dividerPaint)
                y += 20f
            }
        }

        if (report.isIncome && report.memberReceipts.isNotEmpty()) {
            y += 10f
            ensureSummarySpace(54f)
            canvas.drawText(
                "৩. সদস্যদের আলাদা রসিদ সূচিপত্র (পেইজ ১–${report.memberReceipts.size} পর্যন্ত):",
                38f,
                y,
                sectionPaint
            )
            y += 18f
            report.memberReceipts.forEach { mr ->
                val breakParts = buildList {
                    if (mr.pastDuePaidBdt > 0L) add("বকেয়া: ${CurrencyFmt.formatBdt(mr.pastDuePaidBdt)}")
                    if (mr.currentMonthPaidBdt > 0L) add("চলতি: ${CurrencyFmt.formatBdt(mr.currentMonthPaidBdt)}")
                    if (mr.advancePaidBdt > 0L) add("অগ্রিম: ${CurrencyFmt.formatBdt(mr.advancePaidBdt)}")
                }.joinToString(" | ")
                ensureSummarySpace(34f)
                canvas.drawText(
                    "${mr.serialNumber}. ${mr.memberName} (${mr.memberCode})".take(46),
                    44f,
                    y,
                    boldPaint
                )
                canvas.drawText(CurrencyFmt.formatBdt(mr.totalPaidBdt), 445f, y, accentBoldPaint)
                y += 14f
                canvas.drawText(
                    "   $breakParts  •  মাস: ${mr.lines.joinToString(", ") { it.monthLabel }}".take(82),
                    44f,
                    y,
                    mutedPaint
                )
                canvas.drawLine(44f, y + 5f, 551f, y + 5f, dividerPaint)
                y += 16f
            }
        }

        // For Income when member receipts exist, only show non-member Donations & Other Income here
        // (so member fee entries are NOT mixed together on shared pages).
        val detailTxs = if (report.isIncome && report.memberReceipts.isNotEmpty()) {
            report.otherIncomeTransactions
        } else {
            report.transactions
        }

        val showDetailSection = !report.isIncome || report.memberReceipts.isEmpty() || detailTxs.isNotEmpty()
        if (showDetailSection) {
            y += 10f
            ensureSummarySpace(44f)
            val listTitle = when {
                report.isIncome && report.memberReceipts.isNotEmpty() ->
                    "৪. অন্যান্য আয় ও দান / সদকা (${detailTxs.size} টি):"
                report.isIncome ->
                    "৩. প্রতিটি আয়ের পূর্ণ তালিকা ও বিস্তারিত (${detailTxs.size} টি):"
                else ->
                    "৩. প্রতিটি ব্যয়ের পূর্ণ তালিকা ও বিস্তারিত (${detailTxs.size} টি):"
            }
            canvas.drawText(listTitle, 38f, y, sectionPaint)
            y += 20f

            if (detailTxs.isEmpty()) {
                ensureSummarySpace(24f)
                val emptyMsg = if (report.isIncome) {
                    "এই মাসে (${report.monthLabel}) কোনো আয় রেকর্ড করা হয়নি।"
                } else {
                    "এই মাসে (${report.monthLabel}) কোনো ব্যয় রেকর্ড করা হয়নি।"
                }
                canvas.drawText(emptyMsg, 44f, y, mutedPaint)
                y += 22f
            } else {
                detailTxs.forEachIndexed { idx, tx ->
                    val partyLabel = if (report.isIncome) "দাতা / সদস্য" else "প্রাপক / খরচের স্থান"
                    val partyVal = tx.donorOrPayeeName.ifBlank { "—" }
                    val recVal = tx.receiptNumber.ifBlank { "—" }
                    val byVal = tx.recordedByName.ifBlank { "—" }
                    val noteText = tx.notes?.trim().orEmpty()
                    val noteLines = if (noteText.isNotEmpty()) {
                        "বিবরণ/নোট: $noteText".chunked(70)
                    } else {
                        emptyList()
                    }
                    val titleChunks = "${idx + 1}. [${tx.transactionDateStr}] ${tx.title}".chunked(46)
                    val blockNeeded = 38f + (titleChunks.size * 15f) + (noteLines.size * 14f)
                    ensureSummarySpace(blockNeeded)

                    titleChunks.forEachIndexed { lineIdx, chunk ->
                        canvas.drawText(chunk, 44f, y, boldPaint)
                        if (lineIdx == 0) {
                            canvas.drawText(CurrencyFmt.formatBdt(tx.amountBdt), 445f, y, accentBoldPaint)
                        }
                        y += 15f
                    }

                    canvas.drawText(
                        "খাত: ${tx.category.ifBlank { "সাধারণ" }}  |  ধরন: ${tx.typeEnum.bnLabel}  |  মাধ্যম: ${tx.channelEnum.bnLabel}".take(76),
                        52f,
                        y,
                        textPaint
                    )
                    y += 14f

                    canvas.drawText(
                        "$partyLabel: $partyVal  |  রশিদ/ভাউচার: $recVal  |  এন্ট্রি: $byVal".take(80),
                        52f,
                        y,
                        mutedPaint
                    )
                    y += 14f

                    noteLines.forEach { nLine ->
                        canvas.drawText(nLine, 52f, y, mutedPaint)
                        y += 14f
                    }

                    canvas.drawLine(44f, y + 2f, 551f, y + 2f, dividerPaint)
                    y += 14f
                }
            }
        }

        ensureSummarySpace(32f)
        y += 6f
        canvas.drawText("মসজিদ কেয়ার (Masjid Care) — ডিজিটাল হিসাব প্রতিবেদন", 38f, y, mutedPaint)
        doc.finishPage(page)

        val kind = if (report.isIncome) "income" else "expense"
        val safeMonth = report.monthKey.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val file = File(reportsDir(context), "monthly_${kind}_${committee.committeeCode}_$safeMonth.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        saveToDeviceDownloads(context, file, "application/pdf")
        return file
    }

    fun openMonthlyCashflowPdf(
        context: Context,
        committee: Committee,
        report: MonthlyCashflowReport
    ): Boolean {
        val file = generateMonthlyCashflowPdf(context, committee, report)
        val kindBn = if (report.isIncome) "আয়-বিবরণী" else "ব্যয়-বিবরণী"
        val subject = "${committee.name} — ${report.monthLabel} $kindBn (PDF)"
        val body = "${committee.name}-এর ${report.monthLabel} মাসের বিস্তারিত $kindBn (মোট: ${CurrencyFmt.formatBdt(report.totalAmountBdt)}) সংযুক্ত করা হলো।"
        return openOrSharePdf(context, file, subject, body)
    }

    fun shareMonthlyCashflowPdf(
        context: Context,
        committee: Committee,
        report: MonthlyCashflowReport
    ): File {
        val file = generateMonthlyCashflowPdf(context, committee, report)
        val kindBn = if (report.isIncome) "আয়-বিবরণী" else "ব্যয়-বিবরণী"
        val subject = "${committee.name} — ${report.monthLabel} $kindBn (PDF)"
        val body = "${committee.name}-এর ${report.monthLabel} মাসের বিস্তারিত $kindBn (মোট: ${CurrencyFmt.formatBdt(report.totalAmountBdt)}) সংযুক্ত করা হলো।"
        shareFile(context, file, "application/pdf", subject, body)
        return file
    }

    fun printMonthlyCashflowPdf(
        context: Context,
        committee: Committee,
        report: MonthlyCashflowReport
    ) {
        val file = generateMonthlyCashflowPdf(context, committee, report)
        val kindBn = if (report.isIncome) "আয়" else "ব্যয়"
        printPdfFile(context, file, "${committee.name}_${report.monthKey}_$kindBn")
    }

    fun exportMembersExcelXlsx(
        context: Context,
        committee: Committee,
        members: List<Member>,
        contacts: Map<String, MemberContact>,
        includeSensitivePii: Boolean
    ): File {
        val headers = listOf("Member ID", "Full Name", "Category", "Monthly Fee (BDT)", "Status", "Joining Date", "Mobile", "Address")
        val rows = members.map { m ->
            val c = contacts[m.id]
            val hidePii = !includeSensitivePii && (m.category == "POOR" || m.category == "EXTREMELY_POOR")
            listOf(
                m.memberCode,
                m.fullName,
                m.categoryEnum.bnLabel,
                m.monthlyContribution.toString(),
                m.statusEnum.bnLabel,
                m.joiningDateStr,
                if (hidePii) "সংরক্ষিত" else (c?.mobile ?: ""),
                if (hidePii) "সংরক্ষিত" else (c?.address ?: "")
            )
        }
        val file = writeSimpleXlsx(
            File(reportsDir(context), "members_${committee.committeeCode}.xlsx"),
            "Members",
            listOf(headers) + rows
        )
        shareFile(
            context,
            file,
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            "${committee.name} - সদস্য তালিকা (Excel)",
            "এক্সেল সদস্য তালিকা সংযুক্ত করা হলো।"
        )
        return file
    }

    fun exportFinancialExcelXlsx(
        context: Context,
        committee: Committee,
        transactions: List<CommitteeTransaction>
    ): File {
        val headers = listOf("Date", "Type", "Category", "Title", "Amount (BDT)", "Channel", "Donor/Payee", "Receipt No")
        val rows = transactions.map { tx ->
            listOf(
                tx.transactionDateStr,
                tx.typeEnum.bnLabel,
                tx.category,
                tx.title,
                tx.amountBdt.toString(),
                tx.channelEnum.bnLabel,
                tx.donorOrPayeeName,
                tx.receiptNumber
            )
        }
        val file = writeSimpleXlsx(
            File(reportsDir(context), "accounts_${committee.committeeCode}.xlsx"),
            "Transactions",
            listOf(headers) + rows
        )
        shareFile(
            context,
            file,
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            "${committee.name} - আয়-ব্যয় হিসাব (Excel)",
            "আয়-ব্যয় হিসাব এক্সেল ফাইল সংযুক্ত করা হলো।"
        )
        return file
    }

    fun parseMembersFromUri(context: Context, uri: Uri): List<ImportedMemberRow> {
        val mime = context.contentResolver.getType(uri) ?: ""
        return try {
            if (mime.contains("spreadsheetml") || uri.toString().endsWith(".xlsx", ignoreCase = true)) {
                parseSimpleXlsx(context, uri)
            } else {
                parseCsv(context, uri)
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun parseCsv(context: Context, uri: Uri): List<ImportedMemberRow> {
        val result = mutableListOf<ImportedMemberRow>()
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BufferedReader(InputStreamReader(stream)).useLines { lines ->
                lines.drop(1).forEach { line ->
                    val cols = line.split(",").map { it.trim().trim('"') }
                    val name = cols.getOrNull(0).orEmpty()
                    if (name.isNotBlank()) {
                        result.add(
                            ImportedMemberRow(
                                fullName = name,
                                mobile = cols.getOrNull(1).orEmpty(),
                                category = normalizeCategory(cols.getOrNull(2).orEmpty()),
                                monthlyContribution = cols.getOrNull(3)?.toLongOrNull() ?: 200L,
                                address = cols.getOrNull(4).orEmpty()
                            )
                        )
                    }
                }
            }
        }
        return result
    }

    private fun parseSimpleXlsx(context: Context, uri: Uri): List<ImportedMemberRow> {
        val sharedStrings = mutableListOf<String>()
        var sheetXml = ""
        context.contentResolver.openInputStream(uri)?.use { input ->
            ZipInputStream(input).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    val content = zip.readBytes().toString(Charsets.UTF_8)
                    if (entry.name == "xl/sharedStrings.xml") {
                        Regex("<t[^>]*>(.*?)</t>").findAll(content).forEach { m ->
                            sharedStrings.add(unescapeXml(m.groupValues[1]))
                        }
                    } else if (entry.name == "xl/worksheets/sheet1.xml") {
                        sheetXml = content
                    }
                    entry = zip.nextEntry
                }
            }
        }
        if (sheetXml.isBlank()) return emptyList()
        val rows = mutableListOf<List<String>>()
        Regex("<row[^>]*>(.*?)</row>").findAll(sheetXml).forEach { rowMatch ->
            val rowCells = mutableListOf<String>()
            Regex("<c([^>]*)>(.*?)</c>").findAll(rowMatch.groupValues[1]).forEach { cellMatch ->
                val attrs = cellMatch.groupValues[1]
                val body = cellMatch.groupValues[2]
                val v = Regex("<v>(.*?)</v>").find(body)?.groupValues?.get(1)
                    ?: Regex("<t[^>]*>(.*?)</t>").find(body)?.groupValues?.get(1).orEmpty()
                val text = if (attrs.contains("t=\"s\"")) {
                    sharedStrings.getOrNull(v.toIntOrNull() ?: -1) ?: ""
                } else unescapeXml(v)
                rowCells.add(text.trim())
            }
            if (rowCells.isNotEmpty()) rows.add(rowCells)
        }
        return rows.drop(1).mapNotNull { cols ->
            val name = cols.getOrNull(0).orEmpty()
            if (name.isBlank()) null
            else ImportedMemberRow(
                fullName = name,
                mobile = cols.getOrNull(1).orEmpty(),
                category = normalizeCategory(cols.getOrNull(2).orEmpty()),
                monthlyContribution = cols.getOrNull(3)?.toLongOrNull() ?: 200L,
                address = cols.getOrNull(4).orEmpty()
            )
        }
    }

    private fun normalizeCategory(raw: String): String {
        return when (raw.uppercase()) {
            "POOR", "দরিদ্র" -> "POOR"
            "EXTREMELY_POOR", "অতি দরিদ্র" -> "EXTREMELY_POOR"
            "DONOR", "দাতা" -> "DONOR"
            "LIFETIME", "আজীবন", "আজীবন সদস্য" -> "LIFETIME"
            else -> "GENERAL"
        }
    }

    private fun escapeXml(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")

    private fun unescapeXml(s: String): String = s
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&amp;", "&")

    private fun writeSimpleXlsx(target: File, sheetName: String, rows: List<List<String>>): File {
        val sheetXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
            rows.forEachIndexed { rIdx, cols ->
                val rowNum = rIdx + 1
                append("""<row r="$rowNum">""")
                cols.forEachIndexed { cIdx, value ->
                    val colLetter = ('A' + cIdx)
                    append("""<c r="$colLetter$rowNum" t="inlineStr"><is><t>${escapeXml(value)}</t></is></c>""")
                }
                append("</row>")
            }
            append("</sheetData></worksheet>")
        }

        ZipOutputStream(FileOutputStream(target)).use { zip ->
            fun addEntry(name: String, content: String) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            addEntry(
                "[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/><Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/></Types>"""
            )
            addEntry(
                "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>"""
            )
            addEntry(
                "xl/workbook.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets><sheet name="${escapeXml(sheetName)}" sheetId="1" r:id="rId1"/></sheets></workbook>"""
            )
            addEntry(
                "xl/_rels/workbook.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/></Relationships>"""
            )
            addEntry("xl/worksheets/sheet1.xml", sheetXml)
        }
        return target
    }
}
