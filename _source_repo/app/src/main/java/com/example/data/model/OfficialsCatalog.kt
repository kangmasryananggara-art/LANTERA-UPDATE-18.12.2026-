package com.example.data.model

object OfficialsCatalog {

    fun normalizeTerritoryCode(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        return if (digits.isEmpty()) "" else digits.toInt().toString().padStart(3, '0')
    }

    fun lingkunganForRw(rwPadded: String): String {
        val norm = normalizeTerritoryCode(rwPadded)
        return AppConstants.RW_BY_LINGKUNGAN.entries
            .firstOrNull { (_, rws) -> norm in rws }
            ?.key
            .orEmpty()
    }

    private fun rwEntry(num: Int, name: String, phone: String): OfficialRecord {
        val d2 = num.toString().padStart(2, '0')
        val d3 = num.toString().padStart(3, '0')
        val code = "RW$d2"
        return OfficialRecord(
            id = code,
            kodeWilayah = code,
            role = "rw",
            rw = d3,
            rt = "",
            lingkungan = lingkunganForRw(d3),
            name = name,
            phone = phone,
            jabatan = "KETUA RW. $d2",
            active = true,
        )
    }

    private fun rtEntry(rwNum: Int, rtNum: Int, name: String, phone: String): OfficialRecord {
        val rw2 = rwNum.toString().padStart(2, '0')
        val rt2 = rtNum.toString().padStart(2, '0')
        val rw3 = rwNum.toString().padStart(3, '0')
        val rt3 = rtNum.toString().padStart(3, '0')
        val code = "RW$rw2-RT$rt2"
        return OfficialRecord(
            id = code,
            kodeWilayah = code,
            role = "rt",
            rw = rw3,
            rt = rt3,
            lingkungan = lingkunganForRw(rw3),
            name = name,
            phone = phone,
            jabatan = "KETUA RT. $rt2/$rw2",
            active = true,
        )
    }

    val RW_OFFICIALS: List<OfficialRecord> = listOf(
        rwEntry(1, "CICIH SUWIARTI, SE", ""),
        rwEntry(2, "UNDANG YUHANA", "082260187310"),
        rwEntry(3, "UJANG SUPARDI", "08121412645"),
        rwEntry(4, "HERI HERDIANA", "081320486245"),
        rwEntry(5, "ASEP HIDAYAT, MM", "081320694433"),
        rwEntry(6, "YOSEP MARDIANTO ASSYARI", "081220302772"),
        rwEntry(7, "TATI MULYATI", "081222089836"),
        rwEntry(8, "SAYID", "087842327107"),
        rwEntry(9, "NY. LILIS", ""),
        rwEntry(10, "NURHOLIS MUIZ", "082130753656"),
        rwEntry(11, "DEDE SURYANA, S.IP", "081122331971"),
        rwEntry(12, "D. SUBROTO", "082118741091"),
        rwEntry(13, "NY. ELIS HODIJAH", "081312944800"),
        rwEntry(14, "SUSI SUSILAWATI", "082120495926"),
        rwEntry(15, "LINA NAWANGSIH", "082317169982"),
        rwEntry(16, "ENDANG UHENDI", "085700605652"),
        rwEntry(17, "DADANG SUKANDI", "082260271669"),
        rwEntry(18, "SAIFUDIN ABDUL KOHAR", "085224665225"),
        rwEntry(19, "DEDI KURNIAWAN, SH", "085962869434"),
        rwEntry(20, "DIKY NURGUNADI", "082299192566"),
        rwEntry(21, "RIO ERYANTO", "082129837936"),
        rwEntry(22, "ELAN SUHERLAN", "081321647164"),
        rwEntry(23, "ASEP HARJANA", ""),
        rwEntry(24, "ASEP ANTON HERDIANSAH", ""),
        rwEntry(25, "OMAN SUDIRMAN", "081222940217"),
    )

    val RT_OFFICIALS: List<OfficialRecord> = listOf(
        // RW 01
        rtEntry(1, 1, "ROMY SUGANDA", ""),
        rtEntry(1, 2, "YANA SURYANA", "085223133025"),
        rtEntry(1, 3, "NENI ROHAENI", "085323001003"),
        rtEntry(1, 4, "DODI SUPRIADI", "081546963938"),
        // RW 02
        rtEntry(2, 1, "TATANG SURYANA", "085323096100"),
        rtEntry(2, 2, "MARYONO", "082321611741"),
        rtEntry(2, 3, "ASEP MUSTARAM", "082117705591"),
        rtEntry(2, 4, "ZAPRIADI", "085223928240"),
        // RW 03
        rtEntry(3, 1, "LILI SUHERLI", ""),
        rtEntry(3, 2, "H. SUKARAHARJA", "081222979000"),
        rtEntry(3, 3, "NY. EMIYANA", ""),
        rtEntry(3, 4, "IVAN NUGRAHA", "08933564372"),
        // RW 04
        rtEntry(4, 1, "IRMAN FIRMANSYAH", "081383456155"),
        rtEntry(4, 2, "LIA SOLIAH", "081322557954"),
        rtEntry(4, 3, "II HABIBAH", "085701542292"),
        // RW 05
        rtEntry(5, 1, "NY. YATI KUSMAYATI", "085315761717"),
        rtEntry(5, 2, "NOVIANTI, S.IP", ""),
        rtEntry(5, 3, "DODI RISNANDAR", "082299192837"),
        rtEntry(5, 4, "SAEP SUDRAJAT", "085950313469"),
        rtEntry(5, 5, "YAYAT HIDAYAT", "087880310363"),
        // RW 06
        rtEntry(6, 1, "DIDI HERDIANA", ""),
        rtEntry(6, 2, "SUDIRRO DWI SANTOSO", "087773765630"),
        rtEntry(6, 3, "AWANG DARMAWAN", "08522700899"),
        rtEntry(6, 4, "DANI KUSWANDA", "082298518129"),
        // RW 07
        rtEntry(7, 1, "ASEP SURYAMAN", "087817863591"),
        rtEntry(7, 2, "HARI SUSANTO", ""),
        rtEntry(7, 3, "SUTARNO HADISISWOYO", ""),
        rtEntry(7, 4, "IRSAD MAULANA", "0895370192213"),
        rtEntry(7, 5, "ANJAR MAULANA", "082116333242"),
        // RW 08
        rtEntry(8, 1, "NANA SUPRIATNA", "085942142229"),
        rtEntry(8, 2, "YUSUP SUPANDI", "082319885889"),
        rtEntry(8, 3, "MAMAN SUWARMAN", "085223248998"),
        rtEntry(8, 4, "AGUS RACMAT DIANTO", ""),
        rtEntry(8, 5, "HERMAWAN", "085223617619"),
        // RW 09
        rtEntry(9, 1, "IDIR PATAH", "0895361068769"),
        rtEntry(9, 2, "NY. LINA TRISLINAWATI", "082119579556"),
        rtEntry(9, 3, "NY. ETI ROHMAWATI", "088218254367"),
        // RW 10
        rtEntry(10, 1, "AEP SAEPUDIN", ""),
        rtEntry(10, 2, "IMAN NURAHMAT", ""),
        rtEntry(10, 3, "HESTY ROHAYATI", "085323686590"),
        rtEntry(10, 4, "UUS RUSMAYA", ""),
        // RW 11
        rtEntry(11, 1, "OOM PURNOMO", ""),
        rtEntry(11, 2, "TURSITI SUNDARI, SH", "081381656072"),
        rtEntry(11, 3, "WAWAN SUHERWAN", ""),
        rtEntry(11, 4, "UJANG SUHADA", ""),
        rtEntry(11, 5, "SYARIP MAULANA", "081220573072"),
        rtEntry(11, 6, "AGUS SOLEH", "085285082539"),
        // RW 12
        rtEntry(12, 1, "PARULIAN MANURUNG", ""),
        rtEntry(12, 2, "ENDANG TARSIDI", "081221640861"),
        rtEntry(12, 3, "NY. SUSI SUGIARTI", ""),
        rtEntry(12, 4, "LALAN SUPARLAN, SE", ""),
        rtEntry(12, 5, "ENI SUHERNI", "085314456120"),
        rtEntry(12, 6, "NIA KURNIAWAN", ""),
        // RW 13
        rtEntry(13, 1, "NY. ROSITA", ""),
        rtEntry(13, 2, "INA LUSIANA", "082120317303"),
        rtEntry(13, 3, "HENDI", ""),
        rtEntry(13, 4, "NY. UNING", ""),
        // RW 14
        rtEntry(14, 1, "KARSO", ""),
        rtEntry(14, 2, "IKIN SUGIARTO", ""),
        rtEntry(14, 3, "ACEP IWAN", "081324617784"),
        rtEntry(14, 4, "UKAENAH", "082217188283"),
        rtEntry(14, 5, "HERI SURYAMAN", ""),
        // RW 15
        rtEntry(15, 1, "REDI ROHMAYADI", ""),
        rtEntry(15, 2, "BUDIYANTO", ""),
        rtEntry(15, 3, "RAHMAN RAMDANI", "081223323292"),
        // RW 16
        rtEntry(16, 1, "ASEP SURYANA KUSNADI, A.Ma. Pd", "082116947595"),
        rtEntry(16, 2, "JAJA SARJA", "085188249967"),
        rtEntry(16, 3, "AR-AR SUGIHARTO", ""),
        // RW 17
        rtEntry(17, 1, "DIAN KUSDIAN", ""),
        rtEntry(17, 2, "UJANG SUHERMAN", ""),
        rtEntry(17, 3, "JAMALUDIN", "082295086162"),
        // RW 18
        rtEntry(18, 1, "YAYA SURYA", "081313858742"),
        rtEntry(18, 2, "NY. SUSI", ""),
        rtEntry(18, 3, "RAHMAT KURNIA", "082260023273"),
        rtEntry(18, 4, "DEDE SAHRODIN", "082318179558"),
        // RW 19
        rtEntry(19, 1, "UYUN", "081461220860"),
        rtEntry(19, 2, "BUDI HERDIANTO", "085294031377"),
        rtEntry(19, 3, "TOTO HIMAWAN SUANTO", ""),
        rtEntry(19, 4, "ENDI ROHAENDI", "081222405003"),
        // RW 20
        rtEntry(20, 1, "TONI HERDIANA", "08988122583"),
        rtEntry(20, 2, "ANI YULIANI", "089517598904"),
        rtEntry(20, 3, "INEU ROSALINA", "085294821480"),
        rtEntry(20, 4, "CUCU ROHMANSYAH", ""),
        // RW 21
        rtEntry(21, 1, "ENUNG NURJANAH", "085294447288"),
        rtEntry(21, 2, "ABUN RUHIANA", ""),
        rtEntry(21, 3, "NY. SRI WAHYUNI", ""),
        rtEntry(21, 4, "HERMAN SUDRAJAT", ""),
        // RW 22
        rtEntry(22, 1, "NY. ELIN NURTINI", ""),
        rtEntry(22, 2, "DENI HERDIANSYAH", "082128462811"),
        rtEntry(22, 3, "AMAN", "081311845472"),
        // RW 23
        rtEntry(23, 1, "YOGI MAULANA MALIK", ""),
        rtEntry(23, 2, "HOLI SUJALI", ""),
        // RW 24
        rtEntry(24, 1, "SURATMAN", ""),
        rtEntry(24, 2, "SURYADI", ""),
        rtEntry(24, 3, "EDI SURYADI", "085601680082"),
        // RW 25
        rtEntry(25, 1, "ADANG SUDIANTO", ""),
        rtEntry(25, 2, "NONOK SUTARSIH", "0895800647621"),
        rtEntry(25, 3, "NENG RATNINGSIH", ""),
        rtEntry(25, 4, "DIRIN", ""),
    )

    val ALL_OFFICIALS: List<OfficialRecord> = RW_OFFICIALS + RT_OFFICIALS

    private val rtByRwMap: Map<String, List<String>> = RT_OFFICIALS
        .groupBy { it.rw }
        .mapValues { (_, list) -> list.map { it.rt }.sorted() }

    fun rtOptionsForRw(rw: String): List<String> {
        val norm = normalizeTerritoryCode(rw)
        return rtByRwMap[norm]?.takeIf { it.isNotEmpty() } ?: AppConstants.RT_OPTIONS
    }

    fun mergeWithRemote(remote: List<OfficialRecord>): List<OfficialRecord> {
        val byCode = remote.associateBy { it.kodeWilayah.uppercase() }
        val merged = ALL_OFFICIALS.map { seed ->
            val override = byCode[seed.kodeWilayah.uppercase()]
            if (override != null) {
                seed.copy(
                    name = override.name.ifBlank { seed.name },
                    phone = override.phone,
                    jabatan = override.jabatan.ifBlank { seed.jabatan },
                    lingkungan = override.lingkungan.ifBlank { seed.lingkungan },
                    nik = override.nik,
                    credentialUsername = override.credentialUsername,
                    inviteId = override.inviteId,
                    active = override.active,
                    updatedAt = override.updatedAt,
                )
            } else {
                seed
            }
        }
        val knownCodes = ALL_OFFICIALS.map { it.kodeWilayah.uppercase() }.toSet()
        val extras = remote.filter { it.kodeWilayah.uppercase() !in knownCodes }
        return merged + extras
    }
}
