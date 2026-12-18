package com.example.ui.official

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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AppConstants
import com.example.data.model.AppRole
import com.example.data.model.LetterSubmission
import com.example.data.model.StaffRole
import com.example.data.model.SubmissionAttachment
import com.example.data.model.SubmissionStatus
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.ImageZoomDialog
import com.example.ui.components.RealTimeStatusHistoryCard
import com.example.ui.components.StatusBadge
import com.example.ui.components.VerificationProgressCard
import com.example.ui.components.VerificationStatementDialog
import com.example.ui.theme.LanteraTheme
import com.example.util.FormatUtils
import com.example.util.ImageUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OfficialSubmissionDetailScreen(
    staffRole: StaffRole,
    submission: LetterSubmission,
    isBusy: Boolean,
    onLoadAttachments: suspend (String) -> Result<List<SubmissionAttachment>>,
    onVerify: (approve: Boolean, note: String, statementAccepted: Boolean, onDone: () -> Unit) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val ext = LanteraTheme.extended
    val role = staffRole.roleEnum()
    val isRt = role == AppRole.RT
    BackHandler(onBack = onBack)

    val canAct = submission.isPendingFor(role)
    val alreadyVerified = submission.isVerifiedBy(role)
    val nextStageLabel = if (isRt) "Ketua RW" else "Admin Kelurahan"

    var checkedFiles by remember(submission.id) { mutableStateOf(false) }
    var note by remember(submission.id) { mutableStateOf("") }
    var showStatementDialog by remember { mutableStateOf(false) }
    var showRejectDialog by remember { mutableStateOf(false) }
    var rejectReason by remember { mutableStateOf("") }

    var attachments by remember(submission.id) { mutableStateOf<List<SubmissionAttachment>>(emptyList()) }
    var loadingAtt by remember(submission.id) { mutableStateOf(true) }
    var attError by remember(submission.id) { mutableStateOf<String?>(null) }
    var zoomImage by remember { mutableStateOf<Pair<String, Bitmap>?>(null) }

    LaunchedEffect(submission.id) {
        loadingAtt = true
        attError = null
        onLoadAttachments(submission.id)
            .onSuccess { attachments = it }
            .onFailure { err ->
                attError = err.localizedMessage?.takeIf { it.isNotBlank() } ?: "Gagal memuat lampiran berkas."
            }
        loadingAtt = false
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(submission.trackingCode, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Verifikasi ${role.label} • ${submission.serviceCode}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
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
                    .widthIn(max = 720.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Header card
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            StatusBadge(submission.statusEnum(), short = false)
                            Text(
                                FormatUtils.formatShortDate(submission.createdAt),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(submission.serviceName, style = MaterialTheme.typography.titleLarge)
                        if (submission.domicileSubtype.isNotBlank()) {
                            Text(
                                "Subjenis Domisili: ${submission.domicileSubtype}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }
                        Text(
                            "Pemohon: ${submission.applicantName} • RT ${submission.rt}/RW ${submission.rw}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedButton(
                            onClick = {
                                val msg = "Halo ${submission.applicantName}, saya ${staffRole.name} (${staffRole.jabatan}) terkait pengajuan ${submission.serviceCode} (${submission.trackingCode})."
                                FormatUtils.openWhatsApp(context, submission.applicantWhatsapp, msg)
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.Chat, contentDescription = null, tint = ext.whatsApp, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Hubungi Pemohon via WhatsApp")
                        }
                    }
                }

                // Multi-stage verification progress
                VerificationProgressCard(submission = submission)

                // Read-only applicant data
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Data Isian Pemohon (Hanya Baca)", style = MaterialTheme.typography.titleMedium)
                        OfficialDetailPair("Nama Pemohon", submission.applicantName)
                        if (submission.nik.isNotBlank()) OfficialDetailPair("NIK", submission.nik)
                        OfficialDetailPair("No. WhatsApp", submission.applicantWhatsapp)
                        submission.field("alamat_ktp").takeIf { it.isNotBlank() }?.let { ktpAddr ->
                            OfficialDetailPair("Alamat KTP", ktpAddr)
                        }
                        val domicileAddressLabel = if (submission.serviceCode == "F.13" && AppConstants.isDomicileCompany(submission.domicileSubtype)) {
                            "Alamat Domisili Perusahaan"
                        } else {
                            "Alamat Domisili"
                        }
                        OfficialDetailPair(
                            domicileAddressLabel,
                            AppConstants.formatFullAddress(submission.field("alamat_detail"), submission.rt, submission.rw, submission.lingkungan),
                        )
                        if (submission.purpose.isNotBlank()) OfficialDetailPair("Keperluan", submission.purpose)
                        val visibleFormEntries = submission.formData.entries
                            .filter { it.key !in AppConstants.INTERNAL_FORM_KEYS && it.key != "alamat_ktp" && it.value.isNotBlank() }
                        if (visibleFormEntries.isNotEmpty()) {
                            HorizontalDivider(Modifier.padding(vertical = 4.dp))
                            visibleFormEntries.forEach { (k, v) ->
                                OfficialDetailPair(AppConstants.formFieldDisplayLabel(submission.serviceCode, submission.domicileSubtype, k), v)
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
                        Text("Berkas Persyaratan (${submission.attachmentSlots.size})", style = MaterialTheme.typography.titleMedium)
                        if (loadingAtt) {
                            Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(Modifier.size(28.dp))
                            }
                        } else if (!attError.isNullOrBlank()) {
                            ErrorStateCard(attError.orEmpty())
                        } else if (attachments.isEmpty()) {
                            Text("Tidak ada berkas foto.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            attachments.forEach { att ->
                                val bmp = remember(att.base64Data) { ImageUtils.decodeBase64ToBitmap(att.base64Data) }
                                if (bmp != null) {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("${att.label} (ketuk untuk memperbesar)", style = MaterialTheme.typography.labelMedium)
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = att.label,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(176.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.92f))
                                                .clickable { zoomImage = att.label to bmp },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Action card (verify or reject) — strictly placed after reviewing data & files
                if (canAct) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Outlined.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text("Tindakan Verifikasi ${role.label}", style = MaterialTheme.typography.titleMedium)
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (checkedFiles) ext.approved else MaterialTheme.colorScheme.outlineVariant,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(
                                        enabled = !isBusy,
                                        role = Role.Checkbox,
                                        onClick = { checkedFiles = !checkedFiles },
                                    )
                                    .testTag("official_review_checkbox"),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 52.dp)
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                ) {
                                    Checkbox(checked = checkedFiles, onCheckedChange = null, enabled = !isBusy)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        "Saya telah memeriksa kesesuaian data pemohon dan foto berkas persyaratan di atas.",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = note,
                                onValueChange = { note = it },
                                label = { Text("Catatan Verifikasi (Opsional)") },
                                placeholder = { Text("Contoh: Pemohon benar warga tetap di wilayah kami.") },
                                minLines = 2,
                                maxLines = 4,
                                enabled = !isBusy,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Button(
                                onClick = { showStatementDialog = true },
                                enabled = checkedFiles && !isBusy,
                                colors = ButtonDefaults.buttonColors(containerColor = ext.approved),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("official_verify_button"),
                            ) {
                                Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Verifikasi & Teruskan ke $nextStageLabel")
                            }
                            OutlinedButton(
                                onClick = { showRejectDialog = true },
                                enabled = !isBusy,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("official_reject_button"),
                            ) {
                                Icon(Icons.Outlined.Cancel, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Tolak / Perlu Perbaikan")
                            }
                        }
                    }
                } else {
                    Surface(
                        color = if (alreadyVerified) ext.approvedContainer.copy(alpha = 0.5f) else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(14.dp),
                        ) {
                            Icon(
                                if (alreadyVerified) Icons.Outlined.CheckCircle else Icons.Outlined.Cancel,
                                contentDescription = null,
                                tint = if (alreadyVerified) ext.approved else MaterialTheme.colorScheme.error,
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = if (alreadyVerified) {
                                    "Berkas ini sudah selesai diverifikasi pada tahap ${role.label} dan diteruskan ke tahap berikutnya."
                                } else {
                                    "Permohonan ini telah ditolak dan tidak dapat diubah lagi."
                                },
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }

                RealTimeStatusHistoryCard(submission = submission)
            }
        }
    }

    if (showStatementDialog) {
        VerificationStatementDialog(
            role = role,
            submission = submission,
            isBusy = isBusy,
            onConfirm = {
                onVerify(true, note, true) {
                    showStatementDialog = false
                }
            },
            onDismiss = { showStatementDialog = false },
        )
    }

    if (showRejectDialog) {
        AlertDialog(
            onDismissRequest = { if (!isBusy) showRejectDialog = false },
            title = { Text("Tolak Permohonan?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Tuliskan alasan penolakan atau perbaikan yang diperlukan agar pemohon dapat segera melengkapi.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = rejectReason,
                        onValueChange = { rejectReason = it },
                        label = { Text("Alasan Penolakan *") },
                        placeholder = { Text("Contoh: Foto KK buram, mohon unggah ulang.") },
                        minLines = 3,
                        enabled = !isBusy,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("official_reject_reason_input"),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onVerify(false, rejectReason.trim(), false) {
                            showRejectDialog = false
                            rejectReason = ""
                        }
                    },
                    enabled = !isBusy && rejectReason.trim().length >= 3,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    } else {
                        Text("Tolak Permohonan")
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showRejectDialog = false },
                    enabled = !isBusy,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Batal")
                }
            },
        )
    }

    zoomImage?.let { (label, bmp) ->
        ImageZoomDialog(label, bmp) { zoomImage = null }
    }
}

@Composable
private fun OfficialDetailPair(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
    }
}
