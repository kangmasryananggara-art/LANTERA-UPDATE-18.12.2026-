package com.example.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.TableView
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.data.model.AppConstants
import com.example.data.model.LetterSubmission
import com.example.ui.components.LanteraDropdown
import com.example.util.ExcelExporter
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExcelExportBottomSheet(
    submissions: List<LetterSubmission>,
    onDismiss: () -> Unit,
    onToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cal = remember { Calendar.getInstance(TimeZone.getTimeZone("Asia/Jakarta")) }
    val currentYear = cal.get(Calendar.YEAR)
    val currentMonth = cal.get(Calendar.MONTH)

    val monthOptions = remember { listOf("Semua Bulan") + AppConstants.MONTHS_ID }
    val yearOptions = remember { listOf("Semua Tahun") + ((currentYear - 2)..(currentYear + 1)).map { it.toString() }.reversed() }

    var selectedMonthLabel by remember { mutableStateOf(AppConstants.MONTHS_ID[currentMonth]) }
    var selectedYearLabel by remember { mutableStateOf(currentYear.toString()) }
    var exporting by remember { mutableStateOf(false) }

    val monthIndex = if (selectedMonthLabel == "Semua Bulan") null else AppConstants.MONTHS_ID.indexOf(selectedMonthLabel).takeIf { it >= 0 }
    val yearInt = selectedYearLabel.toIntOrNull()

    val matchingCount = remember(submissions, monthIndex, yearInt) {
        val wib = TimeZone.getTimeZone("Asia/Jakarta")
        submissions.count { sub ->
            if (monthIndex == null && yearInt == null) true
            else {
                val d = sub.createdAt?.toDate() ?: return@count false
                val sc = Calendar.getInstance(wib).apply { time = d }
                (monthIndex == null || sc.get(Calendar.MONTH) == monthIndex) &&
                    (yearInt == null || sc.get(Calendar.YEAR) == yearInt)
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Ekspor Laporan Excel (.xlsx)", style = MaterialTheme.typography.titleLarge)
            Text(
                "File Excel resmi siap dibuka di Microsoft Excel, Google Sheets, atau LibreOffice untuk rekap laporan bulanan Kelurahan Mekarsari.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                LanteraDropdown("Bulan", selectedMonthLabel, monthOptions, { selectedMonthLabel = it }, modifier = Modifier.weight(1.2f))
                LanteraDropdown("Tahun", selectedYearLabel, yearOptions, { selectedYearLabel = it }, modifier = Modifier.weight(1f))
            }
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    "Jumlah data pada periode terpilih: $matchingCount pengajuan",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(12.dp),
                )
            }
            Button(
                onClick = {
                    scope.launch {
                        exporting = true
                        val res = ExcelExporter.exportMonthlyXlsx(context, submissions, monthIndex, yearInt)
                        exporting = false
                        res.onSuccess { file ->
                            onDismiss()
                            ExcelExporter.shareFile(
                                context,
                                file,
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                "Simpan / Bagikan Laporan Excel",
                            )
                            onToast("Laporan Excel (${file.name}) berhasil dibuat.")
                        }.onFailure { err ->
                            onToast("Gagal mengekspor Excel: ${err.localizedMessage}")
                        }
                    }
                },
                enabled = !exporting && matchingCount > 0,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                if (exporting) {
                    CircularProgressIndicator(Modifier.size(20.dp), color = MaterialTheme.colorScheme.onSecondary, strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("Membuat file Excel...")
                } else {
                    Icon(Icons.Outlined.TableView, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Unduh / Bagikan File Excel")
                }
            }
        }
    }
}
