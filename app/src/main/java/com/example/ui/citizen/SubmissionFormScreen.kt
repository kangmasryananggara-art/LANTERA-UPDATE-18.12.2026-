package com.example.ui.citizen

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Base64
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.FilledTonalButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AppConstants
import com.example.data.model.AttachmentSlot
import com.example.data.model.ServiceDefinition
import com.example.data.model.UserProfile
import com.example.data.repository.PendingAttachmentUpload
import com.example.ui.components.AddressCascadeSection
import com.example.ui.components.KtpAddressSection
import com.example.ui.components.LanteraDatePickerField
import com.example.ui.components.LanteraDropdown
import com.example.ui.components.TtlSplitField
import com.example.ui.theme.LanteraTheme
import com.example.util.FormatUtils
import com.example.util.ImageUtils
import com.example.util.LetterPdfGenerator
import com.example.util.TakeNativePictureContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.util.UUID

private data class LocalAttachment(
    val slot: AttachmentSlot,
    val displayLabel: String,
    val base64: String,
    val sizeKb: Int,
    val preview: Bitmap?,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubmissionFormScreen(
    initialService: ServiceDefinition,
    initialDomicileSubtype: String,
    userProfile: UserProfile?,
    fallbackName: String,
    isBusy: Boolean,
    onBack: () -> Unit,
    onSubmit: (
        service: ServiceDefinition,
        domicileSubtype: String,
        applicantName: String,
        applicantWhatsapp: String,
        nik: String,
        lingkungan: String,
        rw: String,
        rt: String,
        purpose: String,
        formData: Map<String, String>,
        attachments: List<PendingAttachmentUpload>,
        onSuccess: (String) -> Unit,
    ) -> Unit,
    onGoToHistory: () -> Unit,
    onBackHome: () -> Unit = onBack,
    isFrontOfficeMode: Boolean = false,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    val draftSessionId = rememberSaveable { UUID.randomUUID().toString().take(12) }
    var currentServiceCode by rememberSaveable { mutableStateOf(initialService.code) }
    val currentService = AppConstants.serviceByCode(currentServiceCode)
    var domicileSubtype by rememberSaveable { mutableStateOf(initialDomicileSubtype) }
    var step by rememberSaveable { mutableIntStateOf(0) } // 0..3
    var showDiscardDialog by remember { mutableStateOf(false) }
    var hasUserEdited by rememberSaveable { mutableStateOf(false) }
    var submittedTrackingCode by rememberSaveable { mutableStateOf<String?>(null) }
    var validationError by remember { mutableStateOf<String?>(null) }
    var previewingAttachment by remember { mutableStateOf<LocalAttachment?>(null) }
    var compressingSlot by remember { mutableStateOf<String?>(null) }
    var savedSlotIdsCsv by rememberSaveable { mutableStateOf("") }

    // Core applicant fields (prefilled from userProfile, preserved across camera activity recreation)
    var profilePrefilled by rememberSaveable { mutableStateOf(userProfile != null) }
    var applicantName by rememberSaveable { mutableStateOf(userProfile?.displayName?.ifBlank { fallbackName } ?: fallbackName) }
    var applicantWhatsapp by rememberSaveable { mutableStateOf(userProfile?.phone.orEmpty()) }
    var nik by rememberSaveable { mutableStateOf(userProfile?.nik.orEmpty()) }
    var lingkungan by rememberSaveable { mutableStateOf(userProfile?.lingkungan.orEmpty()) }
    var rw by rememberSaveable { mutableStateOf(userProfile?.rw.orEmpty()) }
    var rt by rememberSaveable { mutableStateOf(userProfile?.rt.orEmpty()) }
    var addressDetail by rememberSaveable { mutableStateOf(userProfile?.addressDetail.orEmpty()) }
    var ktpDusun by rememberSaveable { mutableStateOf("") }
    var ktpRt by rememberSaveable { mutableStateOf("") }
    var ktpRw by rememberSaveable { mutableStateOf("") }
    var ktpDesa by rememberSaveable { mutableStateOf("") }
    var ktpKecamatan by rememberSaveable { mutableStateOf("") }
    var ktpKabKota by rememberSaveable { mutableStateOf("") }
    var purpose by rememberSaveable { mutableStateOf("") }
    var statementAccepted by rememberSaveable { mutableStateOf(false) }

    var savedFormFieldsJson by rememberSaveable { mutableStateOf("") }
    val formFields = remember {
        mutableStateMapOf<String, String>().apply {
            if (savedFormFieldsJson.isNotBlank()) {
                try {
                    val obj = JSONObject(savedFormFieldsJson)
                    val iter = obj.keys()
                    while (iter.hasNext()) {
                        val k = iter.next()
                        put(k, obj.optString(k, ""))
                    }
                } catch (_: Exception) {
                }
            }
            putIfAbsent("tempat_lahir", userProfile?.birthPlace.orEmpty())
            putIfAbsent("tanggal_lahir", userProfile?.birthDate.orEmpty())
            if (get("jenis_kelamin").isNullOrBlank()) put("jenis_kelamin", userProfile?.gender.orEmpty().ifBlank { "Laki-laki" })
            if (get("agama").isNullOrBlank()) put("agama", userProfile?.religion.orEmpty().ifBlank { "Islam" })
            if (get("status_perkawinan").isNullOrBlank()) put("status_perkawinan", userProfile?.maritalStatus.orEmpty().ifBlank { "Belum Kawin" })
            putIfAbsent("pekerjaan", userProfile?.occupation.orEmpty())
        }
    }
    fun persistFormFields() {
        val obj = JSONObject()
        formFields.forEach { (k, v) -> obj.put(k, v) }
        savedFormFieldsJson = obj.toString()
    }
    fun f(key: String): String = formFields[key].orEmpty()
    fun setF(key: String, value: String) {
        formFields[key] = value
        hasUserEdited = true
        persistFormFields()
    }
    fun syncKtpAddress(
        dusun: String = ktpDusun,
        rtVal: String = ktpRt,
        rwVal: String = ktpRw,
        desa: String = ktpDesa,
        kec: String = ktpKecamatan,
        kab: String = ktpKabKota,
    ) {
        setF(
            "alamat_ktp",
            AppConstants.formatKtpAddress(
                dusun = dusun,
                rt = rtVal,
                rw = rwVal,
                desaKelurahan = desa,
                kecamatan = kec,
                kabKota = kab,
            ),
        )
    }

    // One-time prefill if userProfile resolves asynchronously after first composition
    LaunchedEffect(userProfile) {
        if (!profilePrefilled && userProfile != null) {
            profilePrefilled = true
            if (applicantName.isBlank() || applicantName == fallbackName) {
                userProfile.displayName.takeIf { it.isNotBlank() }?.let { applicantName = it }
            }
            if (applicantWhatsapp.isBlank()) applicantWhatsapp = userProfile.phone
            if (nik.isBlank()) nik = userProfile.nik
            if (lingkungan.isBlank()) lingkungan = userProfile.lingkungan
            if (rw.isBlank()) rw = userProfile.rw
            if (rt.isBlank()) rt = userProfile.rt
            if (addressDetail.isBlank()) addressDetail = userProfile.addressDetail
            if (formFields["tempat_lahir"].isNullOrBlank() && userProfile.birthPlace.isNotBlank()) {
                formFields["tempat_lahir"] = userProfile.birthPlace
            }
            if (formFields["tanggal_lahir"].isNullOrBlank() && userProfile.birthDate.isNotBlank()) {
                formFields["tanggal_lahir"] = userProfile.birthDate
            }
            if (userProfile.gender.isNotBlank()) formFields["jenis_kelamin"] = userProfile.gender
            if (userProfile.religion.isNotBlank()) formFields["agama"] = userProfile.religion
            if (userProfile.maritalStatus.isNotBlank() && currentServiceCode != "F.19") {
                formFields["status_perkawinan"] = userProfile.maritalStatus
            }
            if (formFields["pekerjaan"].isNullOrBlank() && userProfile.occupation.isNotBlank() && currentServiceCode != "F.38") {
                formFields["pekerjaan"] = userProfile.occupation
            }
            persistFormFields()
        }
    }

    // Enforce service-specific defaults so hidden or untouched dropdowns never submit empty
    LaunchedEffect(currentServiceCode) {
        when (currentServiceCode) {
            "F.19" -> formFields["status_perkawinan"] = "Belum Kawin"
            "F.20" -> if (formFields["status_janda_duda"].isNullOrBlank()) formFields["status_janda_duda"] = "Janda"
            "F.22" -> if (formFields["anak_jenis_kelamin"].isNullOrBlank()) formFields["anak_jenis_kelamin"] = "Laki-laki"
            "F.38" -> formFields["pekerjaan"] = "Belum/Tidak Bekerja"
            "F.09" -> {
                if (formFields["alm_jk"].isNullOrBlank()) formFields["alm_jk"] = "Laki-laki"
                if (formFields["alm_agama"].isNullOrBlank()) formFields["alm_agama"] = "Islam"
            }
        }
        persistFormFields()
    }

    val attachments = remember { mutableStateMapOf<String, LocalAttachment>() }
    val slotErrors = remember { mutableStateMapOf<String, String>() }

    // Restore compressed attachment drafts if the OS recreated the activity during native camera capture
    LaunchedEffect(draftSessionId) {
        val ids = savedSlotIdsCsv.split(",").filter { it.isNotBlank() }
        if (ids.isNotEmpty() && attachments.isEmpty()) {
            val restored = withContext(Dispatchers.IO) {
                ids.mapNotNull { id ->
                    val slot = AttachmentSlot.fromId(id) ?: return@mapNotNull null
                    val file = draftFileFor(context, draftSessionId, id)
                    if (!file.exists() || file.length() <= 0L) return@mapNotNull null
                    val bytes = file.readBytes()
                    val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                    val bmp = ImageUtils.decodeBase64ToBitmap(b64)
                    val (resolvedLabel, _) = AppConstants.attachmentDisplay(currentService.code, slot)
                    LocalAttachment(slot, resolvedLabel, b64, (bytes.size / 1024).coerceAtLeast(1), bmp)
                }
            }
            restored.forEach { attachments[it.slot.slotId] = it }
        }
    }

    // Native camera & gallery pick state saved across activity recreation
    var activeSlotIdForPick by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingCameraUriString by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingCameraFilePath by rememberSaveable { mutableStateOf<String?>(null) }

    fun handlePickedUri(slot: AttachmentSlot, uri: Uri, tempFileToDelete: String? = null) {
        scope.launch {
            compressingSlot = slot.slotId
            slotErrors.remove(slot.slotId)
            val res = ImageUtils.compressUriToBase64(context, uri)
            ImageUtils.deleteFileQuietly(tempFileToDelete)
            res.onSuccess { (b64, bytes) ->
                val bmp = withContext(Dispatchers.IO) {
                    try {
                        val file = draftFileFor(context, draftSessionId, slot.slotId)
                        file.parentFile?.mkdirs()
                        file.writeBytes(Base64.decode(b64, Base64.NO_WRAP))
                    } catch (_: Exception) {
                    }
                    ImageUtils.decodeBase64ToBitmap(b64)
                }
                val (resolvedLabel, _) = AppConstants.attachmentDisplay(currentService.code, slot)
                compressingSlot = null
                if (bmp == null) {
                    val msg = "Foto $resolvedLabel gagal ditampilkan. Silakan ambil ulang atau pilih foto lain."
                    slotErrors[slot.slotId] = msg
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                } else {
                    val item = LocalAttachment(slot, resolvedLabel, b64, (bytes / 1024).coerceAtLeast(1), bmp)
                    attachments[slot.slotId] = item
                    savedSlotIdsCsv = attachments.keys.joinToString(",")
                    validationError = null
                    // Open preview immediately so the citizen can confirm the photo is not blurry
                    previewingAttachment = item
                }
            }.onFailure { err ->
                compressingSlot = null
                val (resolvedLabel, _) = AppConstants.attachmentDisplay(currentService.code, slot)
                val reason = err.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Gagal memproses foto $resolvedLabel. Coba ambil ulang atau pilih dari galeri."
                slotErrors[slot.slotId] = reason
                validationError = reason
                Toast.makeText(context, reason, Toast.LENGTH_LONG).show()
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        val slot = activeSlotIdForPick?.let { AttachmentSlot.fromId(it) }
        activeSlotIdForPick = null
        if (uri != null && slot != null) handlePickedUri(slot, uri)
    }

    val legacyGalleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent(),
    ) { uri ->
        val slot = activeSlotIdForPick?.let { AttachmentSlot.fromId(it) }
        activeSlotIdForPick = null
        if (uri != null && slot != null) handlePickedUri(slot, uri)
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        TakeNativePictureContract(),
    ) { success ->
        val slot = activeSlotIdForPick?.let { AttachmentSlot.fromId(it) }
        val uriStr = pendingCameraUriString
        val filePath = pendingCameraFilePath
        activeSlotIdForPick = null
        pendingCameraUriString = null
        pendingCameraFilePath = null
        if (success && slot != null && !uriStr.isNullOrBlank()) {
            handlePickedUri(slot, Uri.parse(uriStr), tempFileToDelete = filePath)
        } else {
            ImageUtils.deleteFileQuietly(filePath)
        }
    }

    fun startCamera(slot: AttachmentSlot) {
        try {
            val (uri, file) = ImageUtils.createTempCameraUri(context, slot.slotId)
            activeSlotIdForPick = slot.slotId
            pendingCameraUriString = uri.toString()
            pendingCameraFilePath = file.absolutePath
            slotErrors.remove(slot.slotId)
            takePictureLauncher.launch(uri)
        } catch (e: Exception) {
            activeSlotIdForPick = null
            pendingCameraUriString = null
            pendingCameraFilePath = null
            val msg = "Tidak dapat membuka aplikasi kamera bawaan. Silakan gunakan tombol Galeri."
            slotErrors[slot.slotId] = msg
            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
        }
    }

    fun startGallery(slot: AttachmentSlot) {
        activeSlotIdForPick = slot.slotId
        slotErrors.remove(slot.slotId)
        try {
            photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        } catch (_: Exception) {
            try {
                legacyGalleryLauncher.launch("image/*")
            } catch (_: Exception) {
                activeSlotIdForPick = null
                val msg = "Tidak dapat membuka galeri pada perangkat ini."
                slotErrors[slot.slotId] = msg
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            }
        }
    }

    val handleBackGesture: () -> Unit = {
        if (step > 0) {
            step -= 1
            validationError = null
        } else if (hasUserEdited || attachments.isNotEmpty() || purpose.isNotBlank()) {
            showDiscardDialog = true
        } else {
            clearDraftFiles(context, draftSessionId)
            onBack()
        }
    }

    BackHandler(enabled = submittedTrackingCode == null, onBack = handleBackGesture)

    val stepTitles = listOf("Pemohon", "Data Surat", "Unggah Berkas", "Kirim")
    val requiredSlots = currentService.requiredAttachments
    val optionalSlots = currentService.optionalAttachments

    fun validateCurrentStep(): String? = when (step) {
        0 -> when {
            applicantName.trim().length < 2 -> "Nama lengkap pemohon wajib diisi."
            applicantWhatsapp.filter { it.isDigit() }.length < 9 -> "Masukkan nomor WhatsApp aktif yang valid."
            currentService.supportsDomicileSwitch && domicileSubtype.isBlank() -> "Pilih jenis domisili terlebih dahulu."
            else -> null
        }
        1 -> {
            val isOrg = currentService.code == "F.13"
            when {
                !isOrg && nik.filter { it.isDigit() }.length != 16 -> "NIK harus terdiri dari 16 digit angka."
                isOrg && f("nama_instansi").isBlank() -> when {
                    AppConstants.isDomicilePt(domicileSubtype) -> "Nama PT wajib diisi."
                    AppConstants.isDomicileCv(domicileSubtype) -> "Nama CV wajib diisi."
                    else -> "Nama $domicileSubtype wajib diisi."
                }
                isOrg && domicileSubtype == "Sekolah" && f("npsn").isBlank() -> "NPSN sekolah wajib diisi."
                isOrg && f("pimpinan").isBlank() -> when {
                    AppConstants.isDomicileCompany(domicileSubtype) -> "Nama direktur wajib diisi."
                    domicileSubtype == "Sekolah" -> "Nama kepala sekolah wajib diisi."
                    else -> "Nama ketua wajib diisi."
                }
                currentService.code == "F.09" && f("alm_nama").isBlank() -> "Nama almarhum/almarhumah wajib diisi."
                currentService.code == "F.09" && f("meninggal_hari_tgl").isBlank() -> "Hari/tanggal meninggal wajib diisi."
                currentService.code == "F.09" && f("hubungan_pelapor").isBlank() -> "Hubungan pelapor dengan almarhum/ah wajib diisi."
                currentService.code == "F.22" && f("anak_nama").isBlank() -> "Nama anak/siswa wajib diisi."
                currentService.code == "F.23" && f("penghasilan_nominal").filter { it.isDigit() }.isEmpty() -> "Nominal penghasilan per bulan wajib diisi."
                currentService.code == "F.24" && f("bidang_usaha").isBlank() -> "Bidang usaha wajib diisi."
                currentService.code == "F.28" && (f("nama_usaha").isBlank() || f("bidang_usaha").isBlank()) -> "Nama usaha dan bidang usaha wajib diisi."
                currentService.code == "F.11" && (
                    ktpDusun.isBlank() || ktpRt.isBlank() || ktpRw.isBlank() ||
                        ktpDesa.isBlank() || ktpKecamatan.isBlank() || ktpKabKota.isBlank()
                    ) -> "Lengkapi seluruh kolom Alamat KTP (Dusun/Lingkungan, RT, RW, Desa/Kelurahan, Kecamatan, Kab./Kota)."
                lingkungan.isBlank() -> "Pilih Lingkungan di Kelurahan Mekarsari."
                rt.isBlank() || rw.isBlank() -> "Pilih RT dan RW sesuai Lingkungan."
                currentService.code != "F.09" && purpose.trim().length < 3 -> "Isi keperluan pembuatan surat."
                else -> null
            }
        }
        2 -> {
            val missing = requiredSlots.filter { !attachments.containsKey(it.slotId) }
            if (missing.isNotEmpty()) {
                val names = missing.joinToString(", ") { AppConstants.attachmentDisplay(currentService.code, it).first }
                "Lampirkan berkas wajib: $names."
            } else null
        }
        3 -> if (!statementAccepted) "Centang pernyataan kebenaran data sebelum mengirim." else null
        else -> null
    }

    val doneTrackingCode = submittedTrackingCode
    if (doneTrackingCode != null) {
        SubmissionSuccessView(
            trackingCode = doneTrackingCode,
            service = currentService,
            isFrontOfficeMode = isFrontOfficeMode,
            onGoToHistory = onGoToHistory,
            onBackHome = onBackHome,
        )
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("${currentService.code} • ${currentService.shortTitle}", style = MaterialTheme.typography.titleMedium, maxLines = 1)
                        Text("Langkah ${step + 1} dari 4: ${stepTitles[step]}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = handleBackGesture) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Kembali")
                    }
                },
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 8.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (step > 0) {
                        OutlinedButton(
                            onClick = { step -= 1; validationError = null },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).height(50.dp),
                        ) { Text("Sebelumnya") }
                    }
                    Button(
                        onClick = {
                            val err = validateCurrentStep()
                            if (err != null) {
                                validationError = err
                                return@Button
                            }
                            validationError = null
                            if (step < 3) {
                                step += 1
                                scope.launch { scrollState.animateScrollTo(0) }
                            } else {
                                val isDomicileService = currentService.code in setOf("F.11", "F.13", "F.28")
                                val mapCopy = formFields.toMutableMap().apply {
                                    put("alamat_detail", if (isDomicileService) addressDetail.trim() else "")
                                    if (currentService.code !in setOf("F.11", "F.28")) remove("alamat_ktp")
                                    if (currentService.code == "F.13") {
                                        when {
                                            domicileSubtype == "Sekolah" -> {
                                                remove("bidang_usaha"); remove("nomor_legalitas"); remove("sekretaris"); remove("bendahara")
                                            }
                                            AppConstants.isDomicileCompany(domicileSubtype) -> {
                                                remove("npsn"); remove("bidang_usaha"); remove("nomor_legalitas"); remove("sekretaris"); remove("bendahara")
                                            }
                                            else -> {
                                                remove("npsn"); remove("bidang_usaha"); remove("nomor_legalitas")
                                            }
                                        }
                                    }
                                    if (currentService.code == "F.19") put("status_perkawinan", "Belum Kawin")
                                    if (currentService.code == "F.38") put("pekerjaan", "Belum/Tidak Bekerja")
                                    if (currentService.code == "F.20" && get("status_janda_duda").isNullOrBlank()) put("status_janda_duda", "Janda")
                                    if (currentService.code == "F.22" && get("anak_jenis_kelamin").isNullOrBlank()) put("anak_jenis_kelamin", "Laki-laki")
                                    if (currentService.code == "F.09") {
                                        if (get("alm_jk").isNullOrBlank()) put("alm_jk", "Laki-laki")
                                        if (get("alm_agama").isNullOrBlank()) put("alm_agama", "Islam")
                                    }
                                }
                                val uploads = attachments.values.map {
                                    val (resolvedLabel, _) = AppConstants.attachmentDisplay(currentService.code, it.slot)
                                    PendingAttachmentUpload(it.slot.slotId, resolvedLabel, it.base64)
                                }
                                onSubmit(
                                    currentService,
                                    if (currentService.supportsDomicileSwitch) domicileSubtype else "",
                                    applicantName.trim(),
                                    applicantWhatsapp.trim(),
                                    if (currentService.code == "F.13") "" else nik.filter { it.isDigit() },
                                    lingkungan,
                                    rw,
                                    rt,
                                    if (currentService.code == "F.09") "Pelaporan Kematian" else purpose.trim(),
                                    mapCopy,
                                    uploads,
                                ) { code ->
                                    clearDraftFiles(context, draftSessionId)
                                    savedSlotIdsCsv = ""
                                    submittedTrackingCode = code
                                }
                            }
                        },
                        enabled = !isBusy && compressingSlot == null,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(if (step > 0) 1.5f else 1f)
                            .height(50.dp)
                            .testTag(if (step < 3) "form_next_button" else "form_submit_button"),
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                            Spacer(Modifier.width(10.dp))
                            Text("Mengirim...")
                        } else if (step < 3) {
                            Text("Lanjutkan")
                        } else {
                            Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Kirim Pengajuan Surat")
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
                    .verticalScroll(scrollState)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                LinearProgressIndicator(
                    progress = { (step + 1) / 4f },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(999.dp)),
                )

                if (isFrontOfficeMode) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth().testTag("front_office_form_banner"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Icon(
                                Icons.Outlined.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Mode Front Office: Isi data sesuai identitas pemohon. Pengajuan ini akan dikirim ke Supervisor untuk diverifikasi dan disetujui terlebih dahulu sebelum dapat dicetak.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                        }
                    }
                }

                validationError?.takeIf { it.isNotBlank() }?.let { errMsg ->
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            errMsg,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }

                when (step) {
                    0 -> StepApplicantInfo(
                        service = currentService,
                        domicileSubtype = domicileSubtype,
                        onDomicileSubtypeChange = { sub ->
                            if (sub != domicileSubtype) {
                                domicileSubtype = sub
                                hasUserEdited = true
                                listOf("npsn", "bidang_usaha", "nomor_legalitas", "sekretaris", "bendahara").forEach {
                                    formFields.remove(it)
                                }
                                persistFormFields()
                            }
                        },
                        applicantName = applicantName,
                        onApplicantNameChange = { applicantName = it; hasUserEdited = true },
                        applicantWhatsapp = applicantWhatsapp,
                        onApplicantWhatsappChange = { applicantWhatsapp = it; hasUserEdited = true },
                    )
                    1 -> StepTemplateDetails(
                        service = currentService,
                        domicileSubtype = domicileSubtype,
                        nik = nik,
                        onNikChange = { nik = it.filter { c -> c.isDigit() }.take(16); hasUserEdited = true },
                        lingkungan = lingkungan,
                        rw = rw,
                        rt = rt,
                        addressDetail = addressDetail,
                        onLingkunganChange = { lingkungan = it; hasUserEdited = true },
                        onRwChange = { rw = it; hasUserEdited = true },
                        onRtChange = { rt = it; hasUserEdited = true },
                        onAddressDetailChange = { addressDetail = it; hasUserEdited = true },
                        ktpDusun = ktpDusun,
                        ktpRt = ktpRt,
                        ktpRw = ktpRw,
                        ktpDesa = ktpDesa,
                        ktpKecamatan = ktpKecamatan,
                        ktpKabKota = ktpKabKota,
                        onKtpDusunChange = { ktpDusun = it; syncKtpAddress(dusun = it) },
                        onKtpRtChange = { ktpRt = it; syncKtpAddress(rtVal = it) },
                        onKtpRwChange = { ktpRw = it; syncKtpAddress(rwVal = it) },
                        onKtpDesaChange = { ktpDesa = it; syncKtpAddress(desa = it) },
                        onKtpKecamatanChange = { ktpKecamatan = it; syncKtpAddress(kec = it) },
                        onKtpKabKotaChange = { ktpKabKota = it; syncKtpAddress(kab = it) },
                        purpose = purpose,
                        onPurposeChange = { purpose = it; hasUserEdited = true },
                        getField = ::f,
                        setField = ::setF,
                    )
                    2 -> StepAttachments(
                        serviceCode = currentService.code,
                        requiredSlots = requiredSlots,
                        optionalSlots = optionalSlots,
                        attachments = attachments,
                        slotErrors = slotErrors,
                        compressingSlot = compressingSlot,
                        onCamera = ::startCamera,
                        onGallery = ::startGallery,
                        onRemove = { slot ->
                            attachments.remove(slot.slotId)
                            slotErrors.remove(slot.slotId)
                            draftFileFor(context, draftSessionId, slot.slotId).delete()
                            savedSlotIdsCsv = attachments.keys.joinToString(",")
                        },
                        onPreview = { att -> previewingAttachment = att },
                    )
                    3 -> StepReviewAndStatement(
                        service = currentService,
                        domicileSubtype = domicileSubtype,
                        applicantName = applicantName,
                        applicantWhatsapp = applicantWhatsapp,
                        nik = if (currentService.code == "F.13") "" else nik,
                        address = AppConstants.formatFullAddress(
                            if (currentService.code in setOf("F.11", "F.13", "F.28")) addressDetail else "",
                            rt,
                            rw,
                            lingkungan,
                        ),
                        purpose = if (currentService.code == "F.09") "" else LetterPdfGenerator.formatPurposeText(purpose),
                        formFields = formFields,
                        attachments = attachments.values.toList(),
                        accepted = statementAccepted,
                        onAcceptedChange = { statementAccepted = it },
                        onPreviewAttachment = { att -> previewingAttachment = att },
                        isFrontOfficeMode = isFrontOfficeMode,
                    )
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text("Kembali ke Pilihan Layanan?") },
            text = { Text("Isian formulir dan foto yang belum dikirim akan dihapus.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardDialog = false
                        clearDraftFiles(context, draftSessionId)
                        onBack()
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("Ya, Kembali") }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDiscardDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("Lanjut Mengisi") }
            },
        )
    }

    previewingAttachment?.let { att ->
        att.preview?.let { bmp ->
            AttachmentPreviewDialog(
                title = att.displayLabel,
                bitmap = bmp,
                sizeKb = att.sizeKb,
                onRetakeCamera = {
                    val slot = att.slot
                    previewingAttachment = null
                    startCamera(slot)
                },
                onPickGallery = {
                    val slot = att.slot
                    previewingAttachment = null
                    startGallery(slot)
                },
                onConfirm = { previewingAttachment = null },
            )
        }
    }
}

private fun draftFileFor(context: Context, sessionId: String, slotId: String): File =
    File(File(context.cacheDir, "drafts"), "${sessionId}_${slotId}.jpg")

private fun clearDraftFiles(context: Context, sessionId: String) {
    try {
        File(context.cacheDir, "drafts").listFiles()
            ?.filter { it.name.startsWith("${sessionId}_") }
            ?.forEach { it.delete() }
    } catch (_: Exception) {
    }
}

@Composable
private fun StepApplicantInfo(
    service: ServiceDefinition,
    domicileSubtype: String,
    onDomicileSubtypeChange: (String) -> Unit,
    applicantName: String,
    onApplicantNameChange: (String) -> Unit,
    applicantWhatsapp: String,
    onApplicantWhatsappChange: (String) -> Unit,
) {
    val requirements = remember(service.code) { AppConstants.serviceRequirements(service) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Data Pemohon Layanan", style = MaterialTheme.typography.titleMedium)
                Text(service.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (service.supportsDomicileSwitch) {
                    LanteraDropdown(
                        label = "Jenis Layanan Domisili *",
                        value = domicileSubtype,
                        options = AppConstants.DOMICILE_SUBTYPES,
                        onSelect = onDomicileSubtypeChange,
                        supportingText = "Pilih jenis instansi (Lembaga, Yayasan, Perseroan Terbatas (PT), Persekutuan Commanditer (CV), atau Sekolah) untuk surat domisili.",
                    )
                }
                OutlinedTextField(
                    value = applicantName,
                    onValueChange = onApplicantNameChange,
                    label = { Text(if (service.code == "F.09") "Nama Lengkap Pelapor *" else "Nama Lengkap Pemohon *") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("input_applicant_name"),
                )
                OutlinedTextField(
                    value = applicantWhatsapp,
                    onValueChange = onApplicantWhatsappChange,
                    label = { Text("Nomor WhatsApp Aktif *") },
                    placeholder = { Text("08xxxxxxxxxx") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    supportingText = { Text("Digunakan admin untuk konfirmasi jika berkas perlu perbaikan.") },
                    modifier = Modifier.fillMaxWidth().testTag("input_applicant_wa"),
                )
            }
        }

        // Petunjuk Persyaratan Berkas shown directly below active WhatsApp field
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth().testTag("applicant_requirements_card"),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.size(34.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Outlined.Checklist,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Petunjuk Persyaratan (${service.code})",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            "Siapkan dokumen berikut untuk diunggah di Langkah 3:",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                requirements.forEachIndexed { index, req ->
                    val letter = ('A' + index).toString()
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Surface(
                            color = if (req.isRequired) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                            shape = CircleShape,
                            modifier = Modifier.size(24.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = letter,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (req.isRequired) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = req.label,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                Surface(
                                    color = if (req.isRequired) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    shape = RoundedCornerShape(6.dp),
                                ) {
                                    Text(
                                        text = if (req.isRequired) "WAJIB" else "OPSIONAL",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (req.isRequired) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                            }
                            Text(
                                text = req.hint,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StepTemplateDetails(
    service: ServiceDefinition,
    domicileSubtype: String,
    nik: String,
    onNikChange: (String) -> Unit,
    lingkungan: String,
    rw: String,
    rt: String,
    addressDetail: String,
    onLingkunganChange: (String) -> Unit,
    onRwChange: (String) -> Unit,
    onRtChange: (String) -> Unit,
    onAddressDetailChange: (String) -> Unit,
    ktpDusun: String,
    ktpRt: String,
    ktpRw: String,
    ktpDesa: String,
    ktpKecamatan: String,
    ktpKabKota: String,
    onKtpDusunChange: (String) -> Unit,
    onKtpRtChange: (String) -> Unit,
    onKtpRwChange: (String) -> Unit,
    onKtpDesaChange: (String) -> Unit,
    onKtpKecamatanChange: (String) -> Unit,
    onKtpKabKotaChange: (String) -> Unit,
    purpose: String,
    onPurposeChange: (String) -> Unit,
    getField: (String) -> String,
    setField: (String, String) -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when (service.code) {
                "F.13" -> {
                    val subtype = domicileSubtype.ifBlank { "Lembaga" }
                    val nameLabel = when {
                        AppConstants.isDomicilePt(subtype) -> "Nama PT *"
                        AppConstants.isDomicileCv(subtype) -> "Nama CV *"
                        else -> "Nama $subtype *"
                    }
                    Text("Data $subtype (${service.code})", style = MaterialTheme.typography.titleMedium)
                    FormTextField(nameLabel, getField("nama_instansi")) { setField("nama_instansi", it) }
                    when {
                        subtype == "Sekolah" -> {
                            FormTextField("Kepala Sekolah *", getField("pimpinan")) { setField("pimpinan", it) }
                            FormTextField("NPSN *", getField("npsn"), KeyboardType.Number) { setField("npsn", it) }
                        }
                        AppConstants.isDomicileCompany(subtype) -> {
                            FormTextField("Direktur *", getField("pimpinan")) { setField("pimpinan", it) }
                        }
                        else -> {
                            FormTextField("Nama Ketua *", getField("pimpinan")) { setField("pimpinan", it) }
                            FormTextField("Nama Sekretaris", getField("sekretaris")) { setField("sekretaris", it) }
                            FormTextField("Nama Bendahara", getField("bendahara")) { setField("bendahara", it) }
                        }
                    }
                }

                "F.09" -> {
                    Text("1. Data Almarhum / Almarhumah", style = MaterialTheme.typography.titleMedium)
                    FormTextField("Nama Lengkap Almarhum/ah *", getField("alm_nama")) { setField("alm_nama", it) }
                    FormTextField("NIK Almarhum/ah (16 digit)", getField("alm_nik"), KeyboardType.Number) { setField("alm_nik", it.filter { c -> c.isDigit() }.take(16)) }
                    TtlSplitField(
                        placeLabel = "Tempat Lahir Alm.",
                        dateLabel = "Tgl. Lahir Alm.",
                        combinedValue = getField("alm_ttl"),
                        onCombinedChange = { setField("alm_ttl", it) },
                        dialogTitle = "Tanggal Lahir Almarhum/ah",
                        defaultYear = 1960,
                    )
                    LanteraDropdown("Jenis Kelamin", getField("alm_jk").ifBlank { "Laki-laki" }, AppConstants.GENDER_OPTIONS, { setField("alm_jk", it) })
                    LanteraDropdown("Agama", getField("alm_agama").ifBlank { "Islam" }, AppConstants.RELIGION_OPTIONS, { setField("alm_agama", it) })
                    FormTextField("Pekerjaan", getField("alm_pekerjaan")) { setField("alm_pekerjaan", it) }

                    HorizontalDivider(Modifier.padding(vertical = 4.dp))
                    Text("2. Keterangan Meninggal Dunia", style = MaterialTheme.typography.titleMedium)
                    FormTextField("Hari / Tanggal Meninggal *", getField("meninggal_hari_tgl"), placeholder = "Contoh: Senin, 14 Desember 2026") { setField("meninggal_hari_tgl", it) }
                    FormTextField("Waktu (WIB)", getField("meninggal_waktu"), placeholder = "Contoh: 08.30") { setField("meninggal_waktu", it) }
                    FormTextField("Tempat Meninggal (Di)", getField("meninggal_tempat"), placeholder = "Contoh: RSUD Kota Banjar / Rumah") { setField("meninggal_tempat", it) }
                    FormTextField("Dikarenakan (Sebab)", getField("meninggal_sebab"), placeholder = "Contoh: Sakit") { setField("meninggal_sebab", it) }
                    FormTextField("Dimakamkan di", getField("meninggal_makam"), placeholder = "Contoh: TPU Lingkungan Cimenyan") { setField("meninggal_makam", it) }

                    HorizontalDivider(Modifier.padding(vertical = 4.dp))
                    Text("3. Data Pelapor", style = MaterialTheme.typography.titleMedium)
                    FormTextField("NIK Pelapor (16 digit) *", nik, KeyboardType.Number, supporting = "${nik.length}/16 digit") { onNikChange(it) }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FormTextField("Tempat Lahir", getField("tempat_lahir"), placeholder = "Banjar", modifier = Modifier.weight(1f)) { setField("tempat_lahir", it) }
                        LanteraDatePickerField(
                            label = "Tgl. Lahir",
                            value = getField("tanggal_lahir"),
                            onDateSelected = { setField("tanggal_lahir", it) },
                            modifier = Modifier.weight(1f),
                            testTag = "input_birth_date_reporter",
                        )
                    }
                    FormTextField("Pekerjaan Pelapor", getField("pekerjaan")) { setField("pekerjaan", it) }
                    FormTextField("Hubungan dengan Almarhum/ah *", getField("hubungan_pelapor"), placeholder = "Contoh: Anak Kandung / Istri / Suami") { setField("hubungan_pelapor", it) }
                }

                "F.28" -> {
                    Text("Data Pemilik & Usaha (F.28)", style = MaterialTheme.typography.titleMedium)
                    FormTextField("NIK Pemilik (16 digit) *", nik, KeyboardType.Number, supporting = "${nik.length}/16 digit") { onNikChange(it) }
                    KtpAddressSection(
                        dusun = ktpDusun,
                        rt = ktpRt,
                        rw = ktpRw,
                        desaKelurahan = ktpDesa,
                        kecamatan = ktpKecamatan,
                        kabKota = ktpKabKota,
                        onDusunChange = onKtpDusunChange,
                        onRtChange = onKtpRtChange,
                        onRwChange = onKtpRwChange,
                        onDesaKelurahanChange = onKtpDesaChange,
                        onKecamatanChange = onKtpKecamatanChange,
                        onKabKotaChange = onKtpKabKotaChange,
                        required = false,
                        emptyPreviewHint = "Kosongkan jika sama dengan alamat domisili usaha.",
                    )
                    HorizontalDivider(Modifier.padding(vertical = 4.dp))
                    FormTextField("Nama Usaha / Perusahaan *", getField("nama_usaha")) { setField("nama_usaha", it) }
                    FormTextField("Bidang Usaha *", getField("bidang_usaha"), placeholder = "Contoh: Perdagangan / Kuliner / Jasa") { setField("bidang_usaha", it) }
                }

                else -> {
                    Text("Kelengkapan Data ${service.shortTitle}", style = MaterialTheme.typography.titleMedium)
                    FormTextField("NIK (16 digit) *", nik, KeyboardType.Number, supporting = "${nik.length}/16 digit", testTag = "input_nik") { onNikChange(it) }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FormTextField("Tempat Lahir", getField("tempat_lahir"), placeholder = "Banjar", modifier = Modifier.weight(1f)) { setField("tempat_lahir", it) }
                        LanteraDatePickerField(
                            label = "Tanggal Lahir",
                            value = getField("tanggal_lahir"),
                            onDateSelected = { setField("tanggal_lahir", it) },
                            modifier = Modifier.weight(1f),
                            testTag = "input_birth_date",
                        )
                    }
                    LanteraDropdown("Jenis Kelamin *", getField("jenis_kelamin"), AppConstants.GENDER_OPTIONS, { setField("jenis_kelamin", it) })
                    LanteraDropdown("Agama *", getField("agama"), AppConstants.RELIGION_OPTIONS, { setField("agama", it) })
                    if (service.code !in setOf("F.19", "F.20", "F.23")) {
                        LanteraDropdown(
                            label = "Status Perkawinan *",
                            value = getField("status_perkawinan"),
                            options = AppConstants.MARITAL_STATUS_OPTIONS,
                            onSelect = { setField("status_perkawinan", it) },
                        )
                    }
                    if (service.code != "F.38") {
                        FormTextField("Pekerjaan", getField("pekerjaan"), placeholder = "Contoh: Wiraswasta / Karyawan / Pelajar") { setField("pekerjaan", it) }
                    }
                    if (service.code == "F.11") {
                        KtpAddressSection(
                            dusun = ktpDusun,
                            rt = ktpRt,
                            rw = ktpRw,
                            desaKelurahan = ktpDesa,
                            kecamatan = ktpKecamatan,
                            kabKota = ktpKabKota,
                            onDusunChange = onKtpDusunChange,
                            onRtChange = onKtpRtChange,
                            onRwChange = onKtpRwChange,
                            onDesaKelurahanChange = onKtpDesaChange,
                            onKecamatanChange = onKtpKecamatanChange,
                            onKabKotaChange = onKtpKabKotaChange,
                            required = true,
                            emptyPreviewHint = "Lengkapi semua kolom di atas untuk menyusun Alamat KTP.",
                        )
                    }

                    when (service.code) {
                        "F.20" -> LanteraDropdown("Status Keterangan *", getField("status_janda_duda").ifBlank { "Janda" }, AppConstants.WIDOW_STATUS_OPTIONS, { setField("status_janda_duda", it) })
                        "F.23" -> {
                            val nominalDigits = getField("penghasilan_nominal")
                            val terbilangText = if (nominalDigits.isNotBlank()) {
                                "Terbilang: ${getField("penghasilan_terbilang").ifBlank { FormatUtils.terbilangRupiah(nominalDigits) }}"
                            } else {
                                "Masukkan angka saja, terbilang dibuat otomatis di surat."
                            }
                            FormTextField(
                                label = "Penghasilan per Bulan (Rp) *",
                                value = nominalDigits,
                                keyboardType = KeyboardType.Number,
                                placeholder = "Contoh: 1500000",
                                supporting = terbilangText,
                            ) { raw ->
                                val digits = raw.filter { it.isDigit() }.take(12)
                                setField("penghasilan_nominal", digits)
                                setField("penghasilan_terbilang", if (digits.isNotBlank()) FormatUtils.terbilangRupiah(digits) else "")
                            }
                        }
                        "F.24" -> FormTextField("Bidang Usaha *", getField("bidang_usaha"), placeholder = "Contoh: Warung Sembako / Bengkel Motor") { setField("bidang_usaha", it) }
                        "F.22" -> {
                            HorizontalDivider(Modifier.padding(vertical = 4.dp))
                            Text("Data Anak / Siswa", style = MaterialTheme.typography.titleMedium)
                            FormTextField("Nama Anak / Siswa *", getField("anak_nama")) { setField("anak_nama", it) }
                            FormTextField("NIK Anak / Siswa", getField("anak_nik"), KeyboardType.Number) { setField("anak_nik", it.filter { c -> c.isDigit() }.take(16)) }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                FormTextField("Tempat Lahir Anak", getField("anak_tempat_lahir"), placeholder = "Banjar", modifier = Modifier.weight(1f)) { setField("anak_tempat_lahir", it) }
                                LanteraDatePickerField(
                                    label = "Tgl. Lahir Anak",
                                    value = getField("anak_tanggal_lahir"),
                                    onDateSelected = { setField("anak_tanggal_lahir", it) },
                                    dialogTitle = "Tanggal Lahir Anak / Siswa",
                                    defaultYear = 2010,
                                    modifier = Modifier.weight(1f),
                                    testTag = "input_birth_date_child",
                                )
                            }
                            LanteraDropdown("Jenis Kelamin Anak", getField("anak_jenis_kelamin").ifBlank { "Laki-laki" }, AppConstants.GENDER_OPTIONS, { setField("anak_jenis_kelamin", it) })
                        }
                    }
                }
            }

            HorizontalDivider(Modifier.padding(vertical = 4.dp))
            Text(
                when (service.code) {
                    "F.28" -> "Alamat Domisili Usaha (Wilayah Mekarsari)"
                    "F.13" -> if (AppConstants.isDomicileCompany(domicileSubtype)) {
                        "Alamat Domisili Perusahaan"
                    } else {
                        "Alamat Domisili ${domicileSubtype.ifBlank { "Lembaga" }}"
                    }
                    "F.11" -> "Alamat Domisili (Wilayah Mekarsari)"
                    else -> "Alamat Domisili (Wilayah Mekarsari)"
                },
                style = MaterialTheme.typography.titleMedium,
            )
            AddressCascadeSection(
                lingkungan = lingkungan,
                rw = rw,
                rt = rt,
                addressDetail = addressDetail,
                onLingkunganChange = onLingkunganChange,
                onRwChange = onRwChange,
                onRtChange = onRtChange,
                onAddressDetailChange = onAddressDetailChange,
                detailLabel = "Nama Jalan / No. Rumah / Lokasi",
                showDetailField = service.code in setOf("F.11", "F.13", "F.28"),
            )

            if (service.code != "F.09") {
                OutlinedTextField(
                    value = purpose,
                    onValueChange = onPurposeChange,
                    label = { Text("Keperluan / Tujuan Surat *") },
                    placeholder = { Text("Contoh: Bank BRI / SMAN 1 Banjar / BPJS") },
                    supportingText = { Text("Di surat otomatis diawali: Melengkapi Persyaratan Administrasi ke ...") },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("input_purpose"),
                )
            }
        }
    }
}

@Composable
private fun FormTextField(
    label: String,
    value: String,
    keyboardType: KeyboardType = KeyboardType.Text,
    placeholder: String = "",
    supporting: String? = null,
    testTag: String? = null,
    modifier: Modifier = Modifier,
    onValueChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = if (placeholder.isNotBlank()) ({ Text(placeholder) }) else null,
        supportingText = supporting?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .let { if (testTag != null) it.testTag(testTag) else it },
    )
}

@Composable
private fun StepAttachments(
    serviceCode: String,
    requiredSlots: List<AttachmentSlot>,
    optionalSlots: List<AttachmentSlot>,
    attachments: Map<String, LocalAttachment>,
    slotErrors: Map<String, String>,
    compressingSlot: String?,
    onCamera: (AttachmentSlot) -> Unit,
    onGallery: (AttachmentSlot) -> Unit,
    onRemove: (AttachmentSlot) -> Unit,
    onPreview: (LocalAttachment) -> Unit,
) {
    val hasUploadedOptional = optionalSlots.any { attachments.containsKey(it.slotId) }
    var showOptional by rememberSaveable { mutableStateOf(hasUploadedOptional) }
    LaunchedEffect(hasUploadedOptional) {
        if (hasUploadedOptional) showOptional = true
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Dokumen Persyaratan Wajib", style = MaterialTheme.typography.titleMedium)
        requiredSlots.forEach { slot ->
            val (displayLabel, displayHint) = AppConstants.attachmentDisplay(serviceCode, slot)
            AttachmentUploadCard(
                slot = slot,
                displayLabel = displayLabel,
                displayHint = displayHint,
                required = true,
                item = attachments[slot.slotId],
                errorText = slotErrors[slot.slotId],
                isCompressing = compressingSlot == slot.slotId,
                onCamera = { onCamera(slot) },
                onGallery = { onGallery(slot) },
                onRemove = { onRemove(slot) },
                onPreview = onPreview,
            )
        }
        if (optionalSlots.isNotEmpty()) {
            OutlinedButton(
                onClick = { showOptional = !showOptional },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Icon(
                    imageVector = if (showOptional) Icons.Outlined.ExpandLess else Icons.Outlined.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    if (showOptional) "Sembunyikan Dokumen Pendukung (Opsional)"
                    else "Tambah Dokumen Pendukung (Opsional)",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            AnimatedVisibility(visible = showOptional) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    optionalSlots.forEach { slot ->
                        val (displayLabel, displayHint) = AppConstants.attachmentDisplay(serviceCode, slot)
                        AttachmentUploadCard(
                            slot = slot,
                            displayLabel = displayLabel,
                            displayHint = displayHint,
                            required = false,
                            item = attachments[slot.slotId],
                            errorText = slotErrors[slot.slotId],
                            isCompressing = compressingSlot == slot.slotId,
                            onCamera = { onCamera(slot) },
                            onGallery = { onGallery(slot) },
                            onRemove = { onRemove(slot) },
                            onPreview = onPreview,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AttachmentUploadCard(
    slot: AttachmentSlot,
    displayLabel: String,
    displayHint: String,
    required: Boolean,
    item: LocalAttachment?,
    errorText: String?,
    isCompressing: Boolean,
    onCamera: () -> Unit,
    onGallery: () -> Unit,
    onRemove: () -> Unit,
    onPreview: (LocalAttachment) -> Unit,
) {
    val ext = LanteraTheme.extended
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = 1.dp,
            color = when {
                !errorText.isNullOrBlank() -> MaterialTheme.colorScheme.error.copy(alpha = 0.7f)
                item != null -> ext.approved.copy(alpha = 0.6f)
                else -> MaterialTheme.colorScheme.outlineVariant
            },
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(displayLabel, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f, fill = false))
                        Surface(
                            color = if (required) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(6.dp),
                        ) {
                            Text(
                                if (required) "WAJIB" else "OPSIONAL",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (required) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(displayHint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (item != null) {
                    IconButton(onClick = onRemove) {
                        Icon(Icons.Outlined.Delete, contentDescription = "Hapus $displayLabel", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }

            if (!errorText.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        errorText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    )
                }
            }

            if (isCompressing) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Text("Memproses dan mengoptimalkan foto...", style = MaterialTheme.typography.bodySmall)
                }
            } else if (item?.preview != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(176.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.92f))
                        .clickable { onPreview(item) }
                        .testTag("preview_thumb_${slot.slotId}"),
                ) {
                    Image(
                        bitmap = item.preview.asImageBitmap(),
                        contentDescription = "Preview $displayLabel",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Icon(
                                Icons.Outlined.Visibility,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.inverseOnSurface,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                "Ketuk untuk Preview",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.inverseOnSurface,
                            )
                        }
                    }
                    Surface(
                        color = ext.approved,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp),
                    ) {
                        Text(
                            "Siap • ${item.sizeKb} KB",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
                FilledTonalButton(
                    onClick = { onPreview(item) },
                    enabled = !isCompressing,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("preview_btn_${slot.slotId}"),
                ) {
                    Icon(Icons.Outlined.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Preview & Periksa Kejelasan Foto")
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = onCamera,
                    enabled = !isCompressing,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("camera_${slot.slotId}"),
                ) {
                    Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (item != null) "Foto Ulang" else "Kamera", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onGallery,
                    enabled = !isCompressing,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("gallery_${slot.slotId}"),
                ) {
                    Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (item != null) "Ganti Galeri" else "Galeri", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun StepReviewAndStatement(
    service: ServiceDefinition,
    domicileSubtype: String,
    applicantName: String,
    applicantWhatsapp: String,
    nik: String,
    address: String,
    purpose: String,
    formFields: Map<String, String>,
    attachments: List<LocalAttachment>,
    accepted: Boolean,
    onAcceptedChange: (Boolean) -> Unit,
    onPreviewAttachment: (LocalAttachment) -> Unit,
    isFrontOfficeMode: Boolean = false,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Ringkasan Pengajuan", style = MaterialTheme.typography.titleMedium)
                ReviewRow("Jenis Layanan", "${service.code} — ${service.title}")
                if (domicileSubtype.isNotBlank()) ReviewRow("Subjenis Domisili", domicileSubtype)
                ReviewRow("Nama Pemohon", applicantName)
                ReviewRow("No. WhatsApp", applicantWhatsapp)
                if (nik.isNotBlank()) ReviewRow("NIK", nik)
                if (service.code in setOf("F.11", "F.28")) {
                    formFields["alamat_ktp"]?.takeIf { it.isNotBlank() }?.let { ReviewRow("Alamat KTP", it) }
                }
                val addressReviewLabel = when {
                    service.code == "F.28" -> "Alamat Domisili Usaha"
                    service.code == "F.13" && AppConstants.isDomicileCompany(domicileSubtype) -> "Alamat Domisili Perusahaan"
                    else -> "Alamat Domisili"
                }
                ReviewRow(addressReviewLabel, address)
                if (purpose.isNotBlank()) ReviewRow("Keperluan", purpose)
                formFields["nama_instansi"]?.takeIf { it.isNotBlank() }?.let {
                    ReviewRow(AppConstants.formFieldDisplayLabel(service.code, domicileSubtype, "nama_instansi"), it)
                }
                if (service.code == "F.13") {
                    formFields["pimpinan"]?.takeIf { it.isNotBlank() }?.let {
                        ReviewRow(AppConstants.formFieldDisplayLabel(service.code, domicileSubtype, "pimpinan"), it)
                    }
                }
                formFields["nama_usaha"]?.takeIf { it.isNotBlank() }?.let { ReviewRow("Nama Usaha", it) }
                formFields["bidang_usaha"]?.takeIf { it.isNotBlank() }?.let { ReviewRow("Bidang Usaha", it) }
                formFields["penghasilan_nominal"]?.takeIf { it.isNotBlank() }?.let { ReviewRow("Penghasilan", "Rp ${FormatUtils.formatRupiah(it)}") }
                formFields["anak_nama"]?.takeIf { it.isNotBlank() }?.let { ReviewRow("Nama Anak/Siswa", it) }
                formFields["alm_nama"]?.takeIf { it.isNotBlank() }?.let { ReviewRow("Nama Almarhum/ah", it) }
                ReviewRow("Berkas Terlampir", "${attachments.size} foto (${attachments.joinToString { it.displayLabel }})")
                if (attachments.isNotEmpty()) {
                    Text(
                        "Ketuk foto untuk memeriksa kejelasan sebelum mengirim:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        items(attachments, key = { it.slot.slotId }) { att ->
                            val bmp = att.preview
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .width(84.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onPreviewAttachment(att) }
                                    .padding(bottom = 2.dp)
                                    .testTag("review_thumb_${att.slot.slotId}"),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(80.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.9f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (bmp != null) {
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = "Preview ${att.displayLabel}",
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    } else {
                                        Icon(
                                            Icons.Outlined.Visibility,
                                            contentDescription = "Preview ${att.displayLabel}",
                                            tint = MaterialTheme.colorScheme.inverseOnSurface,
                                        )
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    att.displayLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.4f),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Gavel, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Pernyataan & Dasar Hukum", style = MaterialTheme.typography.titleSmall)
                }
                Text(
                    if (isFrontOfficeMode) {
                        "Dengan mengirim permohonan ini atas nama pemohon, saya selaku petugas Front Office menyatakan bahwa seluruh data dan dokumen persyaratan yang diunggah telah sesuai dengan berkas pemohon dan diteruskan untuk persetujuan Supervisor sesuai ketentuan peraturan perundang-undangan:"
                    } else {
                        "Dengan mengirim permohonan ini, saya menyatakan bahwa seluruh data dan dokumen persyaratan yang saya unggah adalah benar, sah, dan dapat dipertanggungjawabkan sesuai ketentuan peraturan perundang-undangan:"
                    },
                    style = MaterialTheme.typography.bodySmall,
                )
                AppConstants.LEGAL_REFERENCES.forEachIndexed { idx, ref ->
                    Text(
                        "${idx + 1}. $ref",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onAcceptedChange(!accepted) }
                        .padding(vertical = 4.dp),
                ) {
                    Checkbox(
                        checked = accepted,
                        onCheckedChange = onAcceptedChange,
                        modifier = Modifier.testTag("statement_checkbox"),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "Saya telah membaca, memahami, dan menyetujui pernyataan kebenaran data di atas.",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    )
                }
            }
        }
    }
}

@Composable
private fun ReviewRow(label: String, value: String) {
    Column(Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun SubmissionSuccessView(
    trackingCode: String,
    service: ServiceDefinition,
    isFrontOfficeMode: Boolean = false,
    onGoToHistory: () -> Unit,
    onBackHome: () -> Unit,
) {
    BackHandler(onBack = onBackHome)
    val ext = LanteraTheme.extended
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(26.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth().widthIn(max = 460.dp),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(color = ext.approvedContainer, shape = CircleShape, modifier = Modifier.size(72.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = ext.approved, modifier = Modifier.size(42.dp))
                    }
                }
                Text("Pengajuan Berhasil Dikirim!", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                Text(
                    if (isFrontOfficeMode) {
                        "Permohonan ${service.title} telah diteruskan ke antrean verifikasi dan persetujuan Supervisor."
                    } else {
                        "Permohonan ${service.title} telah masuk ke antrean verifikasi Admin Kelurahan Mekarsari."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(14.dp)) {
                        Text("Kode Pelacakan", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text(trackingCode, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                    }
                }
                Text(
                    if (isFrontOfficeMode) {
                        "Anda akan menerima notifikasi otomatis saat Supervisor memproses atau menyetujui pengajuan. Pencetakan PDF aktif setelah status menjadi Disetujui atau Selesai."
                    } else {
                        "Anda akan menerima notifikasi otomatis dengan bunyi setiap kali admin memperbarui status surat."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(6.dp))
                Button(onClick = onGoToHistory, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(50.dp)) {
                    Text(if (isFrontOfficeMode) "Lihat Daftar Permohonan" else "Pantau Riwayat Pengajuan")
                }
                OutlinedButton(onClick = onBackHome, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(48.dp)) {
                    Text("Kembali ke Beranda")
                }
            }
        }
    }
}
