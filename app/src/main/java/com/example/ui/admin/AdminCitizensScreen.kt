package com.example.ui.admin

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.AppConstants
import com.example.data.model.CitizenRecord
import com.example.data.model.LetterSubmission
import com.example.data.model.UiState
import com.example.ui.components.AddressCascadeSection
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.LanteraDatePickerField
import com.example.ui.components.LanteraDropdown
import com.example.ui.components.LoadMoreListFooter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminCitizensScreen(
    citizensState: UiState<List<CitizenRecord>>,
    submissions: List<LetterSubmission>,
    isBusy: Boolean,
    onSaveCitizen: (CitizenRecord, () -> Unit) -> Unit,
    onDeleteCitizen: (String) -> Unit,
    hasMore: Boolean = false,
    isLoadingMore: Boolean = false,
    onLoadMore: () -> Unit = {},
) {
    var query by remember { mutableStateOf("") }
    var lingkunganFilter by remember { mutableStateOf<String?>(null) }
    var editingCitizen by remember { mutableStateOf<CitizenRecord?>(null) }
    var showFormSheet by remember { mutableStateOf(false) }
    var deletingCitizen by remember { mutableStateOf<CitizenRecord?>(null) }

    val submissionCountByNik = remember(submissions) {
        submissions.filter { it.nik.isNotBlank() }.groupingBy { it.nik }.eachCount()
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editingCitizen = CitizenRecord(); showFormSheet = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_citizen_fab"),
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "Tambah Data Warga")
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .statusBarsPadding()
                .padding(bottom = innerPadding.calculateBottomPadding()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Database Warga Terpusat", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Kelola data kependudukan Kelurahan Mekarsari. Data juga dapat disinkronkan langsung dari detail pengajuan surat.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Cari nama, NIK, No. KK, RT/RW...") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Hapus")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("citizen_search_input"),
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = lingkunganFilter == null,
                            onClick = { lingkunganFilter = null },
                            label = { Text("Semua") },
                        )
                    }
                    items(AppConstants.LINGKUNGAN_LIST) { ling ->
                        FilterChip(
                            selected = lingkunganFilter == ling,
                            onClick = { lingkunganFilter = ling },
                            label = { Text(ling) },
                        )
                    }
                }
            }

            when (citizensState) {
                is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                is UiState.Error -> Box(Modifier.fillMaxWidth().widthIn(max = 760.dp).padding(16.dp)) { ErrorStateCard(citizensState.message) }
                is UiState.Success -> {
                    val filtered = remember(citizensState.data, query, lingkunganFilter) {
                        val q = query.trim()
                        citizensState.data.filter { c ->
                            val lOk = lingkunganFilter == null || c.lingkungan.equals(lingkunganFilter, true)
                            val qOk = q.isEmpty() ||
                                c.fullName.contains(q, true) ||
                                c.nik.contains(q, true) ||
                                c.kkNumber.contains(q, true) ||
                                c.phone.contains(q, true) ||
                                c.rt.contains(q, true) ||
                                c.rw.contains(q, true)
                            lOk && qOk
                        }
                    }
                    if (filtered.isEmpty()) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth().widthIn(max = 760.dp).padding(16.dp),
                        ) {
                            EmptyStateCard(
                                title = "Belum ada data warga",
                                subtitle = "Tambahkan data kependudukan baru dengan tombol + atau simpan langsung dari pengajuan surat warga.",
                                actionLabel = "Tambah Warga",
                                onAction = { editingCitizen = CitizenRecord(); showFormSheet = true },
                            )
                            if (citizensState.data.isNotEmpty()) {
                                LoadMoreListFooter(
                                    hasMore = hasMore,
                                    isLoadingMore = isLoadingMore,
                                    onLoadMore = onLoadMore,
                                    testTag = "admin_citizens_load_more",
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 88.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            items(filtered, key = { it.id }) { citizen ->
                                val reqCount = submissionCountByNik[citizen.nik] ?: 0
                                Box(Modifier.fillMaxWidth().widthIn(max = 760.dp)) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(18.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { editingCitizen = citizen; showFormSheet = true },
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(14.dp),
                                        ) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.primaryContainer,
                                                shape = CircleShape,
                                                modifier = Modifier.size(46.dp),
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(
                                                        (citizen.fullName.firstOrNull() ?: 'W').uppercase(),
                                                        style = MaterialTheme.typography.titleMedium,
                                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    )
                                                }
                                            }
                                            Spacer(Modifier.width(12.dp))
                                            Column(Modifier.weight(1f)) {
                                                Text(citizen.fullName, style = MaterialTheme.typography.titleSmall)
                                                Text("NIK: ${citizen.nik}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                Text(
                                                    "${citizen.lingkungan} • RT ${citizen.rt}/RW ${citizen.rw} • $reqCount ajuan",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                                    color = MaterialTheme.colorScheme.secondary,
                                                )
                                            }
                                            IconButton(onClick = { deletingCitizen = citizen }) {
                                                Icon(Icons.Outlined.Delete, contentDescription = "Hapus warga", tint = MaterialTheme.colorScheme.error)
                                            }
                                        }
                                    }
                                }
                            }
                            if (hasMore || isLoadingMore) {
                                item(key = "load_more_footer") {
                                    Box(Modifier.fillMaxWidth().widthIn(max = 760.dp)) {
                                        LoadMoreListFooter(
                                            hasMore = hasMore,
                                            isLoadingMore = isLoadingMore,
                                            onLoadMore = onLoadMore,
                                            testTag = "admin_citizens_load_more",
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFormSheet && editingCitizen != null) {
        val initial = editingCitizen!!
        var nik by remember(initial) { mutableStateOf(initial.nik) }
        var kk by remember(initial) { mutableStateOf(initial.kkNumber) }
        var fullName by remember(initial) { mutableStateOf(initial.fullName) }
        var birthPlace by remember(initial) { mutableStateOf(initial.birthPlace) }
        var birthDate by remember(initial) { mutableStateOf(initial.birthDate) }
        var gender by remember(initial) { mutableStateOf(initial.gender) }
        var religion by remember(initial) { mutableStateOf(initial.religion) }
        var maritalStatus by remember(initial) { mutableStateOf(initial.maritalStatus) }
        var occupation by remember(initial) { mutableStateOf(initial.occupation) }
        var phone by remember(initial) { mutableStateOf(initial.phone) }
        var lingkungan by remember(initial) { mutableStateOf(initial.lingkungan) }
        var rw by remember(initial) { mutableStateOf(initial.rw) }
        var rt by remember(initial) { mutableStateOf(initial.rt) }
        var addressDetail by remember(initial) { mutableStateOf(initial.addressDetail) }
        var notes by remember(initial) { mutableStateOf(initial.notes) }

        ModalBottomSheet(onDismissRequest = { showFormSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(if (initial.id.isBlank()) "Tambah Data Warga" else "Edit Data Warga", style = MaterialTheme.typography.titleLarge)
                OutlinedTextField(value = nik, onValueChange = { nik = it.filter { c -> c.isDigit() }.take(16) }, label = { Text("NIK (16 digit) *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = kk, onValueChange = { kk = it.filter { c -> c.isDigit() }.take(16) }, label = { Text("No. Kartu Keluarga (KK)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = { Text("Nama Lengkap *") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = birthPlace, onValueChange = { birthPlace = it }, label = { Text("Tempat Lahir") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f))
                    LanteraDatePickerField(
                        label = "Tgl. Lahir",
                        value = birthDate,
                        onDateSelected = { birthDate = it },
                        modifier = Modifier.weight(1f),
                        testTag = "admin_citizen_birth_date",
                    )
                }
                LanteraDropdown("Jenis Kelamin", gender, AppConstants.GENDER_OPTIONS, { gender = it })
                LanteraDropdown("Agama", religion, AppConstants.RELIGION_OPTIONS, { religion = it })
                LanteraDropdown("Status Perkawinan", maritalStatus, AppConstants.MARITAL_STATUS_OPTIONS, { maritalStatus = it })
                OutlinedTextField(value = occupation, onValueChange = { occupation = it }, label = { Text("Pekerjaan") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("No. HP / WhatsApp") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                AddressCascadeSection(
                    lingkungan = lingkungan,
                    rw = rw,
                    rt = rt,
                    addressDetail = addressDetail,
                    onLingkunganChange = { lingkungan = it },
                    onRwChange = { rw = it },
                    onRtChange = { rt = it },
                    onAddressDetailChange = { addressDetail = it },
                )
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Catatan") }, minLines = 2, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = {
                        onSaveCitizen(
                            CitizenRecord(
                                id = initial.id,
                                nik = nik,
                                kkNumber = kk,
                                fullName = fullName,
                                birthPlace = birthPlace,
                                birthDate = birthDate,
                                gender = gender,
                                religion = religion,
                                maritalStatus = maritalStatus,
                                occupation = occupation,
                                phone = phone,
                                lingkungan = lingkungan,
                                rw = rw,
                                rt = rt,
                                addressDetail = addressDetail,
                                notes = notes,
                            )
                        ) { showFormSheet = false }
                    },
                    enabled = !isBusy && nik.length >= 8 && fullName.trim().length >= 2,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                ) {
                    if (isBusy) CircularProgressIndicator(Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                    else Text("Simpan Data Warga")
                }
            }
        }
    }

    deletingCitizen?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingCitizen = null },
            title = { Text("Hapus Data Warga?") },
            text = { Text("Data kependudukan ${target.fullName} (NIK: ${target.nik}) akan dihapus.") },
            confirmButton = {
                TextButton(onClick = { onDeleteCitizen(target.id); deletingCitizen = null }) {
                    Text("Hapus", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { deletingCitizen = null }) { Text("Batal") } },
        )
    }
}
