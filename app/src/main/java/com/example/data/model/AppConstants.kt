package com.example.data.model

object AppConstants {
    const val APP_BRAND_SHORT = "LANTERA MEKARSARI"
    const val APP_BRAND_FULL = "Layanan Administrasi Terpadu Kelurahan Mekarsari"
    const val PRIMARY_ADMIN_EMAIL = "kelurahan.mekarsari2007@gmail.com"
    const val WHATSAPP_ADMIN_NUMBER = "6281220084648"
    const val WHATSAPP_ADMIN_DISPLAY = "0812-2008-4648"

    const val DEFAULT_OFFICE_NAME = "Kantor Kelurahan Mekarsari"
    const val DEFAULT_OFFICE_ADDRESS = "Jalan Tentara Pelajar No. 12 Banjar, 46321"
    const val DEFAULT_OFFICE_PHONE = "(0265) 744323"
    const val DEFAULT_OFFICE_EMAIL = "kelurahan.mekarsari2007@gmail.com"
    const val DEFAULT_OFFICE_WEBSITE = "www.kelurahanmekarsari.banjarkota.go.id"
    const val DEFAULT_SERVICE_HOURS = "Senin - Kamis: 07.30 - 15.30 WIB\nJum'at: 07.30 - 16.00 WIB"
    const val ADDRESS_SUFFIX = "Kelurahan Mekarsari Kecamatan Banjar Kota Banjar"
    const val ADDRESS_SUFFIX_SHORT = "Kel. Mekarsari Kec. Banjar Kota Banjar"

    const val FORM_KEY_SIGNER_ID = "penandatangan_id"
    val INTERNAL_FORM_KEYS = setOf("alamat_detail", FORM_KEY_SIGNER_ID)

    val SIGNERS: List<OfficialSigner> = listOf(
        OfficialSigner(
            id = "lurah",
            label = "Lurah Mekarsari",
            anLine = "a.n. Camat Banjar",
            roleLines = listOf("Lurah Mekarsari"),
            name = "ASEP INTAN YULIANA, S.STP., M.A.P",
            nip = "199207292015071003",
        ),
        OfficialSigner(
            id = "seklur",
            label = "Sekretaris Kelurahan",
            anLine = "a.n. Lurah Mekarsari",
            roleLines = listOf("U.b", "Seklur"),
            name = "MASTUTI",
            nip = "197107121994122005",
        ),
        OfficialSigner(
            id = "kasi_pemerintahan",
            label = "Kasi Pemerintahan",
            anLine = "a.n. Lurah Mekarsari",
            roleLines = listOf("U.b", "Kasi Pemerintahan"),
            name = "NANDANG SUTIA, S.IP",
            nip = "198302242008011003",
        ),
        OfficialSigner(
            id = "kasi_ekbang",
            label = "Kasi Ekbang",
            anLine = "a.n. Lurah Mekarsari",
            roleLines = listOf("U.b", "Kasi Ekbang"),
            name = "BUDIAMAN PRACITA, A.Md",
            nip = "198210092009021007",
        ),
        OfficialSigner(
            id = "kasi_kesmas",
            label = "Kasi Kesmas",
            anLine = "a.n. Lurah Mekarsari",
            roleLines = listOf("U.b", "Kasi Kesmas"),
            name = "BENNY GANI PERMANA, S.Pd",
            nip = "197711272003121008",
        ),
    )

    fun signerByIdOrNull(id: String?): OfficialSigner? =
        id?.takeIf { it.isNotBlank() }?.let { key -> SIGNERS.firstOrNull { it.id == key } }

    fun resolveSigner(signerId: String?, settings: OfficeSettings): OfficialSigner {
        signerByIdOrNull(signerId)?.let { return it }
        val settingsNipDigits = settings.signerNip.filter { it.isDigit() }
        if (settingsNipDigits.isNotBlank()) {
            SIGNERS.firstOrNull { it.nip == settingsNipDigits }?.let { return it }
        }
        return SIGNERS.first()
    }

    val GENDER_OPTIONS = listOf("Laki-laki", "Perempuan")

    val RELIGION_OPTIONS = listOf(
        "Islam",
        "Kristen Protestan",
        "Katolik",
        "Hindu",
        "Buddha",
        "Konghucu",
    )

    val MARITAL_STATUS_OPTIONS = listOf("Kawin", "Belum Kawin")

    val WIDOW_STATUS_OPTIONS = listOf("Janda", "Duda", "Janda (Cerai Hidup)", "Janda (Cerai Mati)", "Duda (Cerai Hidup)", "Duda (Cerai Mati)")

    const val DOMICILE_SUBTYPE_PT = "Perseroan Terbatas (PT)"
    const val DOMICILE_SUBTYPE_CV = "Persekutuan Commanditer (CV)"

    val DOMICILE_SUBTYPES = listOf(
        "Lembaga",
        "Yayasan",
        DOMICILE_SUBTYPE_PT,
        DOMICILE_SUBTYPE_CV,
        "Sekolah",
    )

    fun isDomicilePt(subtype: String): Boolean = subtype.equals(DOMICILE_SUBTYPE_PT, ignoreCase = true)

    fun isDomicileCv(subtype: String): Boolean = subtype.equals(DOMICILE_SUBTYPE_CV, ignoreCase = true)

    fun isDomicileCompany(subtype: String): Boolean =
        isDomicilePt(subtype) || isDomicileCv(subtype) || subtype.equals("Perusahaan", ignoreCase = true)

    fun formFieldDisplayLabel(serviceCode: String, domicileSubtype: String, key: String): String = when {
        key == "alamat_ktp" -> "Alamat KTP"
        serviceCode == "F.13" && key == "nama_instansi" -> when {
            isDomicilePt(domicileSubtype) -> "Nama PT"
            isDomicileCv(domicileSubtype) -> "Nama CV"
            else -> "Nama Instansi"
        }
        serviceCode == "F.13" && key == "pimpinan" -> when {
            isDomicilePt(domicileSubtype) || isDomicileCv(domicileSubtype) -> "Direktur"
            domicileSubtype.equals("Sekolah", ignoreCase = true) -> "Kepala Sekolah"
            else -> "Pimpinan"
        }
        else -> key.replace("_", " ").replaceFirstChar { it.uppercase() }
    }

    val LINGKUNGAN_LIST = listOf(
        "Cimenyan I",
        "Cimenyan II",
        "Sukarame",
        "Sumanding Wetan",
        "Sumanding Kulon",
    )

    val RW_BY_LINGKUNGAN: Map<String, List<String>> = mapOf(
        "Cimenyan I" to listOf("001", "002", "003", "004", "005"),
        "Cimenyan II" to listOf("006", "007", "008", "009", "010"),
        "Sukarame" to listOf("011", "012", "013", "014", "025"),
        "Sumanding Wetan" to listOf("015", "016", "017", "022", "023", "024"),
        "Sumanding Kulon" to listOf("018", "019", "020", "021"),
    )

    val RT_OPTIONS: List<String> = (1..15).map { it.toString().padStart(3, '0') }

    val MONTHS_ID = listOf(
        "Januari", "Februari", "Maret", "April", "Mei", "Juni",
        "Juli", "Agustus", "September", "Oktober", "November", "Desember",
    )

    val COMPLAINT_CATEGORIES = listOf(
        "Pelayanan Administrasi",
        "Infrastruktur & Jalan",
        "Kebersihan & Lingkungan",
        "Keamanan & Ketertiban",
        "Bantuan Sosial",
        "Lainnya",
    )

    val LEGAL_REFERENCES = listOf(
        "UU No. 23 Tahun 2006 jo. UU No. 24 Tahun 2013 tentang Administrasi Kependudukan (ketentuan pidana atas pemalsuan/manipulasi data kependudukan).",
        "UU No. 25 Tahun 2009 tentang Pelayanan Publik.",
        "UU No. 27 Tahun 2022 tentang Pelindungan Data Pribadi (persetujuan pemrosesan data pribadi untuk kepentingan layanan administrasi kelurahan).",
        "Pasal 263 KUHP jo. UU No. 1 Tahun 2023 tentang KUHP Nasional mengenai pemalsuan surat dan pemberian keterangan palsu.",
        "Permendagri No. 4 Tahun 2010 tentang Pedoman Pelayanan Administrasi Terpadu.",
    )

    val EMERGENCY_CONTACTS = listOf(
        EmergencyContact(
            id = "sekretariat",
            name = "Sekretariat Kelurahan Mekarsari",
            role = "Pelayanan & Informasi Umum",
            displayPhone = "(0265) 744323",
            dialNumber = "0265744323",
            whatsappNumber = null,
            urgent = false,
        ),
        EmergencyContact(
            id = "bhabinkamtibmas",
            name = "Bhabinkamtibmas",
            role = "Keamanan & Ketertiban Masyarakat",
            displayPhone = "0852-2356-4888",
            dialNumber = "085223564888",
            whatsappNumber = "6285223564888",
            urgent = false,
        ),
        EmergencyContact(
            id = "babinsa",
            name = "Babinsa",
            role = "Pembinaan Teritorial Kelurahan",
            displayPhone = "0857-2943-1553",
            dialNumber = "085729431553",
            whatsappNumber = "6285729431553",
            urgent = false,
        ),
        EmergencyContact(
            id = "bina_kelurahan",
            name = "Bina Kelurahan",
            role = "Koordinasi Wilayah & Pembinaan",
            displayPhone = "0882-0000-76153",
            dialNumber = "0882000076153",
            whatsappNumber = "62882000076153",
            urgent = false,
        ),
        EmergencyContact(
            id = "puskesmas",
            name = "Puskesmas Banjar 3",
            role = "Layanan Kesehatan & Medis",
            displayPhone = "(0265) 7549037",
            dialNumber = "02657549037",
            whatsappNumber = null,
            urgent = true,
        ),
        EmergencyContact(
            id = "damkar",
            name = "DAMKAR Kota Banjar",
            role = "Pemadam Kebakaran & Penyelamatan",
            displayPhone = "0812-9218-9579",
            dialNumber = "081292189579",
            whatsappNumber = "6281292189579",
            urgent = true,
        ),
        EmergencyContact(
            id = "polri",
            name = "POLRI (Darurat)",
            role = "Layanan Call Center Kepolisian 24 Jam",
            displayPhone = "110",
            dialNumber = "110",
            whatsappNumber = null,
            urgent = true,
        ),
    )

    val SERVICES = listOf(
        ServiceDefinition(
            code = "F.07",
            title = "Pengajuan BPJS / KIS PBI",
            shortTitle = "Pengajuan KIS PBI",
            category = ServiceCategory.SOSIAL,
            letterPrefix = "B/460",
            letterTitle = "SURAT KETERANGAN PENGAJUAN KIS PBI",
            description = "Pengantar daftar BPJS Kesehatan gratis pemerintah (KIS PBI).",
            estimatedTime = "",
            requiredAttachments = listOf(
                AttachmentSlot.KTP,
                AttachmentSlot.KK,
            ),
            optionalAttachments = listOf(AttachmentSlot.PENDUKUNG_1),
        ),
        ServiceDefinition(
            code = "F.09",
            title = "Surat Keterangan Kematian",
            shortTitle = "Surat Kematian",
            category = ServiceCategory.KEPENDUDUKAN,
            letterPrefix = "B/474.3",
            letterTitle = "KETERANGAN KEMATIAN",
            description = "Keterangan resmi kematian warga Kelurahan Mekarsari.",
            estimatedTime = "",
            requiredAttachments = listOf(
                AttachmentSlot.KTP,
                AttachmentSlot.KTP_ALM,
                AttachmentSlot.KK,
            ),
            optionalAttachments = listOf(AttachmentSlot.PENDUKUNG_1),
        ),
        ServiceDefinition(
            code = "F.11",
            title = "Domisili Tempat Tinggal",
            shortTitle = "Domisili Tempat Tinggal",
            category = ServiceCategory.DOMISILI,
            letterPrefix = "B/470",
            letterTitle = "SURAT KETERANGAN DOMISILI",
            description = "Keterangan tempat tinggal resmi warga Kelurahan Mekarsari.",
            estimatedTime = "",
            requiredAttachments = listOf(
                AttachmentSlot.KTP,
                AttachmentSlot.KK,
                AttachmentSlot.PENGANTAR_RTRW,
            ),
            optionalAttachments = listOf(AttachmentSlot.PENDUKUNG_1),
            supportsDomicileSwitch = false,
        ),
        ServiceDefinition(
            code = "F.13",
            title = "Domisili Lembaga, Yayasan & Perusahaan",
            shortTitle = "Domisili Lembaga",
            category = ServiceCategory.DOMISILI,
            letterPrefix = "B/470",
            letterTitle = "SURAT KETERANGAN DOMISILI",
            description = "Domisili untuk Lembaga, Yayasan, PT, CV, atau Sekolah.",
            estimatedTime = "",
            requiredAttachments = listOf(
                AttachmentSlot.KTP,
                AttachmentSlot.KTP_PIMPINAN,
                AttachmentSlot.SK_PENDIRIAN,
                AttachmentSlot.PENGANTAR_RTRW,
            ),
            optionalAttachments = listOf(AttachmentSlot.PENDUKUNG_1),
            supportsDomicileSwitch = true,
        ),
        ServiceDefinition(
            code = "F.19",
            title = "Keterangan Belum Menikah",
            shortTitle = "Belum Menikah",
            category = ServiceCategory.KEPENDUDUKAN,
            letterPrefix = "B/138",
            letterTitle = "SURAT KETERANGAN BELUM MENIKAH",
            description = "Keterangan belum menikah untuk kerja, beasiswa, atau nikah.",
            estimatedTime = "",
            requiredAttachments = listOf(AttachmentSlot.KTP, AttachmentSlot.KK),
            optionalAttachments = listOf(AttachmentSlot.PENDUKUNG_1),
        ),
        ServiceDefinition(
            code = "F.20",
            title = "Keterangan Janda / Duda",
            shortTitle = "Status Janda/Duda",
            category = ServiceCategory.KEPENDUDUKAN,
            letterPrefix = "B/145",
            letterTitle = "SURAT KETERANGAN",
            description = "Keterangan resmi status janda atau duda bagi warga.",
            estimatedTime = "",
            requiredAttachments = listOf(
                AttachmentSlot.KTP,
                AttachmentSlot.KK,
                AttachmentSlot.AKTA_CERAI,
            ),
            optionalAttachments = listOf(AttachmentSlot.PENDUKUNG_1),
        ),
        ServiceDefinition(
            code = "F.22",
            title = "SKTM Pendidikan / Sekolah",
            shortTitle = "SKTM Sekolah",
            category = ServiceCategory.SOSIAL,
            letterPrefix = "B/460",
            letterTitle = "SURAT KETERANGAN TIDAK MAMPU",
            description = "Keterangan tidak mampu untuk sekolah, KIP, atau beasiswa.",
            estimatedTime = "",
            requiredAttachments = listOf(
                AttachmentSlot.KTP,
                AttachmentSlot.KK,
                AttachmentSlot.KIA,
            ),
            optionalAttachments = listOf(AttachmentSlot.PENDUKUNG_1),
        ),
        ServiceDefinition(
            code = "F.23",
            title = "Keterangan Penghasilan",
            shortTitle = "Keterangan Penghasilan",
            category = ServiceCategory.EKONOMI,
            letterPrefix = "B/045.2",
            letterTitle = "SURAT KETERANGAN PENGHASILAN",
            description = "Keterangan rata-rata penghasilan per bulan pekerja/usaha.",
            estimatedTime = "",
            requiredAttachments = listOf(
                AttachmentSlot.KTP,
                AttachmentSlot.KK,
                AttachmentSlot.BUKTI_PENGHASILAN,
            ),
            optionalAttachments = listOf(AttachmentSlot.PENDUKUNG_1),
        ),
        ServiceDefinition(
            code = "F.24",
            title = "Surat Keterangan Usaha (SKU)",
            shortTitle = "Keterangan Usaha",
            category = ServiceCategory.EKONOMI,
            letterPrefix = "B/517",
            letterTitle = "SURAT KETERANGAN USAHA",
            description = "Bukti kepemilikan usaha/UMKM untuk bank atau izin usaha.",
            estimatedTime = "",
            requiredAttachments = listOf(
                AttachmentSlot.KTP,
                AttachmentSlot.KK,
                AttachmentSlot.KEGIATAN_USAHA,
            ),
            optionalAttachments = listOf(AttachmentSlot.PENDUKUNG_1),
        ),
        ServiceDefinition(
            code = "F.27",
            title = "Belum Memiliki Rumah",
            shortTitle = "Belum Punya Rumah",
            category = ServiceCategory.SOSIAL,
            letterPrefix = "B/045.2",
            letterTitle = "SURAT KETERANGAN BELUM MEMILIKI RUMAH",
            description = "Keterangan belum punya rumah untuk KPR subsidi/bantuan.",
            estimatedTime = "",
            requiredAttachments = listOf(AttachmentSlot.KTP, AttachmentSlot.KK),
            optionalAttachments = listOf(AttachmentSlot.PENDUKUNG_1),
        ),
        ServiceDefinition(
            code = "F.28",
            title = "Domisili Tempat Usaha",
            shortTitle = "Domisili Tempat Usaha",
            category = ServiceCategory.EKONOMI,
            letterPrefix = "B/470",
            letterTitle = "SURAT KETERANGAN DOMISILI USAHA",
            description = "Keterangan alamat lokasi usaha atau toko di Mekarsari.",
            estimatedTime = "",
            requiredAttachments = listOf(
                AttachmentSlot.KTP,
                AttachmentSlot.KK,
                AttachmentSlot.KEGIATAN_USAHA,
                AttachmentSlot.PENGANTAR_RTRW,
            ),
            optionalAttachments = listOf(AttachmentSlot.PENDUKUNG_1),
            supportsDomicileSwitch = false,
        ),
        ServiceDefinition(
            code = "F.38",
            title = "Keterangan Belum Bekerja",
            shortTitle = "Belum Bekerja",
            category = ServiceCategory.KEPENDUDUKAN,
            letterPrefix = "B/517",
            letterTitle = "SURAT KETERANGAN BELUM BEKERJA",
            description = "Keterangan pemohon saat ini belum memiliki pekerjaan tetap.",
            estimatedTime = "",
            requiredAttachments = listOf(AttachmentSlot.KTP, AttachmentSlot.KK),
            optionalAttachments = listOf(AttachmentSlot.PENDUKUNG_1),
        ),
    )

    fun attachmentDisplay(serviceCode: String, slot: AttachmentSlot): Pair<String, String> = when {
        serviceCode == "F.09" && slot == AttachmentSlot.KTP ->
            "e-KTP Pemohon" to "Foto e-KTP pemohon / pelapor yang masih terbaca jelas."
        serviceCode == "F.09" && slot == AttachmentSlot.KK ->
            "Kartu Keluarga (KK) Almarhum / Almarhumah" to "Foto Kartu Keluarga almarhum/almarhumah yang masih terbaca jelas."
        serviceCode == "F.09" && slot == AttachmentSlot.PENDUKUNG_1 ->
            "Dokumen Pendukung" to "Opsional — contoh: Surat Keterangan Kematian dari Rumah Sakit, Puskesmas, atau Bidan."
        serviceCode == "F.13" && slot == AttachmentSlot.KTP ->
            "e-KTP Pemohon" to "Foto e-KTP pemohon yang mengajukan surat domisili."
        else -> slot.label to slot.hint
    }

    fun serviceRequirements(service: ServiceDefinition): List<AttachmentRequirementDisplay> =
        service.requiredAttachments.map { slot ->
            val (label, hint) = attachmentDisplay(service.code, slot)
            AttachmentRequirementDisplay(slot = slot, label = label, hint = hint, isRequired = true)
        } + service.optionalAttachments.map { slot ->
            val (label, hint) = attachmentDisplay(service.code, slot)
            AttachmentRequirementDisplay(slot = slot, label = label, hint = hint, isRequired = false)
        }

    fun serviceByCode(code: String): ServiceDefinition =
        SERVICES.firstOrNull { it.code == code } ?: SERVICES.first()

    fun formatFullAddress(detail: String, rt: String, rw: String, lingkungan: String, short: Boolean = false): String {
        val parts = mutableListOf<String>()
        if (detail.isNotBlank()) parts.add(detail.trim())
        if (lingkungan.isNotBlank()) parts.add("Lingkungan $lingkungan")
        if (rt.isNotBlank() || rw.isNotBlank()) {
            val rtVal = rt.ifBlank { "000" }.padStart(3, '0')
            val rwVal = rw.ifBlank { "000" }.padStart(3, '0')
            parts.add("RT $rtVal / RW $rwVal")
        }
        val line1 = parts.joinToString(" ")
        val suffix = if (short) ADDRESS_SUFFIX_SHORT else ADDRESS_SUFFIX
        return if (line1.isBlank()) suffix else "$line1, $suffix"
    }

    fun formatStreetLine(detail: String, rt: String, rw: String, lingkungan: String): String {
        val parts = mutableListOf<String>()
        if (detail.isNotBlank()) parts.add(detail.trim())
        if (lingkungan.isNotBlank()) parts.add("Lingkungan $lingkungan")
        if (rt.isNotBlank() || rw.isNotBlank()) {
            val rtVal = rt.ifBlank { "000" }.padStart(3, '0')
            val rwVal = rw.ifBlank { "000" }.padStart(3, '0')
            parts.add("RT $rtVal / RW $rwVal")
        }
        return parts.joinToString(" ")
    }

    fun formatKtpAddress(
        dusun: String,
        rt: String,
        rw: String,
        desaKelurahan: String,
        kecamatan: String,
        kabKota: String,
    ): String {
        val d = dusun.trim()
        val r1 = rt.trim().let {
            when {
                it.isBlank() -> ""
                it.startsWith("RT", ignoreCase = true) -> it
                else -> "RT $it"
            }
        }
        val r2 = rw.trim().let {
            when {
                it.isBlank() -> ""
                it.startsWith("RW", ignoreCase = true) -> it
                else -> "RW $it"
            }
        }
        val line1 = listOf(d, r1, r2).filter { it.isNotBlank() }.joinToString(" ")
        val desa = desaKelurahan.trim()
        val kec = kecamatan.trim()
        val kab = kabKota.trim()
        val kecKab = listOf(kec, kab).filter { it.isNotBlank() }.joinToString(" ")
        val line2 = listOf(desa, kecKab).filter { it.isNotBlank() }.joinToString(", ")
        return listOf(line1, line2).filter { it.isNotBlank() }.joinToString("\n")
    }
}
