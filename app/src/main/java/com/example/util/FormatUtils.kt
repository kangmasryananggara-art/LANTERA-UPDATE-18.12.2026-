package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.example.data.model.AppConstants
import com.google.firebase.Timestamp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.random.Random

object FormatUtils {
    private val localeId = Locale.forLanguageTag("id-ID")
    private val wibZone = TimeZone.getTimeZone("Asia/Jakarta")

    fun formatDateLong(date: Date?): String {
        if (date == null) return "-"
        val cal = Calendar.getInstance(wibZone).apply { time = date }
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val month = AppConstants.MONTHS_ID.getOrElse(cal.get(Calendar.MONTH)) { "" }
        val year = cal.get(Calendar.YEAR)
        return "$day $month $year"
    }

    fun formatDateLong(timestamp: Timestamp?): String = formatDateLong(timestamp?.toDate())

    fun formatDateTime(millis: Long): String {
        if (millis <= 0L) return "-"
        val sdf = SimpleDateFormat("dd MMM yyyy, HH:mm", localeId).apply { timeZone = wibZone }
        return "${sdf.format(Date(millis))} WIB"
    }

    fun formatDateTime(timestamp: Timestamp?): String =
        formatDateTime(timestamp?.toDate()?.time ?: System.currentTimeMillis())

    fun formatShortDate(timestamp: Timestamp?): String {
        val date = timestamp?.toDate() ?: return "-"
        val sdf = SimpleDateFormat("dd MMM yyyy", localeId).apply { timeZone = wibZone }
        return sdf.format(date)
    }

    fun generateTrackingCode(serviceCode: String): String {
        val cal = Calendar.getInstance(wibZone)
        val ym = SimpleDateFormat("yyMM", Locale.US).apply { timeZone = wibZone }.format(cal.time)
        val digits = Random.nextInt(1000, 9999)
        val clean = serviceCode.replace(".", "")
        return "LNT-$clean-$ym-$digits"
    }

    fun formatBlankLetterNumber(
        serviceCode: String,
        referenceDate: Date? = null,
        compact: Boolean = false,
    ): String {
        val def = AppConstants.serviceByCode(serviceCode)
        val cal = Calendar.getInstance(wibZone).apply { time = referenceDate ?: Date() }
        val year = cal.get(Calendar.YEAR)
        val gap = if (compact) "        " else "            "
        return "${def.letterPrefix}/$gap/Kel.Mks/$year"
    }

    fun isOfficeCurrentlyOpen(): Pair<Boolean, String> {
        val cal = Calendar.getInstance(wibZone)
        val dow = cal.get(Calendar.DAY_OF_WEEK)
        val minutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        return when (dow) {
            Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY, Calendar.THURSDAY -> {
                val open = minutes in (7 * 60 + 30)..(15 * 60 + 30)
                if (open) true to "Buka • Tutup 15.30 WIB" else false to "Tutup • Buka 07.30 WIB"
            }
            Calendar.FRIDAY -> {
                val open = minutes in (7 * 60 + 30)..(16 * 60)
                if (open) true to "Buka • Tutup 16.00 WIB" else false to "Tutup • Buka Senin 07.30 WIB"
            }
            else -> false to "Tutup • Buka Senin 07.30 WIB"
        }
    }

    fun formatRupiah(rawDigits: String): String {
        val num = rawDigits.filter { it.isDigit() }.toLongOrNull() ?: return rawDigits
        val nf = NumberFormat.getNumberInstance(localeId)
        return "${nf.format(num)},-"
    }

    fun terbilangRupiah(rawDigits: String): String {
        val num = rawDigits.filter { it.isDigit() }.toLongOrNull() ?: return ""
        if (num <= 0L) return "Nol Rupiah"
        if (num > 999_999_999_999L) return ""
        val words = convertTerbilang(num).trim().replace(Regex("\\s+"), " ")
        return words.replaceFirstChar { it.uppercase(localeId) } + " Rupiah"
    }

    private val satuan = arrayOf(
        "", "satu", "dua", "tiga", "empat", "lima",
        "enam", "tujuh", "delapan", "sembilan", "sepuluh", "sebelas",
    )

    private fun convertTerbilang(n: Long): String = when {
        n < 12 -> satuan[n.toInt()]
        n < 20 -> "${convertTerbilang(n - 10)} belas"
        n < 100 -> "${convertTerbilang(n / 10)} puluh ${convertTerbilang(n % 10)}"
        n < 200 -> "seratus ${convertTerbilang(n - 100)}"
        n < 1000 -> "${convertTerbilang(n / 100)} ratus ${convertTerbilang(n % 100)}"
        n < 2000 -> "seribu ${convertTerbilang(n - 1000)}"
        n < 1_000_000 -> "${convertTerbilang(n / 1000)} ribu ${convertTerbilang(n % 1000)}"
        n < 1_000_000_000 -> "${convertTerbilang(n / 1_000_000)} juta ${convertTerbilang(n % 1_000_000)}"
        else -> "${convertTerbilang(n / 1_000_000_000)} miliar ${convertTerbilang(n % 1_000_000_000)}"
    }

    fun normalizeIndonesianPhoneForWa(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        return when {
            digits.startsWith("62") -> digits
            digits.startsWith("0") -> "62${digits.drop(1)}"
            else -> "62$digits"
        }
    }

    fun openWhatsApp(context: Context, phoneNumber: String, message: String = "") {
        val normalized = normalizeIndonesianPhoneForWa(phoneNumber)
        val encoded = Uri.encode(message)
        val uri = Uri.parse("https://wa.me/$normalized" + if (encoded.isNotEmpty()) "?text=$encoded" else "")
        try {
            val intent = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(context, "Tidak dapat membuka WhatsApp.", Toast.LENGTH_SHORT).show()
        }
    }

    fun openDialer(context: Context, phoneNumber: String) {
        val clean = phoneNumber.filter { it.isDigit() || it == '+' }
        try {
            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(context, "Tidak dapat membuka aplikasi telepon.", Toast.LENGTH_SHORT).show()
        }
    }

    fun openEmail(context: Context, email: String, subject: String = "") {
        try {
            val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$email")).apply {
                if (subject.isNotBlank()) putExtra(Intent.EXTRA_SUBJECT, subject)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(context, "Tidak ada aplikasi email terpasang.", Toast.LENGTH_SHORT).show()
        }
    }
}
