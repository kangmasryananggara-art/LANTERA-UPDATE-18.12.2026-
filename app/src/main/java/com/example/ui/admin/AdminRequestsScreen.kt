package com.example.ui.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.TableView
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.AppConstants
import com.example.data.model.AppRole
import com.example.data.model.LetterSubmission
import com.example.data.model.SubmissionStatus
import com.example.data.model.UiState
import com.example.ui.citizen.SubmissionSummaryCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.LanteraDropdown
import com.example.ui.components.LoadMoreListFooter

private enum class FoSourceFilter(val label: String) {
    ALL("Semua"),
    CITIZEN("Warga (RT/RW)"),
    FO("Ajuan FO"),
}

@Composable
fun AdminRequestsScreen(
    submissionsState: UiState<List<LetterSubmission>>,
    initialStatusFilter: SubmissionStatus?,
    onSelectSubmission: (LetterSubmission) -> Unit,
    onOpenExportExcel: () -> Unit,
    viewerRole: AppRole = AppRole.ADMIN,
    onOpenNewSubmission: () -> Unit = {},
    hasMore: Boolean = false,
    isLoadingMore: Boolean = false,
    onLoadMore: () -> Unit = {},
) {
    val isFrontOffice = viewerRole == AppRole.FRONT_OFFICE
    val isSupervisor = viewerRole == AppRole.SUPERVISOR
    val isAdmin = viewerRole == AppRole.ADMIN

    val availableStatuses = remember(viewerRole) {
        when (viewerRole) {
            AppRole.SUPERVISOR -> listOf(
                SubmissionStatus.MENUNGGU_SUPERVISOR,
                SubmissionStatus.DIPROSES,
                SubmissionStatus.DISETUJUI,
                SubmissionStatus.SELESAI,
                SubmissionStatus.DITOLAK,
            )
            AppRole.FRONT_OFFICE -> SubmissionStatus.entries.filter {
                it != SubmissionStatus.MENUNGGU_RT && it != SubmissionStatus.MENUNGGU_RW
            }
            else -> SubmissionStatus.entries
        }
    }
    val sanitizedInitial = initialStatusFilter?.takeIf { it in availableStatuses }
    var query by remember { mutableStateOf("") }
    var statusFilter by remember(sanitizedInitial) { mutableStateOf(sanitizedInitial) }
    var sourceFilter by remember { mutableStateOf(FoSourceFilter.ALL) }
    var serviceFilter by remember { mutableStateOf("Semua Layanan") }
    var lingkunganFilter by remember { mutableStateOf("Semua Lingkungan") }
    val serviceOptions = remember { listOf("Semua Layanan") + AppConstants.SERVICES.map { "${it.code} - ${it.shortTitle}" } }
    val lingkunganOptions = remember { listOf("Semua Lingkungan") + AppConstants.LINGKUNGAN_LIST }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 760.dp)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        when {
                            isSupervisor -> "Persetujuan Supervisor"
                            isFrontOffice -> "Permohonan Front Office"
                            else -> "Kelola Permohonan"
                        },
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    Text(
                        when {
                            isSupervisor -> "Permohonan dari Front Office • Verifikasi, setujui, atau tolak."
                            isFrontOffice -> "Berkas warga terverifikasi RT/RW & ajuan Front Office Anda."
                            else -> "Verifikasi, edit data, ubah status, dan cetak PDF surat."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (isAdmin) {
                    FilledTonalIconButton(onClick = onOpenExportExcel) {
                        Icon(Icons.Outlined.TableView, contentDescription = "Ekspor Excel")
                    }
                } else if (isFrontOffice) {
                    FilledTonalIconButton(
                        onClick = onOpenNewSubmission,
                        modifier = Modifier.testTag("front_office_add_request_button"),
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = "Buat Pengajuan Surat")
                    }
                }
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Cari nama, NIK, kode tracking, nomor surat...") },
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
                modifier = Modifier.fillMaxWidth().testTag("admin_search_input"),
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = statusFilter == null,
                        onClick = { statusFilter = null },
                        label = { Text("Semua") },
                    )
                }
                items(availableStatuses) { st ->
                    FilterChip(
                        selected = statusFilter == st,
                        onClick = { statusFilter = st },
                        label = { Text(st.shortLabel) },
                    )
                }
            }
            if (isFrontOffice) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(FoSourceFilter.entries) { src ->
                        FilterChip(
                            selected = sourceFilter == src,
                            onClick = { sourceFilter = src },
                            label = { Text(src.label) },
                            modifier = Modifier.testTag("fo_source_filter_${src.name.lowercase()}"),
                        )
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                LanteraDropdown(
                    label = "Jenis Surat",
                    value = serviceFilter,
                    options = serviceOptions,
                    onSelect = { serviceFilter = it },
                    modifier = Modifier.weight(1f),
                )
                LanteraDropdown(
                    label = "Lingkungan",
                    value = lingkunganFilter,
                    options = lingkunganOptions,
                    onSelect = { lingkunganFilter = it },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        when (submissionsState) {
            is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            is UiState.Error -> Box(Modifier.fillMaxWidth().widthIn(max = 760.dp).padding(16.dp)) { ErrorStateCard(submissionsState.message) }
            is UiState.Success -> {
                val filtered = remember(submissionsState.data, query, statusFilter, sourceFilter, serviceFilter, lingkunganFilter, isFrontOffice) {
                    val q = query.trim()
                    val activeStatus = statusFilter
                    val svcCode = if (serviceFilter.startsWith("F.")) serviceFilter.substringBefore(" ") else null
                    submissionsState.data.filter { sub ->
                        val stOk = activeStatus == null || sub.status == activeStatus.name
                        val srcOk = !isFrontOffice || when (sourceFilter) {
                            FoSourceFilter.ALL -> true
                            FoSourceFilter.CITIZEN -> !sub.createdByFrontOffice()
                            FoSourceFilter.FO -> sub.createdByFrontOffice()
                        }
                        val svcOk = svcCode == null || sub.serviceCode == svcCode
                        val lingOk = lingkunganFilter == "Semua Lingkungan" || sub.lingkungan.equals(lingkunganFilter, true)
                        val qOk = q.isEmpty() ||
                            sub.applicantName.contains(q, true) ||
                            sub.nik.contains(q, true) ||
                            sub.trackingCode.contains(q, true) ||
                            sub.letterNumber.contains(q, true) ||
                            sub.serviceCode.contains(q, true) ||
                            sub.serviceName.contains(q, true) ||
                            sub.purpose.contains(q, true)
                        stOk && srcOk && svcOk && lingOk && qOk
                    }
                }
                if (filtered.isEmpty()) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth().widthIn(max = 760.dp).padding(16.dp),
                    ) {
                        EmptyStateCard(
                            title = "Belum ada permohonan sesuai filter",
                            subtitle = when {
                                isSupervisor -> "Belum ada permohonan dari Front Office yang cocok dengan filter ini."
                                isFrontOffice -> "Belum ada berkas warga atau ajuan Front Office yang cocok dengan filter ini."
                                else -> "Ubah kata kunci pencarian atau reset filter untuk melihat data lainnya."
                            },
                        )
                        if (submissionsState.data.isNotEmpty()) {
                            LoadMoreListFooter(
                                hasMore = hasMore,
                                isLoadingMore = isLoadingMore,
                                onLoadMore = onLoadMore,
                                testTag = "admin_requests_load_more",
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(filtered, key = { it.id }) { sub ->
                            Box(Modifier.fillMaxWidth().widthIn(max = 760.dp)) {
                                SubmissionSummaryCard(sub = sub, showApplicant = true, onClick = { onSelectSubmission(sub) })
                            }
                        }
                        if (hasMore || isLoadingMore) {
                            item(key = "load_more_footer") {
                                Box(Modifier.fillMaxWidth().widthIn(max = 760.dp)) {
                                    LoadMoreListFooter(
                                        hasMore = hasMore,
                                        isLoadingMore = isLoadingMore,
                                        onLoadMore = onLoadMore,
                                        testTag = "admin_requests_load_more",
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
