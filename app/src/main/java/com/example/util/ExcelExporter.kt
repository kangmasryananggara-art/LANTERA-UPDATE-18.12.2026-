package com.example.util

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.data.model.AppConstants
import com.example.data.model.LetterSubmission
import com.example.data.model.OfficialRecord
import com.example.data.model.StaffRole
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object ExcelExporter {

    private fun escapeXml(raw: String): String = raw
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")
        .filter { ch -> ch == '\t' || ch == '\n' || ch == '\r' || ch.code >= 0x20 }

    private fun colLetter(index: Int): String {
        var n = index + 1
        val sb = StringBuilder()
        while (n > 0) {
            val rem = (n - 1) % 26
            sb.insert(0, ('A'.code + rem).toChar())
            n = (n - 1) / 26
        }
        return sb.toString()
    }

    suspend fun exportMonthlyXlsx(
        context: Context,
        submissions: List<LetterSubmission>,
        monthIndex: Int?, // 0..11 or null for all
        year: Int?,
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val wib = TimeZone.getTimeZone("Asia/Jakarta")
            val filtered = submissions.filter { sub ->
                if (monthIndex == null && year == null) true
                else {
                    val date = sub.createdAt?.toDate() ?: return@filter false
                    val cal = Calendar.getInstance(wib).apply { time = date }
                    val mOk = monthIndex == null || cal.get(Calendar.MONTH) == monthIndex
                    val yOk = year == null || cal.get(Calendar.YEAR) == year
                    mOk && yOk
                }
            }
            val monthName = monthIndex?.let { AppConstants.MONTHS_ID.getOrNull(it) }
            val periodLabel = when {
                monthName != null && year != null -> "${monthName}_$year"
                monthName != null -> monthName
                year != null -> "Tahun_$year"
                else -> "Semua_Periode"
            }
            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val file = File(dir, "Laporan_Lantera_Mekarsari_${periodLabel}.xlsx")

            val headers = listOf(
                "No",
                "Kode Tracking",
                "Nomor Surat",
                "Tanggal Pengajuan",
                "Kode Layanan",
                "Jenis Layanan",
                "Subjenis Domisili",
                "Nama Pemohon",
                "NIK",
                "No. WhatsApp",
                "Email",
                "Lingkungan",
                "RT",
                "RW",
                "Keperluan",
                "Status",
                "Jumlah Cetak",
                "Catatan Admin",
            )

            val sheetXml = buildString {
                append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
                append("<cols>")
                val widths = intArrayOf(6, 20, 26, 22, 12, 34, 16, 26, 20, 18, 26, 18, 7, 7, 32, 20, 13, 30)
                widths.forEachIndexed { idx, w ->
                    append("""<col min="${idx + 1}" max="${idx + 1}" width="$w" customWidth="1"/>""")
                }
                append("</cols><sheetData>")

                // Title row
                append("""<row r="1"><c r="A1" t="inlineStr" s="1"><is><t>LAPORAN LAYANAN ADMINISTRASI - KELURAHAN MEKARSARI (${escapeXml(periodLabel.replace('_', ' '))})</t></is></c></row>""")
                append("""<row r="2"><c r="A2" t="inlineStr"><is><t>Total Pengajuan: ${filtered.size} | Total Cetak PDF: ${filtered.sumOf { it.printCount }}</t></is></c></row>""")

                // Header row (r=4)
                append("""<row r="4">""")
                headers.forEachIndexed { cIdx, title ->
                    val ref = "${colLetter(cIdx)}4"
                    append("""<c r="$ref" t="inlineStr" s="2"><is><t>${escapeXml(title)}</t></is></c>""")
                }
                append("</row>")

                // Data rows
                filtered.forEachIndexed { rIdx, sub ->
                    val rowNum = rIdx + 5
                    val cells = listOf(
                        (rIdx + 1).toString(),
                        sub.trackingCode,
                        sub.letterNumber.ifBlank { "-" },
                        FormatUtils.formatDateTime(sub.createdAt),
                        sub.serviceCode,
                        sub.serviceName,
                        sub.domicileSubtype.ifBlank { "-" },
                        sub.applicantName,
                        sub.nik.ifBlank { "-" },
                        sub.applicantWhatsapp,
                        sub.applicantEmail,
                        sub.lingkungan.ifBlank { "-" },
                        sub.rt.ifBlank { "-" },
                        sub.rw.ifBlank { "-" },
                        sub.purpose.ifBlank { "-" },
                        sub.statusEnum().label,
                        sub.printCount.toString(),
                        sub.adminNote.ifBlank { "-" },
                    )
                    append("""<row r="$rowNum">""")
                    cells.forEachIndexed { cIdx, value ->
                        val ref = "${colLetter(cIdx)}$rowNum"
                        if (cIdx == 0 || cIdx == 16) {
                            append("""<c r="$ref" s="3"><v>$value</v></c>""")
                        } else {
                            append("""<c r="$ref" t="inlineStr" s="3"><is><t>${escapeXml(value)}</t></is></c>""")
                        }
                    }
                    append("</row>")
                }
                append("</sheetData>")
                append("""<autoFilter ref="A4:${colLetter(headers.lastIndex)}${4 + filtered.size}"/>""")
                append("</worksheet>")
            }

            writeSingleSheetXlsx(file, "Laporan Pengajuan", sheetXml)
            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun exportOfficialsLoginRecapXlsx(
        context: Context,
        officials: List<OfficialRecord>,
        staffRoles: List<StaffRole>,
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val staffByCode = staffRoles.associateBy { it.kodeWilayah.uppercase(Locale.ROOT) }
            val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.ROOT).apply {
                timeZone = TimeZone.getTimeZone("Asia/Jakarta")
            }.format(Date())
            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val file = File(dir, "Rekap_Login_RTRW_Mekarsari_${stamp}.xlsx")

            val loggedInCount = officials.count { staffByCode[it.kodeWilayah.uppercase(Locale.ROOT)]?.hasLoggedIn() == true }
            val rwTotal = officials.count { it.role.equals("rw", true) }
            val rwLogged = officials.count { it.role.equals("rw", true) && staffByCode[it.kodeWilayah.uppercase(Locale.ROOT)]?.hasLoggedIn() == true }
            val rtTotal = officials.count { it.role.equals("rt", true) }
            val rtLogged = officials.count { it.role.equals("rt", true) && staffByCode[it.kodeWilayah.uppercase(Locale.ROOT)]?.hasLoggedIn() == true }

            val headers = listOf(
                "No",
                "Kode Wilayah",
                "Peran",
                "Jabatan",
                "Nama Lengkap",
                "Lingkungan",
                "RW",
                "RT",
                "No. HP",
                "Username",
                "Status Sandi",
                "Status Login",
                "Jumlah Login",
                "Login Pertama",
                "Login Terakhir",
                "Email Terhubung",
            )
            val widths = intArrayOf(6, 15, 10, 20, 28, 18, 7, 7, 17, 16, 16, 22, 13, 21, 21, 28)

            val sheetXml = buildString {
                append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
                append("<cols>")
                widths.forEachIndexed { idx, w ->
                    append("""<col min="${idx + 1}" max="${idx + 1}" width="$w" customWidth="1"/>""")
                }
                append("</cols><sheetData>")
                append("""<row r="1"><c r="A1" t="inlineStr" s="1"><is><t>REKAP STATUS LOGIN AKUN KETUA RT &amp; RW - KELURAHAN MEKARSARI</t></is></c></row>""")
                append("""<row r="2"><c r="A2" t="inlineStr"><is><t>Sudah Login: $loggedInCount / ${officials.size} | RW: $rwLogged/$rwTotal | RT: $rtLogged/$rtTotal | Belum Login: ${officials.size - loggedInCount}</t></is></c></row>""")
                append("""<row r="4">""")
                headers.forEachIndexed { cIdx, title ->
                    val ref = "${colLetter(cIdx)}4"
                    append("""<c r="$ref" t="inlineStr" s="2"><is><t>${escapeXml(title)}</t></is></c>""")
                }
                append("</row>")

                officials.forEachIndexed { rIdx, off ->
                    val rowNum = rIdx + 5
                    val linked = staffByCode[off.kodeWilayah.uppercase(Locale.ROOT)]
                    val passwordStatus = if (off.inviteId.isNotBlank()) "Sudah Diatur" else "Belum Diatur"
                    val loginStatus = when {
                        linked?.hasLoggedIn() == true -> "Sudah Login"
                        linked != null -> "Terhubung (Belum Login)"
                        off.inviteId.isNotBlank() -> "Belum Login (Siap)"
                        else -> "Belum Login"
                    }
                    val count = linked?.loginCount ?: 0L
                    val cells = listOf(
                        (rIdx + 1).toString(),
                        off.kodeWilayah,
                        if (off.role.equals("rw", true)) "Ketua RW" else "Ketua RT",
                        off.jabatan,
                        off.name,
                        off.lingkungan.ifBlank { "-" },
                        off.rw.ifBlank { "-" },
                        off.rt.ifBlank { "-" },
                        off.phone.ifBlank { "-" },
                        off.credentialUsername.ifBlank { off.kodeWilayah },
                        passwordStatus,
                        loginStatus,
                        count.toString(),
                        if (linked?.firstLoginAt != null) FormatUtils.formatDateTime(linked.firstLoginAt) else "-",
                        if (linked?.lastLoginAt != null) FormatUtils.formatDateTime(linked.lastLoginAt) else "-",
                        linked?.email?.ifBlank { "-" } ?: "-",
                    )
                    append("""<row r="$rowNum">""")
                    cells.forEachIndexed { cIdx, value ->
                        val ref = "${colLetter(cIdx)}$rowNum"
                        if (cIdx == 0 || cIdx == 12) {
                            append("""<c r="$ref" s="3"><v>$value</v></c>""")
                        } else {
                            append("""<c r="$ref" t="inlineStr" s="3"><is><t>${escapeXml(value)}</t></is></c>""")
                        }
                    }
                    append("</row>")
                }
                append("</sheetData>")
                append("""<autoFilter ref="A4:${colLetter(headers.lastIndex)}${4 + officials.size}"/>""")
                append("</worksheet>")
            }
            writeSingleSheetXlsx(file, "Rekap Login RT RW", sheetXml)
            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun writeSingleSheetXlsx(file: File, sheetName: String, sheetXml: String) {
        val safeSheetName = escapeXml(sheetName.take(31))
        ZipOutputStream(FileOutputStream(file)).use { zip ->
            fun put(name: String, content: String) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            put(
                "[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>""",
            )
            put(
                "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>""",
            )
            put(
                "xl/workbook.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets><sheet name="$safeSheetName" sheetId="1" r:id="rId1"/></sheets>
</workbook>""",
            )
            put(
                "xl/_rels/workbook.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>""",
            )
            put(
                "xl/styles.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <fonts count="3">
    <font><sz val="11"/><name val="Calibri"/></font>
    <font><b/><sz val="13"/><color rgb="FF102A54"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
  </fonts>
  <fills count="3">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF102A54"/></patternFill></fill>
  </fills>
  <borders count="2">
    <border/>
    <border>
      <left style="thin"><color rgb="FFCBD5E1"/></left>
      <right style="thin"><color rgb="FFCBD5E1"/></right>
      <top style="thin"><color rgb="FFCBD5E1"/></top>
      <bottom style="thin"><color rgb="FFCBD5E1"/></bottom>
    </border>
  </borders>
  <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
  <cellXfs count="4">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
    <xf numFmtId="0" fontId="1" fillId="0" borderId="0"/>
    <xf numFmtId="0" fontId="2" fillId="2" borderId="1" applyFont="1" applyFill="1" applyBorder="1"/>
    <xf numFmtId="0" fontId="0" fillId="0" borderId="1" applyBorder="1"/>
  </cellXfs>
</styleSheet>""",
            )
            put("xl/worksheets/sheet1.xml", sheetXml)
        }
    }

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, file.nameWithoutExtension)
                clipData = ClipData.newRawUri(file.name, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(intent, chooserTitle).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                clipData = ClipData.newRawUri(file.name, uri)
            }
            context.startActivity(chooser)
        } catch (_: Exception) {
            Toast.makeText(context, "Tidak ada aplikasi untuk membuka atau membagikan file ini.", Toast.LENGTH_LONG).show()
        }
    }
}
