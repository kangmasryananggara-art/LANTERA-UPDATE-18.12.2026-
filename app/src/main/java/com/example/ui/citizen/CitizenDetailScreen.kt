package com.example.ui.citizen

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AppConstants
import com.example.data.model.LetterSubmission
import com.example.data.model.SubmissionAttachment
import com.example.data.model.SubmissionStatus
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.ImageZoomDialog
import com.example.ui.components.RealTimeStatusHistoryCard
import com.example.ui.components.StatusBadge
import com.example.ui.components.VerificationProgressCard
import com.example.ui.theme.LanteraTheme
import com.example.util.FormatUtils
import com.example.util.ImageUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CitizenDetailScreen(
    submission: LetterSubmission,
    onLoadAttachments: suspend (String) -> Result<List<SubmissionAttachment>>,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val ext = LanteraTheme.extended
    BackHandler(onBack = onBack)

    var attachments by remember(submission.id) { mutableStateOf<List<SubmissionAttachment>>(emptyList()) }
    var loadingAtt by remember(submission.id) { mutableStateOf(true) }
    var attError by remember(submission.id) { mutableStateOf<String?>(null) }
    var zoomItem by remember { mutableStateOf<Pair<String, Bitmap>?>(null) }

    LaunchedEffect(submission.id) {
        loadingAtt = true
        attError = null
        onLoadAttachments(submission.id)
            .onSuccess { attachments = it }
            .onFailure { err ->
                attError = err.localizedMessage?.takeIf { it.isNotBlank() } ?: "Gagal memuat lampiran foto."
            }
        loadingAtt = false
    }

    val status = submission.statusEnum()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(submission.trackingCode, style = MaterialTheme.typography.titleMedium)
                        Text("${submission.serviceCode} • Detail Pengajuan", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Kembali")
                    }
                },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Status summary banner
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatusBadge(status, short = false)
                        Text(submission.serviceName, style = MaterialTheme.typography.titleLarge)
                        Text(status.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (submission.letterNumber.isNotBlank()) {
                            Surface(color = ext.approvedContainer, shape = RoundedCornerShape(10.dp)) {
                                Text(
                                    "Nomor Surat: ${submission.letterNumber}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = ext.approved,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                )
                            }
                        }
                        if (submission.adminNote.isNotBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                                    Icon(Icons.Outlined.Info, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            if (submission.status == SubmissionStatus.DITOLAK.name && !submission.rwVerified) {
                                                "Catatan Pemeriksa"
                                            } else {
                                                "Catatan Admin Kelurahan"
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                        Text(submission.adminNote, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                }

                VerificationProgressCard(submission = submission)

                RealTimeStatusHistoryCard(submission = submission)

                // Submitted data
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Data Permohonan", style = MaterialTheme.typography.titleMedium)
                        DetailPair("Nama Pemohon", submission.applicantName)
                        if (submission.nik.isNotBlank()) DetailPair("NIK", submission.nik)
                        DetailPair("No. WhatsApp", submission.applicantWhatsapp)
                        submission.field("alamat_ktp").takeIf { it.isNotBlank() }?.let { ktpAddr ->
                            DetailPair("Alamat KTP", ktpAddr)
                        }
                        val domicileAddressLabel = if (submission.serviceCode == "F.13" && AppConstants.isDomicileCompany(submission.domicileSubtype)) {
                            "Alamat Domisili Perusahaan"
                        } else {
                            "Alamat Domisili"
                        }
                        DetailPair(
                            domicileAddressLabel,
                            AppConstants.formatFullAddress(submission.field("alamat_detail"), submission.rt, submission.rw, submission.lingkungan),
                        )
                        if (submission.domicileSubtype.isNotBlank()) DetailPair("Jenis Domisili", submission.domicileSubtype)
                        if (submission.purpose.isNotBlank()) DetailPair("Keperluan", submission.purpose)
                        val visibleFormEntries = submission.formData.entries
                            .filter { it.key !in AppConstants.INTERNAL_FORM_KEYS && it.key != "alamat_ktp" && it.value.isNotBlank() }
                        if (visibleFormEntries.isNotEmpty()) {
                            HorizontalDivider(Modifier.padding(vertical = 4.dp))
                            visibleFormEntries.forEach { (k, v) ->
                                DetailPair(AppConstants.formFieldDisplayLabel(submission.serviceCode, submission.domicileSubtype, k), v)
                            }
                        }
                    }
                }

                // Attachments
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Berkas Terlampir (${submission.attachmentSlots.size})", style = MaterialTheme.typography.titleMedium)
                        if (loadingAtt) {
                            Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(Modifier.size(28.dp))
                            }
                        } else if (!attError.isNullOrBlank()) {
                            ErrorStateCard(attError.orEmpty())
                        } else if (attachments.isEmpty()) {
                            Text("Tidak ada lampiran foto.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            attachments.forEach { att ->
                                val bmp = remember(att.base64Data) { ImageUtils.decodeBase64ToBitmap(att.base64Data) }
                                if (bmp != null) {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(att.label, style = MaterialTheme.typography.labelMedium)
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = att.label,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(168.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.92f))
                                                .clickable { zoomItem = att.label to bmp },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Button(
                    onClick = {
                        FormatUtils.openWhatsApp(
                            context,
                            AppConstants.WHATSAPP_ADMIN_NUMBER,
                            "Halo Admin Kelurahan Mekarsari, saya ${submission.applicantName} ingin menanyakan status pengajuan ${submission.serviceCode} dengan kode tracking ${submission.trackingCode}.",
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ext.whatsApp),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Chat, contentDescription = null, tint = Color.White)
                    Spacer(Modifier.width(8.dp))
                    Text("Tanya Admin via WhatsApp", color = Color.White)
                }
            }
        }
    }

    zoomItem?.let { (label, bmp) ->
        ImageZoomDialog(label, bmp) { zoomItem = null }
    }
}

@Composable
private fun DetailPair(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
    }
}
