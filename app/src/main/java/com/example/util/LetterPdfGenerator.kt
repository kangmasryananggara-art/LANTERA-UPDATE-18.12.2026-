package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.StyleSpan
import com.example.R
import com.example.data.model.AppConstants
import com.example.data.model.LetterSubmission
import com.example.data.model.OfficeSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Date

object LetterPdfGenerator {

    private const val F4_WIDTH = 595
    private const val F4_HEIGHT = 842 // A4 standard points (72 dpi)
    private const val LANDSCAPE_WIDTH = 842
    private const val LANDSCAPE_HEIGHT = 595

    suspend fun generatePdf(
        context: Context,
        submission: LetterSubmission,
        settings: OfficeSettings,
    ): Result<File> = withContext(Dispatchers.IO) {
        val doc = PdfDocument()
        try {
            if (submission.serviceCode == "F.09") {
                val pageInfo = PdfDocument.PageInfo.Builder(LANDSCAPE_WIDTH, LANDSCAPE_HEIGHT, 1).create()
                val page = doc.startPage(pageInfo)
                drawDeathCertificate3Up(page.canvas, submission, settings)
                doc.finishPage(page)
            } else {
                val pageInfo = PdfDocument.PageInfo.Builder(F4_WIDTH, F4_HEIGHT, 1).create()
                val page = doc.startPage(pageInfo)
                val opts = BitmapFactory.Options().apply { inScaled = false }
                val rawLogo = BitmapFactory.decodeResource(context.resources, R.drawable.logo_kota_banjar, opts)
                val logo = rawLogo?.let { trimLogoBitmap(it) }
                try {
                    drawStandardLetter(page.canvas, logo, submission, settings)
                } finally {
                    if (logo != null && logo !== rawLogo) logo.recycle()
                    rawLogo?.recycle()
                }
                doc.finishPage(page)
            }
            val dir = File(context.filesDir, "pdfs").apply { mkdirs() }
            val safeName = submission.trackingCode.replace(Regex("[^A-Za-z0-9_-]"), "_")
            val file = File(dir, "${safeName}.pdf")
            FileOutputStream(file).use { doc.writeTo(it) }
            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            try { doc.close() } catch (_: Exception) {}
        }
    }

    suspend fun renderFirstPageBitmap(file: File, maxWidth: Int = 1080): Bitmap? =
        withContext(Dispatchers.IO) {
            var pfd: ParcelFileDescriptor? = null
            var renderer: PdfRenderer? = null
            var page: PdfRenderer.Page? = null
            try {
                pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                renderer = PdfRenderer(pfd)
                if (renderer.pageCount <= 0) return@withContext null
                page = renderer.openPage(0)
                val scale = maxWidth.toFloat() / page.width.toFloat()
                val bmp = Bitmap.createBitmap(
                    maxWidth,
                    (page.height * scale).toInt().coerceAtLeast(1),
                    Bitmap.Config.ARGB_8888,
                )
                bmp.eraseColor(Color.WHITE)
                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bmp
            } catch (_: Exception) {
                null
            } finally {
                try { page?.close() } catch (_: Exception) {}
                try { renderer?.close() } catch (_: Exception) {}
                try { pfd?.close() } catch (_: Exception) {}
            }
        }

    fun launchSystemPrint(context: Context, pdfFile: File, jobName: String, isLandscape: Boolean) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?,
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(pdfFile.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(1)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback,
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
        }
        val attrs = PrintAttributes.Builder()
            .setMediaSize(if (isLandscape) PrintAttributes.MediaSize.ISO_A4.asLandscape() else PrintAttributes.MediaSize.ISO_A4)
            .build()
        printManager.print(jobName, adapter, attrs)
    }

    private fun drawWrapped(
        canvas: Canvas,
        text: CharSequence,
        paint: TextPaint,
        x: Float,
        y: Float,
        width: Int,
        align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL,
        lineMult: Float = 1.28f,
    ): Float {
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(20))
            .setAlignment(align)
            .setLineSpacing(0f, lineMult)
            .setIncludePad(false)
            .build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
        return y + layout.height
    }

    /**
     * Crops transparent/near-white margins and ignores isolated stray specks (such as single pixels
     * outside the Kota Banjar shield) while preserving the sharp top and bottom points of the emblem.
     */
    private fun trimLogoBitmap(src: Bitmap): Bitmap {
        val w = src.width
        val h = src.height
        if (w <= 8 || h <= 8) return src
        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)

        fun isInk(px: Int): Boolean {
            val a = Color.alpha(px)
            if (a < 40) return false
            val r = Color.red(px)
            val g = Color.green(px)
            val b = Color.blue(px)
            return r < 238 || g < 238 || b < 238
        }

        val minColInk = (h / 40).coerceAtLeast(6)
        var left = 0
        while (left < w) {
            var count = 0
            for (y in 0 until h) if (isInk(pixels[y * w + left])) count++
            if (count >= minColInk) break
            left++
        }
        var right = w - 1
        while (right > left) {
            var count = 0
            for (y in 0 until h) if (isInk(pixels[y * w + right])) count++
            if (count >= minColInk) break
            right--
        }
        if (right - left < 8) return src

        var top = 0
        while (top < h) {
            var found = false
            val rowOffset = top * w
            for (x in left..right) {
                if (isInk(pixels[rowOffset + x])) {
                    found = true
                    break
                }
            }
            if (found) break
            top++
        }
        var bottom = h - 1
        while (bottom > top) {
            var found = false
            val rowOffset = bottom * w
            for (x in left..right) {
                if (isInk(pixels[rowOffset + x])) {
                    found = true
                    break
                }
            }
            if (found) break
            bottom--
        }
        if (bottom - top < 8) return src

        val pad = 2
        val cropL = (left - pad).coerceAtLeast(0)
        val cropT = (top - pad).coerceAtLeast(0)
        val cropR = (right + pad).coerceAtMost(w - 1)
        val cropB = (bottom + pad).coerceAtMost(h - 1)
        val cropW = cropR - cropL + 1
        val cropH = cropB - cropT + 1
        if (cropL == 0 && cropT == 0 && cropW == w && cropH == h) return src
        return Bitmap.createBitmap(src, cropL, cropT, cropW, cropH)
    }

    private fun drawCenteredFittedText(
        canvas: Canvas,
        text: String,
        centerX: Float,
        baselineY: Float,
        paint: Paint,
        maxWidth: Float,
        minTextSize: Float = 6.5f,
    ) {
        val originalSize = paint.textSize
        var size = originalSize
        while (size > minTextSize && paint.measureText(text) > maxWidth) {
            size -= 0.2f
            paint.textSize = size
        }
        canvas.drawText(text, centerX, baselineY, paint)
        paint.textSize = originalSize
    }

    private fun drawStandardLetter(
        canvas: Canvas,
        logo: Bitmap?,
        sub: LetterSubmission,
        settings: OfficeSettings,
    ) {
        canvas.drawColor(Color.WHITE)
        val marginL = 54f
        val marginR = 54f
        val contentW = F4_WIDTH - marginL - marginR
        val pageCenterX = F4_WIDTH / 2f

        // Kop Surat — logo on left margin (aspect-fitted), text strictly centered on pageCenterX
        var logoRight = marginL
        if (logo != null && logo.width > 0 && logo.height > 0) {
            val maxLogoW = 60f
            val maxLogoH = 74f
            val scale = minOf(maxLogoW / logo.width.toFloat(), maxLogoH / logo.height.toFloat())
            val drawW = logo.width * scale
            val drawH = logo.height * scale
            val logoLeft = marginL + 2f
            val headerMidY = 75.5f // Optical midpoint of the 5 letterhead text lines
            val logoTop = headerMidY - drawH / 2f
            val dest = RectF(logoLeft, logoTop, logoLeft + drawW, logoTop + drawH)
            val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(logo, null, dest, bitmapPaint)
            logoRight = dest.right
        }

        // Max symmetric width centered around pageCenterX that preserves a clean gap beside the logo
        val maxCenteredHeaderW = ((pageCenterX - logoRight - 10f) * 2f).coerceAtMost(contentW)
        val pKop1 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK; textSize = 14f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD); textAlign = Paint.Align.CENTER
        }
        val pKop2 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK; textSize = 17.5f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD); textAlign = Paint.Align.CENTER
        }
        val pKopSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK; textSize = 8.4f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL); textAlign = Paint.Align.CENTER
        }
        val phoneText = settings.officePhone.ifBlank { AppConstants.DEFAULT_OFFICE_PHONE }.trim()
        val websiteText = settings.officeWebsite.ifBlank { AppConstants.DEFAULT_OFFICE_WEBSITE }.trim()

        drawCenteredFittedText(canvas, "PEMERINTAH KOTA BANJAR", pageCenterX, 49.5f, pKop1, maxCenteredHeaderW)
        drawCenteredFittedText(canvas, "KECAMATAN BANJAR", pageCenterX, 66f, pKop1, maxCenteredHeaderW)
        drawCenteredFittedText(canvas, "KELURAHAN MEKARSARI", pageCenterX, 85.5f, pKop2, maxCenteredHeaderW)
        drawCenteredFittedText(
            canvas,
            "Jalan Tentara Pelajar No. 12. Banjar 46321 Jawa Barat Telepon $phoneText",
            pageCenterX,
            99.5f,
            pKopSub,
            maxCenteredHeaderW,
        )
        drawCenteredFittedText(
            canvas,
            "Website : $websiteText",
            pageCenterX,
            111f,
            pKopSub,
            maxCenteredHeaderW,
        )

        val linePaintThick = Paint().apply { color = Color.BLACK; strokeWidth = 2.4f }
        val linePaintThin = Paint().apply { color = Color.BLACK; strokeWidth = 0.85f }
        canvas.drawLine(marginL, 120.5f, F4_WIDTH - marginR, 120.5f, linePaintThick)
        canvas.drawLine(marginL, 123.8f, F4_WIDTH - marginR, 123.8f, linePaintThin)

        val def = AppConstants.serviceByCode(sub.serviceCode)
        val pTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK; textSize = 12f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER; isUnderlineText = true
        }
        val pNomor = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK; textSize = 10.5f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        var y = 150f
        val titleText = when {
            sub.serviceCode == "F.20" -> "SURAT KETERANGAN"
            sub.serviceCode == "F.13" && AppConstants.isDomicileCompany(sub.domicileSubtype) -> "SURAT KETERANGAN DOMISILI PERUSAHAAN"
            else -> def.letterTitle
        }
        drawCenteredFittedText(canvas, titleText, pageCenterX, y, pTitle, contentW, minTextSize = 9.5f)
        y += 16f
        val requestDate = sub.createdAt?.toDate() ?: Date()
        val nomor = sub.letterNumber.ifBlank { FormatUtils.formatBlankLetterNumber(sub.serviceCode, requestDate) }
        drawCenteredFittedText(canvas, "Nomor : $nomor", pageCenterX, y, pNomor, contentW, minTextSize = 8.5f)
        y += 28f

        val pBody = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK; textSize = 10.5f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val pBodyBold = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK; textSize = 10.5f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        val streetLine = AppConstants.formatStreetLine(sub.field("alamat_detail"), sub.rt, sub.rw, sub.lingkungan)
        val fullAddress = AppConstants.formatFullAddress(sub.field("alamat_detail"), sub.rt, sub.rw, sub.lingkungan)
        val ttl = listOf(sub.field("tempat_lahir"), sub.field("tanggal_lahir")).filter { it.isNotBlank() }.joinToString(", ")

        fun drawKeyValueRows(
            rows: List<Pair<String, String>>,
            indent: Float = 24f,
            labelW: Float = 132f,
            boldKeys: Set<String> = emptySet(),
        ) {
            val valX = marginL + indent + labelW + 12f
            val valW = (contentW - indent - labelW - 14f).toInt()
            for ((k, v) in rows) {
                if (k.isEmpty()) {
                    y = drawWrapped(canvas, v, pBody, valX, y, valW, lineMult = 1.2f)
                    y += 4f
                } else {
                    drawWrapped(canvas, k, pBody, marginL + indent, y, labelW.toInt(), lineMult = 1.2f)
                    drawWrapped(canvas, ":", pBody, marginL + indent + labelW + 2f, y, 10, lineMult = 1.2f)
                    val valPaint = if (k in boldKeys) pBodyBold else pBody
                    y = drawWrapped(canvas, v.ifBlank { "-" }, valPaint, valX, y, valW, lineMult = 1.2f)
                    y += 5f
                }
            }
        }

        val intro = when (sub.serviceCode) {
            "F.11", "F.20" -> "Yang bertanda tangan di bawah ini, Lurah Mekarsari Kecamatan Banjar Kota Banjar, menerangkan seseorang :"
            "F.19" -> "Yang bertanda tangan di bawah ini Lurah Mekarsari Kecamatan Banjar Kota Banjar menerangkan seseorang di bawah ini :"
            "F.22" -> "Yang bertanda tangan di bawah ini Lurah Mekarsari Kecamatan Banjar Kota Banjar, menerangkan dengan sebenarnya bahwa :"
            else -> "Yang bertanda tangan di bawah ini, Lurah Mekarsari Kecamatan Banjar Kota Banjar, menerangkan bahwa :"
        }
        y = drawWrapped(canvas, "        $intro", pBody, marginL, y, contentW.toInt())
        y += 14f

        fun addressRows(
            label: String,
            detailLine: String = streetLine,
            withPeriod: Boolean = false,
        ): List<Pair<String, String>> {
            val suffix = if (withPeriod) "${AppConstants.ADDRESS_SUFFIX}." else AppConstants.ADDRESS_SUFFIX
            return if (detailLine.isBlank()) {
                listOf(label to suffix)
            } else {
                listOf(label to detailLine, "" to suffix)
            }
        }

        val defaultTwoLineKtp = if (streetLine.isBlank()) AppConstants.ADDRESS_SUFFIX else "$streetLine\n${AppConstants.ADDRESS_SUFFIX}"

        when (sub.serviceCode) {
            "F.11" -> {
                val alamatKtp = sub.field("alamat_ktp").ifBlank { defaultTwoLineKtp }
                drawKeyValueRows(
                    listOf(
                        "Nama" to sub.applicantName,
                        "NIK" to sub.nik,
                        "Tempat/Tgl. Lahir" to ttl,
                        "Jenis Kelamin" to sub.field("jenis_kelamin"),
                        "Agama" to sub.field("agama"),
                        "Status Perkawinan" to sub.field("status_perkawinan"),
                        "Pekerjaan" to sub.field("pekerjaan"),
                        "Alamat KTP" to alamatKtp,
                    ) + addressRows("Alamat Domisili", streetLine, withPeriod = true)
                )
                y += 10f
                y = drawWrapped(
                    canvas,
                    formatDomicileResidenceStatement(sub),
                    pBody, marginL, y, contentW.toInt(),
                )
                y += 12f
                y = drawPurpose(canvas, pBody, pBodyBold, marginL, contentW.toInt(), y, sub.purpose)
            }

            "F.13" -> {
                val subtype = sub.domicileSubtype.ifBlank { "Lembaga" }
                val alamatKtpF13 = sub.field("alamat_ktp")
                val ktpRowIfPresent = if (alamatKtpF13.isNotBlank()) {
                    listOf("Alamat KTP" to alamatKtpF13)
                } else {
                    emptyList()
                }
                when {
                    subtype.equals("Sekolah", true) -> {
                        val namaSekolah = sub.field("nama_instansi").ifBlank { sub.applicantName }
                        drawKeyValueRows(
                            listOf(
                                "Nama Sekolah" to namaSekolah,
                                "Kepala Sekolah" to sub.field("pimpinan"),
                                "NPSN" to sub.field("npsn"),
                            ) + ktpRowIfPresent + addressRows("Alamat")
                        )
                        y += 10f
                        y = drawWrapped(
                            canvas,
                            "        Benar bahwa $namaSekolah tersebut di atas menurut sepengetahuan kami serta berdasarkan keterangan dari Ketua RT/RW setempat, benar beralamat/berdomisili di $fullAddress.",
                            pBody, marginL, y, contentW.toInt(),
                        )
                        y += 12f
                        y = drawPurpose(canvas, pBody, pBodyBold, marginL, contentW.toInt(), y, sub.purpose)
                    }
                    AppConstants.isDomicileCompany(subtype) -> {
                        val namaPerusahaan = sub.field("nama_instansi").ifBlank { sub.applicantName }
                        val namaLabel = when {
                            AppConstants.isDomicilePt(subtype) -> "Nama PT"
                            AppConstants.isDomicileCv(subtype) -> "Nama CV"
                            else -> "Nama Perusahaan"
                        }
                        val pimpinanLabel = if (AppConstants.isDomicilePt(subtype) || AppConstants.isDomicileCv(subtype)) {
                            "Direktur"
                        } else {
                            "Pimpinan / Direktur"
                        }
                        val bidangUsaha = sub.field("bidang_usaha")
                        val legalitas = sub.field("nomor_legalitas")
                        val rows = buildList {
                            add(namaLabel to namaPerusahaan)
                            add(pimpinanLabel to sub.field("pimpinan"))
                            if (bidangUsaha.isNotBlank()) add("Bidang Usaha" to bidangUsaha)
                            if (legalitas.isNotBlank()) add("No. Akta / NIB" to legalitas)
                            addAll(ktpRowIfPresent)
                            addAll(addressRows("Alamat"))
                        }
                        drawKeyValueRows(rows, boldKeys = setOf("Bidang Usaha"))
                        y += 10f
                        y = drawWrapped(
                            canvas,
                            "        Benar bahwa $namaPerusahaan tersebut di atas menurut sepengetahuan kami serta berdasarkan keterangan dari Ketua RT/RW setempat, benar beralamat/berdomisili di $fullAddress.",
                            pBody, marginL, y, contentW.toInt(),
                        )
                        y += 12f
                        y = drawPurpose(canvas, pBody, pBodyBold, marginL, contentW.toInt(), y, sub.purpose)
                    }
                    else -> {
                        val namaLembaga = sub.field("nama_instansi").ifBlank { sub.applicantName }
                        drawKeyValueRows(
                            listOf(
                                "Nama $subtype" to namaLembaga,
                                "Ketua" to sub.field("pimpinan"),
                                "Sekretaris" to sub.field("sekretaris"),
                                "Bendahara" to sub.field("bendahara"),
                            ) + ktpRowIfPresent + addressRows("Alamat")
                        )
                        y += 10f
                        y = drawWrapped(
                            canvas,
                            "        Benar bahwa $namaLembaga tersebut di atas menurut sepengetahuan kami serta berdasarkan keterangan dari Ketua RT/RW setempat, benar beralamat/berdomisili di $fullAddress.",
                            pBody, marginL, y, contentW.toInt(),
                        )
                        y += 12f
                        y = drawPurpose(canvas, pBody, pBodyBold, marginL, contentW.toInt(), y, sub.purpose)
                    }
                }
            }

            "F.19" -> {
                drawKeyValueRows(
                    listOf(
                        "Nama" to sub.applicantName,
                        "Tempat, Tgl. Lahir" to ttl,
                        "Jenis Kelamin" to sub.field("jenis_kelamin"),
                        "Agama" to sub.field("agama"),
                        "Status Perkawinan" to sub.field("status_perkawinan").ifBlank { "Belum Kawin" },
                        "Pekerjaan" to sub.field("pekerjaan"),
                        "Alamat" to streetLine,
                        "" to AppConstants.ADDRESS_SUFFIX,
                    )
                )
                y += 10f
                y = drawWrapped(
                    canvas,
                    "        Benar yang bersangkutan adalah penduduk/warga Kelurahan Mekarsari yang bertempat tinggal di alamat tersebut di atas serta berdasarkan keterangan dari ketua RT/RW setempat, dan menurut pengakuan dari yang bersangkutan sampai dengan saat ini Belum Menikah.",
                    pBody, marginL, y, contentW.toInt(),
                )
                y += 12f
                y = drawPurpose(canvas, pBody, pBodyBold, marginL, contentW.toInt(), y, sub.purpose)
            }

            "F.20" -> {
                val statusJd = sub.field("status_janda_duda").ifBlank { "Janda/Duda" }
                drawKeyValueRows(
                    listOf(
                        "Nama" to sub.applicantName,
                        "Tempat/Tgl. Lahir" to ttl,
                        "Jenis Kelamin" to sub.field("jenis_kelamin"),
                        "Pekerjaan" to sub.field("pekerjaan"),
                        "Agama" to sub.field("agama"),
                        "Status" to statusJd,
                        "Alamat" to streetLine,
                        "" to AppConstants.ADDRESS_SUFFIX,
                    )
                )
                y += 10f
                y = drawWrapped(
                    canvas,
                    "        Benar yang bersangkutan adalah penduduk/warga sesuai alamat di atas, serta berdasarkan keterangan dari Ketua RT/RW setempat dan keterangan dari yang bersangkutan, orang tersebut berstatus $statusJd.",
                    pBody, marginL, y, contentW.toInt(),
                )
                y += 12f
                y = drawPurpose(canvas, pBody, pBodyBold, marginL, contentW.toInt(), y, sub.purpose)
            }

            "F.22" -> {
                drawKeyValueRows(
                    listOf(
                        "Nama" to sub.applicantName,
                        "Tempat / Tgl. Lahir" to ttl,
                        "Jenis Kelamin" to sub.field("jenis_kelamin"),
                        "Agama" to sub.field("agama"),
                        "Status Perkawinan" to sub.field("status_perkawinan"),
                        "Pekerjaan" to sub.field("pekerjaan"),
                        "Alamat" to streetLine,
                        "" to "${AppConstants.ADDRESS_SUFFIX}.",
                    )
                )
                y += 8f
                y = drawWrapped(
                    canvas,
                    "        Berdasarkan surat keterangan yang bersangkutan dan diketahui RT/RW setempat orang tersebut di atas adalah benar warga penduduk Kelurahan Mekarsari Kecamatan Banjar Kota Banjar, dan yang bersangkutan benar pada saat ini merupakan keluarga TIDAK MAMPU, dan merupakan orang tua/wali dari :",
                    pBody, marginL, y, contentW.toInt(),
                )
                y += 10f
                val anakTtl = listOf(sub.field("anak_tempat_lahir"), sub.field("anak_tanggal_lahir")).filter { it.isNotBlank() }.joinToString(", ")
                drawKeyValueRows(
                    listOf(
                        "Nama" to sub.field("anak_nama"),
                        "NIK" to sub.field("anak_nik"),
                        "Tempat Tgl. Lahir" to anakTtl,
                        "Jenis Kelamin" to sub.field("anak_jenis_kelamin").ifBlank { "Laki-laki" },
                        "Alamat" to sub.field("anak_alamat").ifBlank { streetLine },
                        "" to "${AppConstants.ADDRESS_SUFFIX}.",
                    )
                )
                y += 8f
                y = drawPurpose(canvas, pBody, pBodyBold, marginL, contentW.toInt(), y, sub.purpose)
            }

            "F.23" -> {
                drawKeyValueRows(
                    listOf(
                        "Nama" to sub.applicantName,
                        "Tempat/Tgl. Lahir" to ttl,
                        "Jenis Kelamin" to sub.field("jenis_kelamin"),
                        "Agama" to sub.field("agama"),
                        "Pekerjaan" to sub.field("pekerjaan"),
                        "Alamat" to streetLine,
                        "" to "${AppConstants.ADDRESS_SUFFIX}.",
                    )
                )
                y += 10f
                val nominal = FormatUtils.formatRupiah(sub.field("penghasilan_nominal"))
                val terbilang = sub.field("penghasilan_terbilang").ifBlank {
                    FormatUtils.terbilangRupiah(sub.field("penghasilan_nominal"))
                }
                y = drawWrapped(
                    canvas,
                    "        Orang tersebut di atas adalah Penduduk/Warga Kelurahan Mekarsari Kecamatan Banjar Kota Banjar, menurut keterangan dari yang bersangkutan dan berdasarkan keterangan dari RT/RW setempat, saat ini mempunyai penghasilan sebesar Rp. $nominal ($terbilang) per bulan.",
                    pBody, marginL, y, contentW.toInt(),
                )
                y += 12f
                y = drawPurpose(canvas, pBody, pBodyBold, marginL, contentW.toInt(), y, sub.purpose)
            }

            "F.24" -> {
                drawKeyValueRows(
                    listOf(
                        "Nama" to sub.applicantName,
                        "Tempat/Tgl. Lahir" to ttl,
                        "Jenis Kelamin" to sub.field("jenis_kelamin"),
                        "Agama" to sub.field("agama"),
                        "Status Perkawinan" to sub.field("status_perkawinan"),
                        "Pekerjaan" to sub.field("pekerjaan"),
                        "Alamat" to streetLine,
                        "" to "${AppConstants.ADDRESS_SUFFIX}.",
                    )
                )
                y += 10f
                val bidang = sub.field("bidang_usaha").trim().ifBlank { "-" }
                val skuBody = SpannableStringBuilder(
                    "        Benar yang bersangkutan adalah penduduk/warga sesuai alamat di atas, serta berdasarkan keterangan dari Ketua RT/RW setempat dan keterangan dari yang bersangkutan mempunyai usaha dibidang : \u201D ",
                ).apply {
                    val start = length
                    append(bidang)
                    setSpan(StyleSpan(Typeface.BOLD), start, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    append(" \u201C")
                }
                y = drawWrapped(canvas, skuBody, pBody, marginL, y, contentW.toInt())
                y += 12f
                y = drawPurpose(canvas, pBody, pBodyBold, marginL, contentW.toInt(), y, sub.purpose)
            }

            "F.27" -> {
                drawKeyValueRows(
                    listOf(
                        "Nama" to sub.applicantName,
                        "NIK" to sub.nik,
                        "Tempat/Tgl. Lahir" to ttl,
                        "Jenis Kelamin" to sub.field("jenis_kelamin"),
                        "Agama" to sub.field("agama"),
                        "Status Perkawinan" to sub.field("status_perkawinan"),
                        "Pekerjaan" to sub.field("pekerjaan"),
                        "Alamat" to streetLine,
                        "" to "${AppConstants.ADDRESS_SUFFIX}.",
                    )
                )
                y += 10f
                y = drawWrapped(
                    canvas,
                    "        Benar orang tersebut di atas adalah penduduk/warga Kelurahan Mekarsari dan menurut pernyataan dari yang bersangkutan serta berdasarkan keterangan dari ketua RT/RW setempat benar orang tersebut di atas Belum Memiliki Rumah.",
                    pBody, marginL, y, contentW.toInt(),
                )
                y += 12f
                y = drawPurpose(canvas, pBody, pBodyBold, marginL, contentW.toInt(), y, sub.purpose)
            }

            "F.28" -> {
                drawKeyValueRows(
                    listOf(
                        "Nama" to sub.applicantName,
                        "NIK" to sub.nik,
                        "Alamat KTP" to sub.field("alamat_ktp").ifBlank { defaultTwoLineKtp },
                    )
                )
                y += 8f
                y = drawWrapped(canvas, "        Benar memiliki/menjalankan usaha dengan data sebagai berikut:", pBody, marginL, y, contentW.toInt())
                y += 8f
                drawKeyValueRows(
                    listOf(
                        "Nama Usaha" to sub.field("nama_usaha"),
                        "Bidang Usaha" to sub.field("bidang_usaha"),
                    ) + addressRows("Alamat Usaha"),
                    boldKeys = setOf("Bidang Usaha"),
                )
                y += 10f
                y = drawPurpose(
                    canvas = canvas,
                    pBody = pBody,
                    pBodyBold = pBodyBold,
                    marginL = marginL,
                    contentW = contentW.toInt(),
                    startY = y,
                    purpose = sub.purpose,
                    introText = "        Surat keterangan ini dibuat sebagai bukti domisili usaha untuk keperluan :",
                )
            }

            "F.38" -> {
                drawKeyValueRows(
                    listOf(
                        "Nama" to sub.applicantName,
                        "Tempat/Tgl. Lahir" to ttl,
                        "Status Perkawinan" to sub.field("status_perkawinan"),
                        "Jenis Kelamin" to sub.field("jenis_kelamin"),
                        "Agama" to sub.field("agama"),
                        "Pekerjaan" to sub.field("pekerjaan").ifBlank { "Belum/Tidak Bekerja" },
                        "Alamat" to streetLine,
                        "" to "${AppConstants.ADDRESS_SUFFIX}.",
                    )
                )
                y += 10f
                y = drawWrapped(
                    canvas,
                    "        Benar orang tersebut di atas adalah penduduk/warga Kelurahan Mekarsari dan menurut pernyataan dari yang bersangkutan serta berdasarkan keterangan dari ketua RT/RW setempat benar orang tersebut di atas Belum Bekerja.",
                    pBody, marginL, y, contentW.toInt(),
                )
                y += 12f
                y = drawPurpose(canvas, pBody, pBodyBold, marginL, contentW.toInt(), y, sub.purpose)
            }

            else -> { // F.07 KIS PBI
                val noKk = sub.field("no_kk")
                val tanggungan = sub.field("jumlah_tanggungan")
                drawKeyValueRows(
                    buildList {
                        add("Nama" to sub.applicantName)
                        add("NIK" to sub.nik)
                        if (noKk.isNotBlank()) add("No. Kartu Keluarga" to noKk)
                        add("Tempat/Tgl. Lahir" to ttl)
                        add("Jenis Kelamin" to sub.field("jenis_kelamin"))
                        add("Agama" to sub.field("agama"))
                        add("Status Perkawinan" to sub.field("status_perkawinan"))
                        add("Pekerjaan" to sub.field("pekerjaan"))
                        if (tanggungan.isNotBlank()) add("Jumlah Tanggungan" to tanggungan)
                        add("Alamat" to streetLine)
                        add("" to "${AppConstants.ADDRESS_SUFFIX}.")
                    }
                )
                y += 10f
                y = drawWrapped(
                    canvas,
                    "        Benar yang bersangkutan adalah penduduk/warga Kelurahan Mekarsari sesuai alamat di atas dan berdasarkan keterangan Ketua RT/RW setempat direkomendasikan untuk pengajuan Kartu Indonesia Sehat Penerima Bantuan Iuran (KIS PBI).",
                    pBody, marginL, y, contentW.toInt(),
                )
                y += 12f
                y = drawPurpose(canvas, pBody, pBodyBold, marginL, contentW.toInt(), y, sub.purpose)
            }
        }

        // Closing sentence
        y = drawWrapped(
            canvas,
            "        Demikian surat keterangan ini kami buat dengan sebenarnya untuk dapat dipergunakan sebagaimana mestinya.",
            pBody, marginL, y, contentW.toInt(),
        )
        y += 28f

        // Signature block (aligned per Tata Naskah Dinas with hanging "a.n.")
        val signer = AppConstants.resolveSigner(sub.field(AppConstants.FORM_KEY_SIGNER_ID), settings)
        val sigW = 228f
        val sigX = F4_WIDTH - marginR - sigW
        val anIndent = pBody.measureText("a.n. ")
        val letterDate = FormatUtils.formatDateLong(requestDate)
        y = drawWrapped(canvas, "Mekarsari, $letterDate", pBody, sigX, y, sigW.toInt(), lineMult = 1.2f)
        if (signer.anLine.isNotBlank()) {
            val anX = if (signer.anLine.startsWith("a.n.")) sigX - anIndent else sigX
            val anW = if (signer.anLine.startsWith("a.n.")) sigW + anIndent else sigW
            y = drawWrapped(canvas, signer.anLine, pBody, anX, y + 2f, anW.toInt(), lineMult = 1.2f)
        }
        signer.roleLines.forEach { roleLine ->
            if (roleLine.isNotBlank()) {
                y = drawWrapped(canvas, roleLine, pBody, sigX, y + 1f, sigW.toInt(), lineMult = 1.2f)
            }
        }
        val sigGap = (F4_HEIGHT - 68f - y).coerceIn(32f, 54f)
        y += sigGap
        val pSigName = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK; textSize = 10.2f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD); isUnderlineText = true
        }
        y = drawWrapped(canvas, signer.name, pSigName, sigX, y, sigW.toInt(), lineMult = 1.15f)
        drawWrapped(canvas, "NIP. ${signer.nip}", pBody, sigX, y + 2f, sigW.toInt(), lineMult = 1.15f)

        // Subtle tracking footer
        val pFoot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.DKGRAY; textSize = 7.5f }
        canvas.drawText("Kode Layanan: ${sub.trackingCode} | ${sub.serviceCode} | LANTERA MEKARSARI", marginL, F4_HEIGHT - 22f, pFoot)
    }

    fun formatDomicileResidenceStatement(sub: LetterSubmission): String {
        val fullAddress = AppConstants.formatFullAddress(
            sub.field("alamat_detail"),
            sub.rt,
            sub.rw,
            sub.lingkungan,
        )
        return "        Bahwa orang tersebut menurut keterangan dari Ketua RT/RW setempat, benar saat ini tinggal/berdomisili di $fullAddress."
    }

    fun formatPurposeText(purpose: String): String {
        val cleaned = purpose.trim().trim('"', '\'', '\u201C', '\u201D', ' ')
        if (cleaned.isBlank()) return "\" - \""
        val lower = cleaned.lowercase()
        val alreadyPrefixed = lower.startsWith("melengkapi persyaratan administrasi") ||
            lower.startsWith("untuk melengkapi persyaratan administrasi") ||
            lower.startsWith("melengkapi ")
        return if (alreadyPrefixed) {
            "\" $cleaned \""
        } else {
            "\" Melengkapi Persyaratan Administrasi ke $cleaned \""
        }
    }

    private fun drawPurpose(
        canvas: Canvas,
        pBody: TextPaint,
        pBodyBold: TextPaint,
        marginL: Float,
        contentW: Int,
        startY: Float,
        purpose: String,
        introText: String = "        Surat keterangan ini akan dipergunakan untuk keperluan :",
    ): Float {
        var y = drawWrapped(canvas, introText, pBody, marginL, startY, contentW)
        y += 6f
        val formatted = formatPurposeText(purpose)
        y = drawWrapped(canvas, formatted, pBodyBold, marginL + 16f, y, contentW - 32, Layout.Alignment.ALIGN_CENTER)
        return y + 12f
    }

    // F.09 Exact 3-Column Landscape Slip ("UNTUK YANG BERSANGKUTAN")
    private fun drawDeathCertificate3Up(
        canvas: Canvas,
        sub: LetterSubmission,
        settings: OfficeSettings,
    ) {
        canvas.drawColor(Color.WHITE)
        val margin = 12f
        val topLabelH = 18f
        val totalW = LANDSCAPE_WIDTH - margin * 2
        val colW = totalW / 3f
        val boxTop = margin + topLabelH
        val boxBottom = LANDSCAPE_HEIGHT - margin

        val pOuter = Paint().apply { color = Color.BLACK; style = Paint.Style.STROKE; strokeWidth = 2.0f }
        val pInner = Paint().apply { color = Color.BLACK; style = Paint.Style.STROKE; strokeWidth = 0.8f }
        val pTop = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK; textSize = 9.2f; typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD); textAlign = Paint.Align.CENTER
        }
        val pTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK; textSize = 10.2f; typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD); textAlign = Paint.Align.CENTER; isUnderlineText = true
        }
        val pSmallCenter = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK; textSize = 8.4f; typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL); textAlign = Paint.Align.CENTER
        }
        val pBody = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK; textSize = 8.2f; typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
        }
        val pBold = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK; textSize = 8.0f; typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD); isUnderlineText = true
        }

        val requestDate = sub.createdAt?.toDate() ?: Date()
        val signer = AppConstants.resolveSigner(sub.field(AppConstants.FORM_KEY_SIGNER_ID), settings)
        val nomor = sub.letterNumber.ifBlank { FormatUtils.formatBlankLetterNumber("F.09", requestDate, compact = true) }
        val almAddr = AppConstants.formatStreetLine(sub.field("alamat_detail"), sub.rt, sub.rw, sub.lingkungan)
        val letterDate = FormatUtils.formatDateLong(requestDate)
        val anIndent = pBody.measureText("a.n. ")

        val labels = listOf("UNTUK YANG BERSANGKUTAN", "UNTUK YANG BERSANGKUTAN", "ARSIP KELURAHAN")
        for (i in 0 until 3) {
            val left = margin + i * colW + (if (i == 0) 0f else 2f)
            val right = margin + (i + 1) * colW - (if (i == 2) 0f else 2f)
            val w = right - left
            val pad = 10f
            val innerW = (w - pad * 2).toInt()

            canvas.drawText(labels[i], left + w / 2f, margin + 12f, pTop)
            canvas.drawRect(left, boxTop, right, boxBottom, pOuter)
            canvas.drawRect(left + 2.5f, boxTop + 2.5f, right - 2.5f, boxBottom - 2.5f, pInner)

            var y = boxTop + 20f
            canvas.drawText("KETERANGAN KEMATIAN", left + w / 2f, y, pTitle)
            y += 12f
            canvas.drawText("Nomor: $nomor", left + w / 2f, y, pSmallCenter)
            y += 18f

            y = drawWrapped(canvas, "Yang bertanda tangan di bawah ini, menerangkan bahwa:", pBody, left + pad, y, innerW, lineMult = 1.15f)
            y += 6f

            fun row(k: String, v: String) {
                val lw = 68
                if (k.isNotEmpty()) {
                    drawWrapped(canvas, k, pBody, left + pad, y, lw, lineMult = 1.1f)
                    drawWrapped(canvas, ":", pBody, left + pad + lw, y, 6, lineMult = 1.1f)
                }
                y = drawWrapped(canvas, v.ifBlank { "-" }, pBody, left + pad + lw + 6, y, innerW - lw - 6, lineMult = 1.1f)
                y += 3f
            }

            row("Nama", sub.field("alm_nama"))
            row("NIK", sub.field("alm_nik"))
            row("TTL", sub.field("alm_ttl"))
            row("Jenis Kelamin", sub.field("alm_jk"))
            row("Agama", sub.field("alm_agama"))
            row("Pekerjaan", sub.field("alm_pekerjaan"))
            row("Alamat", almAddr)
            row("", AppConstants.ADDRESS_SUFFIX_SHORT)

            y += 4f
            y = drawWrapped(canvas, "Telah meninggal dunia pada :", pBody, left + pad, y, innerW, lineMult = 1.15f)
            y += 3f
            row("Hari/Tanggal", sub.field("meninggal_hari_tgl"))
            row("Waktu", "Pukul ${sub.field("meninggal_waktu").ifBlank { "....." }} WIB")
            row("Di", sub.field("meninggal_tempat"))
            row("Dikarenakan", sub.field("meninggal_sebab"))
            row("Dimakamkan", sub.field("meninggal_makam"))

            y += 4f
            y = drawWrapped(canvas, "Surat keterangan ini dibuat atas pelapor :", pBody, left + pad, y, innerW, lineMult = 1.15f)
            y += 3f
            row("Nama", sub.applicantName)
            row("NIK", sub.nik)
            row("TTL", ttlOrDash(sub))
            row("Pekerjaan", sub.field("pekerjaan"))
            row("Alamat", sub.field("pelapor_alamat").ifBlank { almAddr })
            row("", AppConstants.ADDRESS_SUFFIX_SHORT)

            y += 5f
            y = drawWrapped(canvas, "Hubungan pelapor dengan yang mati : ${sub.field("hubungan_pelapor").ifBlank { "-" }}", pBody, left + pad, y, innerW, lineMult = 1.15f)
            y += 2f
            y = drawWrapped(canvas, "Surat keterangan ini dibuat atas dasar yang sebenarnya.", pBody, left + pad, y, innerW, lineMult = 1.15f)

            val sigX = left + pad + 42f
            val sigW = (innerW - 42).coerceAtLeast(160)
            y = maxOf(y + 10f, boxBottom - 118f)
            y = drawWrapped(canvas, "Mekarsari, $letterDate", pBody, sigX, y, sigW, lineMult = 1.15f)
            if (signer.anLine.isNotBlank()) {
                val anX = if (signer.anLine.startsWith("a.n.")) sigX - anIndent else sigX
                val anW = if (signer.anLine.startsWith("a.n.")) sigW + anIndent.toInt() else sigW
                y = drawWrapped(canvas, signer.anLine, pBody, anX, y + 1f, anW, lineMult = 1.15f)
            }
            signer.roleLines.forEach { roleLine ->
                if (roleLine.isNotBlank()) {
                    y = drawWrapped(canvas, roleLine, pBody, sigX, y + 1f, sigW, lineMult = 1.15f)
                }
            }
            val nameY = maxOf(y + 22f, boxBottom - 34f)
            val afterNameY = drawWrapped(canvas, signer.name, pBold, sigX, nameY, sigW, lineMult = 1.1f)
            drawWrapped(canvas, "NIP. ${signer.nip}", pBody, sigX, afterNameY + 1.5f, sigW, lineMult = 1.1f)
        }
    }

    private fun ttlOrDash(sub: LetterSubmission): String =
        listOf(sub.field("tempat_lahir"), sub.field("tanggal_lahir")).filter { it.isNotBlank() }.joinToString(", ").ifBlank { "-" }
}
