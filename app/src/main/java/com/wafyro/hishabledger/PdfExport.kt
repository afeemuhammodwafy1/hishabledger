package com.wafyro.hishabledger

import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import java.text.SimpleDateFormat
import java.util.*

internal fun buildShopPdf(vm: HishabViewModel, shop: Shop): ByteArray {
    val document = PdfDocument()
    val pageWidth = 595
    val pageHeight = 842
    val left = 36f
    val right = 559f
    var pageNumber = 1
    var page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber++).create())
    var canvas = page.canvas
    var y = 0f

    // Final Deep Forest & Warm Charcoal PDF palette
    val brandColor = android.graphics.Color.rgb(24, 61, 50)
    val mutedColor = android.graphics.Color.rgb(119, 125, 118)
    val inkColor = android.graphics.Color.rgb(32, 41, 35)
    val dividerColor = android.graphics.Color.rgb(230, 233, 226)

    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = brandColor; textSize = 22f
        typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
    }
    val subTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = inkColor; textSize = 15f
        typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
    }
    val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = mutedColor; textSize = 10.5f }
    val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = inkColor; textSize = 10f }
    val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = inkColor; textSize = 10f
        typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
    }
    val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = dividerColor; strokeWidth = 1f }
    val history = vm.activeTxs(shop.id).sortedBy { it.transactionDate }

    fun header() {
        canvas.drawText("Hishab Ledger", left, 40f, titlePaint)
        canvas.drawText(shop.name.take(44), left, 64f, subTitlePaint)
        canvas.drawText("Account Statement", left, 82f, labelPaint)
        canvas.drawText("Generated: ${formatFull(System.currentTimeMillis())}", left, 98f, labelPaint)
        canvas.drawText("Current balance: ${money(vm.balance(shop.id))}", left, 122f, boldPaint)
        canvas.drawText("Total added: ${money(vm.totalDueAdded(shop.id))}", left, 140f, labelPaint)
        canvas.drawText("Total paid: ${money(vm.totalPaid(shop.id))}", left + 245f, 140f, labelPaint)
        canvas.drawLine(left, 154f, right, 154f, linePaint)
        canvas.drawText("Date", left, 172f, boldPaint)
        canvas.drawText("Type / Note", 160f, 172f, boldPaint)
        canvas.drawText("Amount", 415f, 172f, boldPaint)
        canvas.drawText("Balance", 495f, 172f, boldPaint)
        canvas.drawLine(left, 180f, right, 180f, linePaint)
        y = 198f
    }

    fun startPage() {
        val info = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber++).create()
        page = document.startPage(info)
        canvas = page.canvas
        header()
    }

    fun finishPage() {
        canvas.drawLine(left, 812f, right, 812f, linePaint)
        canvas.drawText("From Wafyro Software  •  Hishab Ledger v$APP_VERSION  •  Page ${pageNumber - 1}", left, 829f, labelPaint)
        document.finishPage(page)
    }

    header()
    var runningBalance = 0L
    history.forEach { t ->
        runningBalance = SafeMoney.applyTx(runningBalance, t)
        val note = t.note.replace('\n', ' ').take(32)
        val type = when (t.type) {
            TxType.PAYMENT -> "Payment"
            TxType.OPENING_BALANCE -> "Opening balance"
            TxType.DUE -> "Due"
        }
        if (y > 785f) { finishPage(); startPage() }
        canvas.drawText(SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(t.transactionDate)), left, y, bodyPaint)
        canvas.drawText((type + if (note.isNotBlank()) " • $note" else "").take(40), 160f, y, bodyPaint)
        canvas.drawText(money(t.amount).take(15), 415f, y, bodyPaint)
        canvas.drawText(money(runningBalance).take(15), 495f, y, bodyPaint)
        y += 19f
        canvas.drawLine(left, y - 7f, right, y - 7f, linePaint)
    }
    if (history.isEmpty()) canvas.drawText("No transactions in this account yet.", left, y, bodyPaint)
    finishPage()
    val output = java.io.ByteArrayOutputStream()
    document.writeTo(output)
    document.close()
    return output.toByteArray()
}
