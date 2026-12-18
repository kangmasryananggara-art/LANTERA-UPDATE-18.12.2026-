package com.example.ui.admin

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PersonAddAlt1
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SupervisorAccount
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.AppConstants
import com.example.data.model.AppRole
import com.example.data.model.LetterSubmission
import com.example.data.model.OfficeSettings
import com.example.data.model.OfficialSigner
import com.example.data.model.SubmissionAttachment
import com.example.data.model.SubmissionStatus
import com.example.ui.components.AddressCascadeSection
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.ImageZoomDialog
import com.example.ui.components.LanteraDatePickerField
import com.example.ui.components.RealTimeStatusHistoryCard
import com.example.ui.components.StatusBadge
import com.example.ui.components.TtlSplitField
import com.example.ui.components.VerificationProgressCard
import com.example.ui.theme.LanteraTheme
import com.example.util.ExcelExporter
import com.example.util.FormatUtils
import com.example.util.ImageUtils
import com.example.util.LetterPdfGenerator
import kotlinx.coroutines.launch
import java.io.File
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AdminSubmissionDetailScreen(
    submission: LetterSubmission,
    officeSettings: OfficeSettings,
    isBusy: Boolean,
    viewerRole: AppRole = AppRole.ADMIN,
    onLoadAttachments: suspend (String) -> Result<List<SubmissionAttachment>>,
    onUpdateSubmission: (
        newStatus: SubmissionStatus,
        adminNote: String,
        letterNumber: String,
        applicantName: String,
        whatsapp: String,
        nik: String,
        lingkungan: String,
        rw: String,
        rt: String,
        purpose: String,
        formData: Map<String, String>,
    ) -> Unit,
    onBypassVerification: (reason: String, onDone: () -> Unit) -> Unit,
    onRecordPrint: (String) -> Unit,
    onSaveToCitizens: (LetterSubmission) -> Unit,
    onDeleteSubmission: (String) -> Unit,
    onToast: (String) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ext = LanteraTheme.extended
    val isFrontOffice = viewerRole == AppRole.FRONT_OFFICE
    val isSupervisor = viewerRole == AppRole.SUPERVISOR
    val isAdmin = viewerRole == AppRole.ADMIN
    val isFoCreated = submission.createdByFrontOffice()
    val isTerminal = submission.status == SubmissionStatus.SELESAI.name || submission.status == SubmissionStatus.DITOLAK.name
    val readOnlyForFrontOffice = (isFrontOffice && (submission.lockedForAdmin() || isFoCreated || isTerminal)) ||
        (isSupervisor && isTerminal)
    BackHandler(onBack = onBack)

    var selectedStatus by remember(submission.id, submission.status) { mutableStateOf(submission.statusEnum()) }
    var letterNumber by remember(submission.id, submission.letterNumber) { mutableStateOf(submission.letterNumber) }
    var adminNote by remember(submission.id, submission.adminNote) { mutableStateOf(submission.adminNote) }
    var selectedSignerId by remember(
        submission.id,
        submission.formData[AppConstants.FORM_KEY_SIGNER_ID],
        officeSettings.signerNip,
    ) {
        mutableStateOf(
            AppConstants.resolveSigner(
                submission.field(AppConstants.FORM_KEY_SIGNER_ID),
                officeSettings,
            ).id
        )
    }
    val selectedSigner = remember(selectedSignerId) {
        AppConstants.signerByIdOrNull(selectedSignerId) ?: AppConstants.SIGNERS.first()
    }
    val requestDate = remember(submission.createdAt) { submission.createdAt?.toDate() ?: Date() }
    val requestDateText = remember(requestDate) { FormatUtils.formatDateLong(requestDate) }
    val blankNumberSample = remember(submission.serviceCode, requestDate) {
        FormatUtils.formatBlankLetterNumber(submission.serviceCode, requestDate, compact = true)
    }

    var editingData by remember { mutableStateOf(false) }
    var editName by remember(submission.id, submission.applicantName) { mutableStateOf(submission.applicantName) }
    var editWa by remember(submission.id, submission.applicantWhatsapp) { mutableStateOf(submission.applicantWhatsapp) }
    var editNik by remember(submission.id, submission.nik) { mutableStateOf(submission.nik) }
    var editLingkungan by remember(submission.id, submission.lingkungan) { mutableStateOf(submission.lingkungan) }
    var editRw by remember(submission.id, submission.rw) { mutableStateOf(submission.rw) }
    var editRt by remember(submission.id, submission.rt) { mutableStateOf(submission.rt) }
    var editAddressDetail by remember(submission.id, submission.formData) { mutableStateOf(submission.field("alamat_detail")) }
    var editPurpose by remember(submission.id, submission.purpose) { mutableStateOf(submission.purpose) }
    val editFormFields = remember(submission.id, submission.formData) {
        mutableStateMapOf<String, String>().apply { putAll(submission.formData) }
    }

    var attachments by remember(submission.id) { mutableStateOf<List<SubmissionAttachment>>(emptyList()) }
    var loadingAtt by remember(submission.id) { mutableStateOf(true) }
    var attError by remember(submission.id) { mutableStateOf<String?>(null) }
    var zoomImage by remember { mutableStateOf<Pair<String, Bitmap>?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showBypassDialog by remember(submission.id) { mutableStateOf(false) }
    var bypassReason by remember(submission.id) { mutableStateOf("") }
    var bypassConfirmed by remember(submission.id) { mutableStateOf(false) }

    var generatingPdf by remember { mutableStateOf(false) }
    var previewPdfFile by remember { mutableStateOf<File?>(null) }
    var previewPdfBitmap by remember { mutableStateOf<Bitmap?>(null) }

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

    val canPrint = submission.status == SubmissionStatus.DISETUJUI.name || submission.status == SubmissionStatus.SELESAI.name

    fun buildAndOpenPdfPreview(autoPrint: Boolean = false) {
        scope.launch {
            generatingPdf = true
            val mergedForm = editFormFields.toMutableMap().apply {
                put("alamat_detail", editAddressDetail)
                put(AppConstants.FORM_KEY_SIGNER_ID, selectedSigner.id)
            }
            val effectiveSubmission = submission.copy(
                letterNumber = letterNumber.trim(),
                applicantName = editName.trim().ifBlank { submission.applicantName },
                nik = editNik.filter { it.isDigit() },
                lingkungan = editLingkungan,
                rw = editRw,
                rt = editRt,
                purpose = editPurpose.trim(),
                formData = mergedForm,
            )
            val res = LetterPdfGenerator.generatePdf(context, effectiveSubmission, officeSettings)
            res.onSuccess { file ->
                if (autoPrint) {
                    generatingPdf = false
                    LetterPdfGenerator.launchSystemPrint(context, file, submission.trackingCode, submission.serviceCode == "F.09")
                    if (canPrint) onRecordPrint(submission.id)
                } else {
                    val bmp = LetterPdfGenerator.renderFirstPageBitmap(file)
                    generatingPdf = false
                    if (bmp != null) {
                        previewPdfFile = file
                        previewPdfBitmap = bmp
                    } else {
                        ExcelExporter.shareFile(context, file, "application/pdf", "Buka / Simpan PDF Surat")
                        if (canPrint) onRecordPrint(submission.id)
                    }
                }
            }.onFailure {
                generatingPdf = false
                onToast("Gagal membuat file PDF: ${it.localizedMessage}")
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(submission.trackingCode, style = MaterialTheme.typography.titleMedium)
                        Text(
                            when {
                                isSupervisor -> "Supervisor • ${submission.serviceCode}"
                                isFrontOffice -> "Front Office • ${submission.serviceCode}"
                                else -> "Verifikasi Admin • ${submission.serviceCode}"
                            },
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
                actions = {
                    if (isAdmin) {
                        IconButton(onClick = { showDeleteConfirm = true }) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Hapus pengajuan", tint = MaterialTheme.colorScheme.error)
                        }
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
                // Header info
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            StatusBadge(submission.statusEnum(), short = false)
                            Text(FormatUtils.formatShortDate(submission.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(submission.serviceName, style = MaterialTheme.typography.titleLarge)
                        if (submission.domicileSubtype.isNotBlank()) {
                            Text("Subjenis Domisili: ${submission.domicileSubtype}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                        }
                        if (isFoCreated) {
                            Surface(
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                shape = RoundedCornerShape(999.dp),
                            ) {
                                Text(
                                    text = "Diajukan via Front Office${submission.createdByName.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty()}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                            Text("Pemohon: ${submission.applicantName}", style = MaterialTheme.typography.bodySmall)
                        } else {
                            Text("Pemohon: ${submission.applicantName} (${submission.applicantEmail})", style = MaterialTheme.typography.bodySmall)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                            OutlinedButton(
                                onClick = {
                                    val senderRole = when {
                                        isSupervisor -> "Supervisor Kelurahan Mekarsari"
                                        isFrontOffice -> "Front Office Kelurahan Mekarsari"
                                        else -> "Admin Kelurahan Mekarsari"
                                    }
                                    val msg = "Halo ${submission.applicantName}, ini $senderRole terkait pengajuan ${submission.serviceCode} (${submission.trackingCode}). Status saat ini: ${submission.statusEnum().label}. ${submission.adminNote}"
                                    FormatUtils.openWhatsApp(context, submission.applicantWhatsapp, msg)
                                },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.Chat, contentDescription = null, tint = ext.whatsApp, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("WhatsApp Warga", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (isAdmin) {
                                OutlinedButton(
                                    onClick = { onSaveToCitizens(submission) },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                ) {
                                    Icon(Icons.Outlined.PersonAddAlt1, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Simpan Warga", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }

                VerificationProgressCard(submission = submission)

                if (isAdmin && !isFoCreated && submission.lockedForAdmin()) {
                    Surface(
                        color = ext.pendingContainer.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, ext.pending.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.Top) {
                                Icon(
                                    Icons.Outlined.HourglassTop,
                                    contentDescription = null,
                                    tint = ext.pending,
                                    modifier = Modifier.size(22.dp),
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        "Tahap Verifikasi RT / RW",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        if (submission.awaitingRt()) {
                                            "Permohonan ini belum diverifikasi oleh Ketua RT ${submission.rt.ifBlank { "-" }} / RW ${submission.rw.ifBlank { "-" }}. Admin dapat menunggu atau melakukan bypass jika RT/RW sedang terkendala."
                                        } else {
                                            "Permohonan sudah diverifikasi RT dan menunggu verifikasi Ketua RW ${submission.rw.ifBlank { "-" }}. Admin dapat menunggu atau melakukan bypass jika RW sedang terkendala."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Button(
                                onClick = {
                                    bypassReason = ""
                                    bypassConfirmed = false
                                    showBypassDialog = true
                                },
                                enabled = !isBusy,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ext.pending,
                                    contentColor = Color.White,
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("admin_bypass_button"),
                            ) {
                                Icon(Icons.Outlined.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Bypass Verifikasi RT/RW")
                            }
                        }
                    }
                }

                // PDF Print & Reprint Card (Admin Only)
                Surface(
                    color = if (canPrint) ext.approvedContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, if (canPrint) ext.approved.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, tint = if (canPrint) ext.approved else MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    when {
                                        isSupervisor -> "Cetak Surat PDF Resmi (Supervisor)"
                                        isFrontOffice -> "Cetak Surat PDF Resmi (Front Office)"
                                        else -> "Cetak Surat PDF Resmi"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    when {
                                        canPrint && submission.printCount > 0 ->
                                            "Sudah dicetak ${submission.printCount}x • Terakhir ${FormatUtils.formatDateTime(submission.lastPrintedAt)}"
                                        canPrint ->
                                            "Surat telah disetujui dan siap dicetak sesuai template Kop Surat resmi."
                                        isFrontOffice && isFoCreated ->
                                            "Menunggu persetujuan Supervisor. Pencetakan PDF aktif setelah status menjadi Disetujui atau Selesai."
                                        else ->
                                            "Ubah status menjadi Disetujui atau Selesai untuk mengaktifkan pencetakan PDF."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    "Penandatangan: ${selectedSigner.label} — ${selectedSigner.name}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                            }
                        }
                        if (generatingPdf) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                                Text("Menyusun dokumen PDF...", style = MaterialTheme.typography.bodySmall)
                            }
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = { buildAndOpenPdfPreview(false) },
                                    enabled = canPrint,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("admin_preview_pdf_button"),
                                ) {
                                    Text("Pratinjau PDF")
                                }
                                Button(
                                    onClick = { buildAndOpenPdfPreview(true) },
                                    enabled = canPrint,
                                    colors = ButtonDefaults.buttonColors(containerColor = ext.approved),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("admin_print_pdf_button"),
                                ) {
                                    Icon(Icons.Outlined.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (submission.printCount > 0) "Cetak Ulang" else "Cetak PDF")
                                }
                            }
                        }
                    }
                }

                // Verification & Status Update Card
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            if (isFrontOffice && isFoCreated) "Status Persetujuan Supervisor" else "Verifikasi & Pembaruan Status",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        val locked = !isFoCreated && submission.lockedForAdmin()
                        val currentEnum = submission.statusEnum()
                        val lastFinalHandler = remember(submission.statusHistory) {
                            submission.parsedHistory().firstOrNull {
                                it.actorRole.equals("supervisor", ignoreCase = true) ||
                                    it.actorRole.equals("front_office", ignoreCase = true) ||
                                    it.actorRole.equals("admin", ignoreCase = true)
                            }
                        }
                        if (isFrontOffice && isFoCreated) {
                            val bannerBg = when (currentEnum) {
                                SubmissionStatus.DISETUJUI, SubmissionStatus.SELESAI -> ext.approvedContainer.copy(alpha = 0.65f)
                                SubmissionStatus.DITOLAK -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                                else -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f)
                            }
                            val bannerBorder = when (currentEnum) {
                                SubmissionStatus.DISETUJUI, SubmissionStatus.SELESAI -> ext.approved.copy(alpha = 0.4f)
                                SubmissionStatus.DITOLAK -> MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
                                else -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f)
                            }
                            val bannerFg = when (currentEnum) {
                                SubmissionStatus.DISETUJUI, SubmissionStatus.SELESAI -> ext.approved
                                SubmissionStatus.DITOLAK -> MaterialTheme.colorScheme.error
                                else -> MaterialTheme.colorScheme.onTertiaryContainer
                            }
                            val bannerText = when (currentEnum) {
                                SubmissionStatus.MENUNGGU_SUPERVISOR ->
                                    "Menunggu Persetujuan Supervisor: Permohonan ini diajukan oleh Front Office dan harus diverifikasi serta disetujui Supervisor terlebih dahulu. Front Office tidak dapat mengubah status atau menyetujui ajuan sendiri."
                                SubmissionStatus.DIPROSES ->
                                    "Sedang Diproses Supervisor: Permohonan ajuan Front Office ini sedang ditinjau oleh Supervisor. Status dan data tidak dapat diubah oleh Front Office."
                                SubmissionStatus.DISETUJUI, SubmissionStatus.SELESAI ->
                                    "Disetujui Supervisor: Permohonan ini telah disetujui. Anda dapat mempratinjau dan mencetak surat PDF resmi pada kartu di atas."
                                SubmissionStatus.DITOLAK ->
                                    "Ditolak Supervisor: Permohonan ajuan Front Office ini ditolak oleh Supervisor. Periksa catatan atau riwayat status untuk detailnya."
                                else ->
                                    "Mode Baca: Permohonan ajuan Front Office hanya dapat diverifikasi dan diubah statusnya oleh Supervisor."
                            }
                            Surface(
                                color = bannerBg,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, bannerBorder),
                                modifier = Modifier.fillMaxWidth().testTag("front_office_readonly_banner"),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                ) {
                                    Icon(
                                        Icons.Outlined.Info,
                                        contentDescription = null,
                                        tint = bannerFg,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = bannerText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        } else if (isSupervisor) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.3f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                ) {
                                    Icon(
                                        Icons.Outlined.SupervisorAccount,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Wewenang Supervisor: Anda berwenang memverifikasi, memproses, menyetujui, menyelesaikan, atau menolak permohonan layanan yang diajukan oleh Front Office. Setiap perubahan tercatat atas nama akun Supervisor Anda.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    )
                                }
                            }
                        } else if (isFrontOffice) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.3f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                ) {
                                    Icon(
                                        Icons.Outlined.VerifiedUser,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Penanggung Jawab Terakhir: Setiap verifikasi, perubahan status, dan pencetakan surat tercatat atas nama akun Front Office Anda.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    )
                                }
                            }
                        }
                        if (lastFinalHandler != null && lastFinalHandler.actorName.isNotBlank()) {
                            val roleText = when {
                                lastFinalHandler.actorRole.equals("supervisor", true) -> "Supervisor"
                                lastFinalHandler.actorRole.equals("front_office", true) -> "Front Office"
                                else -> "Admin"
                            }
                            Text(
                                text = "Penanggung jawab terakhir tercatat: ${lastFinalHandler.actorName} ($roleText)",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        if (locked) {
                            Text(
                                if (isFrontOffice) {
                                    "Berkas ini belum selesai diverifikasi Ketua RT/RW sehingga belum dapat diproses oleh Front Office."
                                } else {
                                    "Status lanjut terkunci hingga RT/RW memverifikasi atau Admin melakukan Bypass di atas. Anda tetap dapat mengoreksi data atau menolak berkas."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.pending,
                            )
                        }
                        Text(
                            if (isFoCreated) {
                                "Alur berurutan: Pengajuan Front Office → Verifikasi Supervisor → Diproses → Disetujui → Selesai"
                            } else {
                                "Alur berurutan: Verifikasi RT → Verifikasi RW → Front Office / Admin → Diproses → Disetujui → Selesai"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        val pipeline = if (isFoCreated) {
                            listOf(
                                SubmissionStatus.MENUNGGU_SUPERVISOR,
                                SubmissionStatus.DIPROSES,
                                SubmissionStatus.DISETUJUI,
                                SubmissionStatus.SELESAI,
                            )
                        } else {
                            listOf(
                                SubmissionStatus.MENUNGGU_RT,
                                SubmissionStatus.MENUNGGU_RW,
                                SubmissionStatus.MENUNGGU,
                                SubmissionStatus.DIPROSES,
                                SubmissionStatus.DISETUJUI,
                                SubmissionStatus.SELESAI,
                            )
                        }
                        val nextStage: Pair<SubmissionStatus, String>? = if (!locked && !readOnlyForFrontOffice) {
                            when (selectedStatus) {
                                SubmissionStatus.MENUNGGU_SUPERVISOR -> SubmissionStatus.DIPROSES to "Verifikasi & Proses Permohonan"
                                SubmissionStatus.MENUNGGU -> SubmissionStatus.DIPROSES to "Lanjut ke Tahap Diproses"
                                SubmissionStatus.DIPROSES -> SubmissionStatus.DISETUJUI to "Setujui Permohonan"
                                SubmissionStatus.DISETUJUI -> SubmissionStatus.SELESAI to "Tandai Selesai"
                                else -> null
                            }
                        } else null

                        if (nextStage != null) {
                            OutlinedButton(
                                onClick = { selectedStatus = nextStage.first },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("admin_next_stage_button"),
                            ) {
                                Text(nextStage.second, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.width(6.dp))
                                Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            pipeline.forEachIndexed { idx, st ->
                                val isPassed = when (st) {
                                    SubmissionStatus.MENUNGGU_RT -> submission.rtVerified || currentEnum.order > st.order
                                    SubmissionStatus.MENUNGGU_RW -> submission.rwVerified || currentEnum.order > st.order
                                    else -> currentEnum != SubmissionStatus.DITOLAK && currentEnum.order > st.order
                                }
                                val isRtRwStage = st == SubmissionStatus.MENUNGGU_RT || st == SubmissionStatus.MENUNGGU_RW
                                val allowed = when {
                                    readOnlyForFrontOffice -> false
                                    locked -> st == currentEnum
                                    else -> !isRtRwStage
                                }
                                FilterChip(
                                    selected = selectedStatus == st,
                                    enabled = allowed,
                                    onClick = { selectedStatus = st },
                                    leadingIcon = if (!allowed) {
                                        {
                                            Icon(
                                                if (isPassed) Icons.Outlined.CheckCircle else Icons.Outlined.Lock,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                    label = { Text("${idx + 1}. ${st.shortLabel}", maxLines = 1) },
                                    modifier = Modifier.testTag("admin_stage_chip_${st.name.lowercase()}"),
                                )
                            }
                            FilterChip(
                                selected = selectedStatus == SubmissionStatus.DITOLAK,
                                enabled = !readOnlyForFrontOffice,
                                onClick = { selectedStatus = SubmissionStatus.DITOLAK },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.errorContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onErrorContainer,
                                    selectedLeadingIconColor = MaterialTheme.colorScheme.onErrorContainer,
                                ),
                                label = { Text(SubmissionStatus.DITOLAK.shortLabel, maxLines = 1) },
                                modifier = Modifier.testTag("admin_stage_chip_ditolak"),
                            )
                        }
                        if (!readOnlyForFrontOffice) {
                            SignerSelectorField(
                                selectedSigner = selectedSigner,
                                requestDateText = requestDateText,
                                onSelectSigner = { selectedSignerId = it.id },
                            )
                            OutlinedTextField(
                                value = letterNumber,
                                onValueChange = { letterNumber = it },
                                label = { Text("Nomor Surat Resmi (Opsional)") },
                                placeholder = { Text("Kosongkan untuk penomoran agenda manual") },
                                supportingText = {
                                    Text("Biarkan kosong agar tercetak: $blankNumberSample (diisi manual).")
                                },
                                trailingIcon = if (letterNumber.isNotBlank()) {
                                    {
                                        IconButton(onClick = { letterNumber = "" }) {
                                            Icon(Icons.Outlined.Close, contentDescription = "Kosongkan nomor surat")
                                        }
                                    }
                                } else {
                                    null
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().testTag("admin_letter_number_input"),
                            )
                            OutlinedTextField(
                                value = adminNote,
                                onValueChange = { adminNote = it },
                                label = { Text(if (isSupervisor) "Catatan Supervisor" else "Catatan untuk Pemohon") },
                                placeholder = { Text("Contoh: Surat siap diambil di loket pelayanan membawa KK asli.") },
                                minLines = 2,
                                maxLines = 4,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Button(
                                onClick = {
                                    val mergedForm = editFormFields.toMutableMap().apply {
                                        put("alamat_detail", editAddressDetail)
                                        put(AppConstants.FORM_KEY_SIGNER_ID, selectedSigner.id)
                                    }
                                    onUpdateSubmission(
                                        selectedStatus,
                                        adminNote,
                                        letterNumber,
                                        editName,
                                        editWa,
                                        editNik,
                                        editLingkungan,
                                        editRw,
                                        editRt,
                                        editPurpose,
                                        mergedForm,
                                    )
                                    editingData = false
                                },
                                enabled = !isBusy,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("admin_save_status_button"),
                            ) {
                                if (isBusy) CircularProgressIndicator(Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                                else {
                                    Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Simpan Perubahan & Kirim Notifikasi")
                                }
                            }
                        } else if (submission.letterNumber.isNotBlank() || submission.adminNote.isNotBlank()) {
                            HorizontalDivider()
                            if (submission.letterNumber.isNotBlank()) {
                                AdminDetailPair("Nomor Surat Resmi", submission.letterNumber)
                            }
                            if (submission.adminNote.isNotBlank()) {
                                AdminDetailPair(
                                    if (isFoCreated) "Catatan Supervisor" else "Catatan Petugas",
                                    submission.adminNote,
                                )
                            }
                        }
                    }
                }

                // Editable Submission Data Card
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("Data Isian Pemohon", style = MaterialTheme.typography.titleMedium)
                            if (!readOnlyForFrontOffice) {
                                TextButton(
                                    onClick = { editingData = !editingData },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (editingData) "Batal Edit" else "Edit Data")
                                }
                            }
                        }
                        if (editingData && !readOnlyForFrontOffice) {
                            OutlinedTextField(value = editName, onValueChange = { editName = it }, label = { Text("Nama Pemohon") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = editWa, onValueChange = { editWa = it }, label = { Text("No. WhatsApp") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = editNik, onValueChange = { editNik = it.filter { c -> c.isDigit() }.take(16) }, label = { Text("NIK") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                            AddressCascadeSection(
                                lingkungan = editLingkungan,
                                rw = editRw,
                                rt = editRt,
                                addressDetail = editAddressDetail,
                                onLingkunganChange = { editLingkungan = it },
                                onRwChange = { editRw = it },
                                onRtChange = { editRt = it },
                                onAddressDetailChange = { editAddressDetail = it },
                            )
                            OutlinedTextField(value = editPurpose, onValueChange = { editPurpose = it }, label = { Text("Keperluan") }, minLines = 2, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                            HorizontalDivider()
                            editFormFields.keys.filter { it !in AppConstants.INTERNAL_FORM_KEYS }.sorted().forEach { key ->
                                val fieldLabel = AppConstants.formFieldDisplayLabel(submission.serviceCode, submission.domicileSubtype, key)
                                when (key) {
                                    "tanggal_lahir", "anak_tanggal_lahir" -> {
                                        LanteraDatePickerField(
                                            label = fieldLabel,
                                            value = editFormFields[key].orEmpty(),
                                            onDateSelected = { editFormFields[key] = it },
                                            dialogTitle = fieldLabel,
                                            defaultYear = if (key == "anak_tanggal_lahir") 2010 else 1995,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                    "alm_ttl" -> {
                                        TtlSplitField(
                                            placeLabel = "Tempat Lahir Alm.",
                                            dateLabel = "Tgl. Lahir Alm.",
                                            combinedValue = editFormFields[key].orEmpty(),
                                            onCombinedChange = { editFormFields[key] = it },
                                            dialogTitle = fieldLabel,
                                            defaultYear = 1960,
                                        )
                                    }
                                    else -> {
                                        val isMultiline = key == "alamat_ktp"
                                        OutlinedTextField(
                                            value = editFormFields[key].orEmpty(),
                                            onValueChange = { editFormFields[key] = it },
                                            label = { Text(fieldLabel) },
                                            singleLine = !isMultiline,
                                            minLines = if (isMultiline) 2 else 1,
                                            maxLines = if (isMultiline) 4 else 1,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                            }
                            Text(
                                "Tekan \"Simpan Perubahan\" di atas untuk menyimpan koreksi data.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        } else {
                            AdminDetailPair("Nama Pemohon", submission.applicantName)
                            AdminDetailPair("No. WhatsApp", submission.applicantWhatsapp)
                            if (submission.nik.isNotBlank()) AdminDetailPair("NIK", submission.nik)
                            submission.field("alamat_ktp").takeIf { it.isNotBlank() }?.let { ktpAddr ->
                                AdminDetailPair("Alamat KTP", ktpAddr)
                            }
                            val domicileAddressLabel = if (submission.serviceCode == "F.13" && AppConstants.isDomicileCompany(submission.domicileSubtype)) {
                                "Alamat Domisili Perusahaan"
                            } else {
                                "Alamat Domisili"
                            }
                            AdminDetailPair(domicileAddressLabel, AppConstants.formatFullAddress(submission.field("alamat_detail"), submission.rt, submission.rw, submission.lingkungan))
                            if (submission.purpose.isNotBlank()) AdminDetailPair("Keperluan", submission.purpose)
                            val visibleFormEntries = submission.formData.entries
                                .filter { it.key !in AppConstants.INTERNAL_FORM_KEYS && it.key != "alamat_ktp" && it.value.isNotBlank() }
                            if (visibleFormEntries.isNotEmpty()) {
                                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                                visibleFormEntries.forEach { (k, v) ->
                                    AdminDetailPair(AppConstants.formFieldDisplayLabel(submission.serviceCode, submission.domicileSubtype, k), v)
                                }
                            }
                        }
                    }
                }

                // Attachments gallery
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Berkas Persyaratan (${submission.attachmentSlots.size})", style = MaterialTheme.typography.titleMedium)
                        if (loadingAtt) {
                            Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(Modifier.size(28.dp)) }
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

                RealTimeStatusHistoryCard(submission = submission)
            }
        }
    }

    if (isAdmin && showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Hapus Pengajuan?") },
            text = { Text("Data pengajuan ${submission.trackingCode} dan seluruh lampiran fotonya akan dihapus permanen.") },
            confirmButton = {
                TextButton(onClick = { showDeleteConfirm = false; onDeleteSubmission(submission.id) }) {
                    Text("Hapus", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Batal") }
            },
        )
    }

    if (isAdmin && !isFoCreated && showBypassDialog) {
        val targetStage = if (submission.awaitingRt()) "Ketua RT & Ketua RW" else "Ketua RW"
        AlertDialog(
            onDismissRequest = { if (!isBusy) showBypassDialog = false },
            icon = {
                Icon(Icons.Outlined.AdminPanelSettings, contentDescription = null, tint = ext.pending, modifier = Modifier.size(30.dp))
            },
            title = { Text("Bypass Verifikasi RT/RW?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Tindakan ini akan membantu menyelesaikan tahap verifikasi $targetStage untuk ${submission.applicantName} (${submission.trackingCode}) dan dicatat permanen dalam riwayat audit.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = bypassReason,
                        onValueChange = { bypassReason = it },
                        label = { Text("Alasan Bypass *") },
                        placeholder = { Text("Contoh: Ketua RT sedang gangguan sinyal / di luar kota.") },
                        minLines = 2,
                        maxLines = 4,
                        enabled = !isBusy,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("admin_bypass_reason_input"),
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            if (bypassConfirmed) ext.pending else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = !isBusy) { bypassConfirmed = !bypassConfirmed }
                            .testTag("admin_bypass_confirm_checkbox"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 8.dp, vertical = 4.dp),
                        ) {
                            Checkbox(checked = bypassConfirmed, onCheckedChange = null, enabled = !isBusy)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Saya menyatakan telah memastikan kelayakan berkas dan bertanggung jawab atas bypass ini.",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onBypassVerification(bypassReason.trim()) {
                            showBypassDialog = false
                            bypassReason = ""
                            bypassConfirmed = false
                        }
                    },
                    enabled = !isBusy && bypassConfirmed && bypassReason.trim().length >= 3,
                    colors = ButtonDefaults.buttonColors(containerColor = ext.pending),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("admin_bypass_confirm_button"),
                ) {
                    if (isBusy) CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    else Text("Jalankan Bypass")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showBypassDialog = false },
                    enabled = !isBusy,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("Batal") }
            },
        )
    }

    zoomImage?.let { (label, bmp) ->
        ImageZoomDialog(label, bmp) { zoomImage = null }
    }

    val pdfBmp = previewPdfBitmap
    val pdfFile = previewPdfFile
    if (pdfBmp != null && pdfFile != null) {
        var pdfScale by remember(pdfBmp) { mutableFloatStateOf(1f) }
        var pdfOffset by remember(pdfBmp) { mutableStateOf(Offset.Zero) }
        Dialog(
            onDismissRequest = { previewPdfBitmap = null; previewPdfFile = null },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = true,
                dismissOnClickOutside = true,
            ),
        ) {
            BoxWithConstraints(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .systemBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 22.dp),
            ) {
                val pdfMaxHeight = if (maxHeight != Dp.Infinity) {
                    (maxHeight * 0.60f).coerceIn(240.dp, 560.dp)
                } else {
                    420.dp
                }

                Surface(
                    color = MaterialTheme.colorScheme.background,
                    shape = RoundedCornerShape(24.dp),
                    shadowElevation = 16.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 580.dp)
                        .clip(RoundedCornerShape(24.dp)),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState(), enabled = pdfScale <= 1.05f),
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                            ) {
                                IconButton(onClick = { previewPdfBitmap = null; previewPdfFile = null }) {
                                    Icon(Icons.Outlined.Close, contentDescription = "Tutup", tint = Color.White)
                                }
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        "Pratinjau PDF • ${submission.serviceCode}",
                                        color = Color.White,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        "Cubit atau ketuk 2x untuk memperbesar",
                                        color = Color.White.copy(alpha = 0.82f),
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 220.dp, max = pdfMaxHeight)
                                .clipToBounds()
                                .pointerInput(pdfBmp) {
                                    detectTransformGestures { _, pan, zoom, _ ->
                                        val next = (pdfScale * zoom).coerceIn(1f, 4f)
                                        pdfScale = next
                                        pdfOffset = if (next > 1f) pdfOffset + pan else Offset.Zero
                                    }
                                }
                                .pointerInput(pdfBmp) {
                                    detectTapGestures(
                                        onDoubleTap = {
                                            if (pdfScale > 1.2f) {
                                                pdfScale = 1f
                                                pdfOffset = Offset.Zero
                                            } else {
                                                pdfScale = 2.2f
                                            }
                                        },
                                    )
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Surface(
                                shadowElevation = 4.dp,
                                shape = RoundedCornerShape(8.dp),
                                color = Color.White,
                                modifier = Modifier
                                    .graphicsLayer(
                                        scaleX = pdfScale,
                                        scaleY = pdfScale,
                                        translationX = pdfOffset.x,
                                        translationY = pdfOffset.y,
                                    ),
                            ) {
                                Image(
                                    bitmap = pdfBmp.asImageBitmap(),
                                    contentDescription = "Pratinjau halaman surat PDF",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.White),
                                )
                            }
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        ExcelExporter.shareFile(context, pdfFile, "application/pdf", "Simpan / Bagikan PDF")
                                        if (canPrint) onRecordPrint(submission.id)
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                ) {
                                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Bagikan", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Button(
                                    onClick = {
                                        LetterPdfGenerator.launchSystemPrint(context, pdfFile, submission.trackingCode, submission.serviceCode == "F.09")
                                        if (canPrint) onRecordPrint(submission.id)
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                ) {
                                    Icon(Icons.Outlined.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Cetak PDF", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SignerSelectorField(
    selectedSigner: OfficialSigner,
    requestDateText: String,
    onSelectSigner: (OfficialSigner) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { expanded = !expanded },
            modifier = Modifier.fillMaxWidth(),
        ) {
            OutlinedTextField(
                value = "${selectedSigner.label} — ${selectedSigner.name}",
                onValueChange = {},
                readOnly = true,
                label = { Text("Pejabat Penandatangan") },
                leadingIcon = { Icon(Icons.Outlined.Badge, contentDescription = null) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable, true)
                    .testTag("admin_signer_dropdown"),
            )
            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
            ) {
                AppConstants.SIGNERS.forEach { signer ->
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(
                                    signer.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = if (signer.id == selectedSigner.id) FontWeight.Bold else FontWeight.Medium,
                                    color = if (signer.id == selectedSigner.id) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    signer.name,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    "NIP. ${signer.nip}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                        onClick = {
                            onSelectSigner(signer)
                            expanded = false
                        },
                        modifier = Modifier.testTag("signer_option_${signer.id}"),
                    )
                }
            }
        }

        // Compact preview matching the official signature layout on PDF
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                Text(
                    "Format Tanda Tangan di Surat:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                Column(Modifier.padding(start = 6.dp)) {
                    Text(
                        "Mekarsari, $requestDateText",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(start = 26.dp),
                    )
                    Text(
                        selectedSigner.anLine,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    selectedSigner.roleLines.forEach { line ->
                        Text(
                            line,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(start = 26.dp),
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        selectedSigner.name,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = FontWeight.Bold,
                            textDecoration = TextDecoration.Underline,
                        ),
                        modifier = Modifier.padding(start = 26.dp),
                    )
                    Text(
                        "NIP. ${selectedSigner.nip}",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(start = 26.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminDetailPair(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
    }
}
