package com.emvrm.dukalink.util

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.emvrm.dukalink.model.Order
import com.emvrm.dukalink.model.Payment
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ReceiptPdfGenerator {
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val BORDER_INSET = 20f
    private const val LEFT = 48f
    private const val RIGHT = 547f
    private const val QTY_RIGHT = 355f
    private const val PRICE_RIGHT = 450f
    private const val TOTAL_RIGHT = 547f
    private const val ITEM_NAME_WIDTH = 245f
    private const val QTY_WIDTH = 40f
    private const val PRICE_WIDTH = 85f
    private const val TOTAL_WIDTH = 90f
    private const val TOP = 56f
    private const val BOTTOM = PAGE_HEIGHT - 56f

    fun generate(
        cacheDir: File,
        order: Order,
        payments: List<Payment>,
        businessName: String,
        businessPhone: String = ""
    ): File {
        if (!cacheDir.exists()) cacheDir.mkdirs()

        val document = PdfDocument()
        val textPaint = basePaint(9.5f, false)
        val boldPaint = basePaint(9.5f, true)
        val smallPaint = basePaint(8.5f, false)
        val titlePaint = basePaint(18f, true).apply { isAntiAlias = true }
        val headingPaint = basePaint(12f, true)
        val linePaint = Paint().apply {
            color = Color.BLACK
            strokeWidth = 0.8f
            style = Paint.Style.STROKE
            isAntiAlias = true
        }

        var pageNumber = 1
        var page = document.startPage(
            PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
        )
        var canvas = page.canvas
        var y = TOP

        fun startPage() {
            drawBorder(canvas = canvas, paint = linePaint)
        }

        fun newPage() {
            document.finishPage(page)
            pageNumber += 1
            page = document.startPage(
                PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            )
            canvas = page.canvas
            startPage()
            y = TOP
        }

        fun ensureSpace(needed: Float) {
            if (y + needed > BOTTOM) newPage()
        }

        fun drawDivider() {
            canvas.drawLine(LEFT, y, RIGHT, y, linePaint)
        }

        fun drawItemTableHeader() {
            canvas.drawText("Item", LEFT, y, boldPaint)
            drawRightFit(canvas, "Qty", QTY_RIGHT, y, QTY_WIDTH, boldPaint)
            drawRightFit(canvas, "Unit Price", PRICE_RIGHT, y, PRICE_WIDTH, boldPaint)
            drawRightFit(canvas, "Line Total", TOTAL_RIGHT, y, TOTAL_WIDTH, boldPaint)
            y += 6f
            drawDivider()
            y += 14f
        }

        fun drawAmountRow(label: String, value: String, bold: Boolean = false) {
            ensureSpace(18f)
            val paint = if (bold) boldPaint else textPaint
            drawRightFit(canvas, label, PRICE_RIGHT, y, PRICE_RIGHT - LEFT, paint)
            drawRightFit(canvas, value, TOTAL_RIGHT, y, TOTAL_WIDTH + 20f, paint)
            y += 16f
        }

        // Header
        startPage()
        val cleanBusinessName = businessName.trim().ifBlank { "DukaLink" }
        val headerName = fitText(cleanBusinessName, titlePaint, RIGHT - LEFT)
        canvas.drawText(headerName, (PAGE_WIDTH - titlePaint.measureText(headerName)) / 2f, y, titlePaint)
        y += 20f
        val cleanPhone = businessPhone.trim()
        if (cleanPhone.isNotEmpty()) {
            val phoneLine = fitText("Phone: $cleanPhone", textPaint, RIGHT - LEFT)
            canvas.drawText(phoneLine, (PAGE_WIDTH - textPaint.measureText(phoneLine)) / 2f, y, textPaint)
            y += 16f
        }
        val subtitle = "RECEIPT"
        canvas.drawText(subtitle, (PAGE_WIDTH - headingPaint.measureText(subtitle)) / 2f, y, headingPaint)
        y += 22f

        val dateFormat = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())
        val orderDate = if (order.createdAt > 0L) dateFormat.format(Date(order.createdAt)) else "Date not recorded"

        canvas.drawText("Order #${order.shortId}", LEFT, y, boldPaint)
        drawRightFit(canvas, orderDate, RIGHT, y, 200f, textPaint)
        y += 16f
        val customerLine = "Customer: ${if (order.customerId == null) "Walk-in customer" else order.displayCustomerName}"
        canvas.drawText(fitText(customerLine, textPaint, RIGHT - LEFT), LEFT, y, textPaint)
        y += 10f
        drawDivider()
        y += 16f

        // Items table
        drawItemTableHeader()
        order.items.forEach { item ->
            if (y > BOTTOM - 2f) {
                newPage()
                drawItemTableHeader()
            }
            val name = fitText(item.productName.ifBlank { "Item" }, textPaint, ITEM_NAME_WIDTH)
            canvas.drawText(name, LEFT, y, textPaint)
            drawRightFit(canvas, item.quantity.toString(), QTY_RIGHT, y, QTY_WIDTH, textPaint)
            drawRightFit(canvas, CurrencyFormatter.format(item.unitPrice), PRICE_RIGHT, y, PRICE_WIDTH, smallPaint)
            drawRightFit(canvas, CurrencyFormatter.format(item.lineTotal), TOTAL_RIGHT, y, TOTAL_WIDTH, textPaint)
            y += 16f
        }

        y += 4f
        ensureSpace(8f)
        drawDivider()
        y += 18f

        // Totals
        drawAmountRow("Subtotal", CurrencyFormatter.format(order.subtotal))
        if (order.discount > 0.0) {
            drawAmountRow("Discount", "- ${CurrencyFormatter.format(order.discount)}")
        }
        drawAmountRow("Total", CurrencyFormatter.format(order.total), bold = true)
        drawAmountRow("Amount Paid", CurrencyFormatter.format(order.amountPaid))
        drawAmountRow("Balance Due", CurrencyFormatter.format(order.balanceDue), bold = order.balanceDue > 0.0)
        drawAmountRow("Payment Status", order.status.label, bold = true)
        y += 8f

        // Payments
        ensureSpace(46f)
        drawDivider()
        y += 18f
        canvas.drawText("Payments", LEFT, y, headingPaint)
        y += 16f
        if (payments.isEmpty()) {
            canvas.drawText("No payments recorded.", LEFT, y, textPaint)
            y += 16f
        } else {
            payments.forEach { payment ->
                ensureSpace(16f)
                val paymentDate = if (payment.createdAt > 0L) {
                    dateFormat.format(Date(payment.createdAt))
                } else {
                    "Date not recorded"
                }
                val codePart = if (payment.transactionCode.isNotBlank()) {
                    " | Code: ${payment.transactionCode}"
                } else {
                    ""
                }
                val details = "$paymentDate | ${payment.method.label}$codePart"
                val label = fitText(details, textPaint, RIGHT - LEFT - TOTAL_WIDTH - 10f)
                canvas.drawText(label, LEFT, y, textPaint)
                drawRightFit(
                    canvas,
                    CurrencyFormatter.format(payment.amount),
                    TOTAL_RIGHT,
                    y,
                    TOTAL_WIDTH,
                    textPaint
                )
                y += 16f
            }
        }
        y += 10f
        ensureSpace(16f)
        val footer = fitText("Thank you for your business.", smallPaint, RIGHT - LEFT)
        canvas.drawText(footer, (PAGE_WIDTH - smallPaint.measureText(footer)) / 2f, y, smallPaint)

        document.finishPage(page)

        val file = File(cacheDir, "receipt-${order.shortId}.pdf")
        FileOutputStream(file).use { output ->
            document.writeTo(output)
        }
        document.close()
        return file
    }

    private fun basePaint(size: Float, bold: Boolean): Paint = Paint().apply {
        color = Color.BLACK
        textSize = size
        isAntiAlias = true
        typeface = Typeface.create(Typeface.DEFAULT, if (bold) Typeface.BOLD else Typeface.NORMAL)
    }

    private fun drawBorder(canvas: Canvas, paint: Paint) {
        canvas.drawRect(
            RectF(BORDER_INSET, BORDER_INSET, PAGE_WIDTH - BORDER_INSET, PAGE_HEIGHT - BORDER_INSET),
            paint
        )
    }

    private fun drawRightFit(
        canvas: Canvas,
        text: String,
        rightX: Float,
        y: Float,
        maxWidth: Float,
        paint: Paint
    ) {
        val fitted = fitText(text, paint, maxWidth)
        canvas.drawText(fitted, rightX - paint.measureText(fitted), y, paint)
    }

    private fun fitText(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        val ellipsis = "…"
        var end = text.length
        while (end > 0 && paint.measureText(text.substring(0, end) + ellipsis) > maxWidth) {
            end -= 1
        }
        return if (end <= 0) ellipsis else text.substring(0, end) + ellipsis
    }
}
