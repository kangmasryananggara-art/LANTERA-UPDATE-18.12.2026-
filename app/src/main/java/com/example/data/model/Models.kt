package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ServiceCategory(val label: String) {
    ALL("Semua"),
    DOMISILI("Domisili"),
    KEPENDUDUKAN("Kependudukan"),
    EKONOMI("Ekonomi & Usaha"),
    SOSIAL("Sosial"),
}

enum class AttachmentSlot(
    val slotId: String,
    val label: String,
    val hint: String,
) {
    KTP(
        slotId = "ktp",
        label = "e-KTP",
        hint = "Pastikan NIK, nama, dan alamat terbaca jelas tanpa buram.",
    ),
    KTP_ALM(
        slotId = "ktp_alm",
        label = "e-KTP Almarhum / Almarhumah",
        hint = "Foto e-KTP milik almarhum/almarhumah yang masih terbaca jelas.",
    ),
    KTP_PIMPINAN(
        slotId = "ktp_pimpinan",
        label = "e-KTP Kepala / Pimpinan",
        hint = "Foto e-KTP kepala sekolah, direktur, atau ketua lembaga/yayasan.",
    ),
    KK(
        slotId = "kk",
        label = "Kartu Keluarga (KK)",
        hint = "Foto seluruh halaman Kartu Keluarga yang masih berlaku.",
    ),
    BUKTI_DESIL(
        slotId = "bukti_desil",
        label = "Screenshot Keterangan Desil",
        hint = "Tangkapan layar (screenshot) keterangan desil dari Cek Bansos / DTKS / operator.",
    ),
    SK_PENDIRIAN(
        slotId = "sk_pendirian",
        label = "SK / Akta Pendirian",
        hint = "Foto SK atau Akta Pendirian Lembaga, Yayasan, Perusahaan, atau Sekolah.",
    ),
    AKTA_CERAI(
        slotId = "akta_cerai",
        label = "Akta Cerai / Akta Kematian / Keterangan Kematian",
        hint = "Foto Akta Cerai Pengadilan Agama, Akta Kematian, atau Surat Keterangan Kematian pasangan.",
    ),
    KIA(
        slotId = "kia",
        label = "Kartu Identitas Anak (KIA)",
        hint = "Foto Kartu Identitas Anak (KIA) milik anak / peserta didik.",
    ),
    BUKTI_PENGHASILAN(
        slotId = "bukti_penghasilan",
        label = "Bukti / Pernyataan Penghasilan",
        hint = "Foto slip gaji, bukti penghasilan, atau surat pernyataan penghasilan.",
    ),
    KEGIATAN_USAHA(
        slotId = "kegiatan_usaha",
        label = "Bukti Kegiatan Usaha",
        hint = "Foto tempat usaha, etalase, atau aktivitas usaha yang sedang berjalan.",
    ),
    PENGANTAR_RTRW(
        slotId = "pengantar_rtrw",
        label = "Surat Pengantar RT / RW",
        hint = "Foto surat pengantar resmi yang ditandatangani Ketua RT dan Ketua RW setempat.",
    ),
    SURAT_RS(
        slotId = "surat_rs",
        label = "Surat Kematian RS / Bidan",
        hint = "Opsional — surat keterangan medis dari rumah sakit/puskesmas/bidan jika ada.",
    ),
    PENDUKUNG_1(
        slotId = "pendukung_1",
        label = "Dokumen Pendukung",
        hint = "Opsional — berkas tambahan lain jika ada.",
    ),
    PENDUKUNG_2(
        slotId = "pendukung_2",
        label = "Dokumen Pendukung 2",
        hint = "Opsional — berkas tambahan pendukung jika diperlukan.",
    ),
    ;

    companion object {
        fun fromId(id: String): AttachmentSlot? = entries.firstOrNull { it.slotId == id }
    }
}

data class AttachmentRequirementDisplay(
    val slot: AttachmentSlot,
    val label: String,
    val hint: String,
    val isRequired: Boolean,
)

data class ServiceDefinition(
    val code: String,
    val title: String,
    val shortTitle: String,
    val category: ServiceCategory,
    val letterPrefix: String,
    val letterTitle: String,
    val description: String,
    val estimatedTime: String,
    val requiredAttachments: List<AttachmentSlot>,
    val optionalAttachments: List<AttachmentSlot>,
    val supportsDomicileSwitch: Boolean = false,
)

data class EmergencyContact(
    val id: String,
    val name: String,
    val role: String,
    val displayPhone: String,
    val dialNumber: String,
    val whatsappNumber: String?,
    val urgent: Boolean,
)

data class OfficialSigner(
    val id: String,
    val label: String,
    val anLine: String,
    val roleLines: List<String>,
    val name: String,
    val nip: String,
)

enum class AppRole(val key: String, val label: String) {
    WARGA("warga", "Warga"),
    RT("rt", "Ketua RT"),
    RW("rw", "Ketua RW"),
    FRONT_OFFICE("front_office", "Front Office"),
    SUPERVISOR("supervisor", "Supervisor"),
    ADMIN("admin", "Admin Kelurahan"),
    ;

    companion object {
        fun fromKey(raw: String?): AppRole =
            entries.firstOrNull { it.key.equals(raw?.trim(), ignoreCase = true) } ?: WARGA
    }
}

enum class SubmissionStatus(
    val label: String,
    val shortLabel: String,
    val description: String,
    val order: Int,
) {
    MENUNGGU_RT(
        "Verifikasi RT",
        "Verifikasi RT",
        "Permohonan diterima dan sedang dalam tahap verifikasi Ketua RT setempat.",
        0,
    ),
    MENUNGGU_RW(
        "Verifikasi RW",
        "Verifikasi RW",
        "Telah diverifikasi Ketua RT. Sedang dalam tahap verifikasi Ketua RW setempat.",
        1,
    ),
    MENUNGGU_SUPERVISOR(
        "Verifikasi Supervisor",
        "Supervisor",
        "Permohonan diajukan oleh Front Office. Sedang menunggu verifikasi dan persetujuan Supervisor.",
        2,
    ),
    MENUNGGU(
        "Verifikasi Front Office / Admin",
        "Front Office",
        "Telah diverifikasi RT & RW. Sedang dalam tahap verifikasi akhir Front Office / Admin Kelurahan.",
        3,
    ),
    DIPROSES("Sedang Diproses", "Diproses", "Berkas diverifikasi dan surat sedang dipersiapkan.", 4),
    DISETUJUI("Disetujui", "Disetujui", "Permohonan disetujui. Surat siap dicetak dan ditandatangani.", 5),
    SELESAI("Selesai / Siap Diambil", "Selesai", "Surat telah selesai diproses dan dapat diambil di kantor kelurahan.", 6),
    DITOLAK("Ditolak / Perlu Perbaikan", "Ditolak", "Permohonan belum dapat diproses. Periksa catatan pemeriksa.", 7),
    ;

    companion object {
        fun fromRaw(raw: String?): SubmissionStatus =
            entries.firstOrNull { it.name == raw?.uppercase() } ?: MENUNGGU_RT
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val phone: String = "",
    val role: String = "warga",
    val nik: String = "",
    val birthPlace: String = "",
    val birthDate: String = "",
    val gender: String = "",
    val religion: String = "",
    val maritalStatus: String = "",
    val occupation: String = "",
    val lingkungan: String = "",
    val rw: String = "",
    val rt: String = "",
    val addressDetail: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AdminGrant(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val addedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class OfficeSettings(
    @DocumentId val id: String = "office",
    val officeName: String = AppConstants.DEFAULT_OFFICE_NAME,
    val officeAddress: String = AppConstants.DEFAULT_OFFICE_ADDRESS,
    val officePhone: String = AppConstants.DEFAULT_OFFICE_PHONE,
    val officeEmail: String = AppConstants.DEFAULT_OFFICE_EMAIL,
    val officeWebsite: String = AppConstants.DEFAULT_OFFICE_WEBSITE,
    val serviceHours: String = AppConstants.DEFAULT_SERVICE_HOURS,
    val signerTitleLine1: String = "a.n. Camat Banjar",
    val signerTitleLine2: String = "Lurah Mekarsari",
    val signerSubTitle: String = "",
    val signerName: String = "ASEP INTAN YULIANA, S.STP., M.A.P",
    val signerNip: String = "199207292015071003",
    val letterCounter: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class StatusHistoryEntry(
    val status: String = SubmissionStatus.MENUNGGU.name,
    val note: String = "",
    val actorName: String = "",
    val actorRole: String = "warga",
    val timestampMillis: Long = 0L,
) {
    fun toMap(): Map<String, Any> = mapOf(
        "status" to status,
        "note" to note,
        "actorName" to actorName,
        "actorRole" to actorRole,
        "timestampMillis" to timestampMillis,
    )
}

@Keep
@IgnoreExtraProperties
data class LetterSubmission(
    @DocumentId val id: String = "",
    val userId: String = "",
    val trackingCode: String = "",
    val serviceCode: String = "",
    val serviceName: String = "",
    val domicileSubtype: String = "",
    val status: String = SubmissionStatus.MENUNGGU_RT.name,
    val applicantName: String = "",
    val applicantEmail: String = "",
    val applicantWhatsapp: String = "",
    val nik: String = "",
    val lingkungan: String = "",
    val rw: String = "",
    val rt: String = "",
    val purpose: String = "",
    val formData: Map<String, String> = emptyMap(),
    val attachmentSlots: List<String> = emptyList(),
    val statusHistory: List<Map<String, Any>> = emptyList(),
    val letterNumber: String = "",
    val adminNote: String = "",
    val statementAccepted: Boolean = false,
    val printCount: Long = 0L,
    val lastPrintedAt: Timestamp? = null,
    val rtVerified: Boolean = false,
    val rtVerifiedBy: String = "",
    val rtVerifiedAt: Timestamp? = null,
    val rtNote: String = "",
    val rtStatementAccepted: Boolean = false,
    val rwVerified: Boolean = false,
    val rwVerifiedBy: String = "",
    val rwVerifiedAt: Timestamp? = null,
    val rwNote: String = "",
    val rwStatementAccepted: Boolean = false,
    val bypassedByAdmin: Boolean = false,
    val bypassReason: String = "",
    val bypassedBy: String = "",
    val bypassedAt: Timestamp? = null,
    val createdByRole: String = "",
    val createdByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun statusEnum(): SubmissionStatus = SubmissionStatus.fromRaw(status)

    fun createdByFrontOffice(): Boolean =
        createdByRole.equals(AppRole.FRONT_OFFICE.key, ignoreCase = true)

    fun awaitingRt(): Boolean = status == SubmissionStatus.MENUNGGU_RT.name

    fun awaitingRw(): Boolean = status == SubmissionStatus.MENUNGGU_RW.name

    fun awaitingSupervisor(): Boolean = status == SubmissionStatus.MENUNGGU_SUPERVISOR.name

    fun lockedForAdmin(): Boolean = awaitingRt() || awaitingRw()

    fun parsedHistory(): List<StatusHistoryEntry> = statusHistory.map { map ->
        StatusHistoryEntry(
            status = (map["status"] as? String) ?: SubmissionStatus.MENUNGGU_RT.name,
            note = (map["note"] as? String) ?: "",
            actorName = (map["actorName"] as? String) ?: "",
            actorRole = (map["actorRole"] as? String) ?: "",
            timestampMillis = (map["timestampMillis"] as? Number)?.toLong() ?: 0L,
        )
    }.sortedByDescending { it.timestampMillis }

    fun field(key: String): String = formData[key].orEmpty()
}

@Keep
@IgnoreExtraProperties
data class SubmissionAttachment(
    @DocumentId val id: String = "",
    val userId: String = "",
    val slotId: String = "",
    val label: String = "",
    val mimeType: String = "image/jpeg",
    val base64Data: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CitizenRecord(
    @DocumentId val id: String = "",
    val nik: String = "",
    val kkNumber: String = "",
    val fullName: String = "",
    val birthPlace: String = "",
    val birthDate: String = "",
    val gender: String = "Laki-laki",
    val religion: String = "Islam",
    val maritalStatus: String = "Kawin",
    val occupation: String = "",
    val phone: String = "",
    val lingkungan: String = "Cimenyan I",
    val rw: String = "001",
    val rt: String = "001",
    val addressDetail: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class OfficialRecord(
    @DocumentId val id: String = "",
    val kodeWilayah: String = "",
    val role: String = "rt",
    val rw: String = "",
    val rt: String = "",
    val lingkungan: String = "",
    val name: String = "",
    val phone: String = "",
    val jabatan: String = "",
    val nik: String = "",
    val credentialUsername: String = "",
    val inviteId: String = "",
    val active: Boolean = true,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun roleEnum(): AppRole = if (role.equals("rw", ignoreCase = true)) AppRole.RW else AppRole.RT

    fun territoryLabel(): String = if (roleEnum() == AppRole.RW) {
        "RW $rw • Lingk. ${lingkungan.ifBlank { "-" }}"
    } else {
        "RT $rt / RW $rw • Lingk. ${lingkungan.ifBlank { "-" }}"
    }
}

@Keep
@IgnoreExtraProperties
data class StaffRole(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val role: String = "rt",
    val kodeWilayah: String = "",
    val lingkungan: String = "",
    val rw: String = "",
    val rt: String = "",
    val name: String = "",
    val jabatan: String = "",
    val active: Boolean = true,
    val assignedBy: String = "",
    val inviteId: String = "",
    val username: String = "",
    val firstLoginAt: Timestamp? = null,
    val lastLoginAt: Timestamp? = null,
    val loginCount: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun roleEnum(): AppRole = if (role.equals("rw", ignoreCase = true)) AppRole.RW else AppRole.RT

    fun hasLoggedIn(): Boolean = loginCount > 0L || lastLoginAt != null

    fun territoryLabel(): String = if (roleEnum() == AppRole.RW) {
        "RW $rw • Lingk. ${lingkungan.ifBlank { "-" }}"
    } else {
        "RT $rt / RW $rw • Lingk. ${lingkungan.ifBlank { "-" }}"
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
