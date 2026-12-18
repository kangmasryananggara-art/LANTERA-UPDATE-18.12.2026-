package com.example.ui.citizen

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.LetterSubmission
import com.example.data.model.SubmissionStatus
import com.example.data.model.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.LoadMoreListFooter
import com.example.ui.components.StatusBadge
import com.example.util.FormatUtils

@Composable
fun CitizenHistoryScreen(
    submissionsState: UiState<List<LetterSubmission>>,
    onSelectSubmission: (LetterSubmission) -> Unit,
    onStartNew: () -> Unit,
    hasMore: Boolean = false,
    isLoadingMore: Boolean = false,
    onLoadMore: () -> Unit = {},
) {
    var query by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf<SubmissionStatus?>(null) }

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
                .widthIn(max = 720.dp)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Lacak Berkas", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Pantau alur verifikasi RT → RW → Kelurahan hingga surat Disetujui, Selesai, atau Ditolak.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Cari kode tracking, jenis surat, keperluan...") },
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
                modifier = Modifier.fillMaxWidth().testTag("history_search_input"),
            )
            val allItems = (submissionsState as? UiState.Success)?.data.orEmpty()
            val statusCounts = remember(allItems) { allItems.groupingBy { it.status }.eachCount() }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = statusFilter == null,
                        onClick = { statusFilter = null },
                        label = {
                            Text(if (allItems.isNotEmpty()) "Semua (${allItems.size})" else "Semua")
                        },
                    )
                }
                items(SubmissionStatus.entries.filter { it != SubmissionStatus.MENUNGGU_SUPERVISOR }) { st ->
                    val count = statusCounts[st.name] ?: 0
                    FilterChip(
                        selected = statusFilter == st,
                        onClick = { statusFilter = st },
                        label = {
                            Text(if (count > 0) "${st.shortLabel} ($count)" else st.shortLabel)
                        },
                    )
                }
            }
        }

        when (submissionsState) {
            is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            is UiState.Error -> Box(Modifier.fillMaxWidth().widthIn(max = 720.dp).padding(16.dp)) {
                ErrorStateCard(submissionsState.message)
            }
            is UiState.Success -> {
                val filtered = remember(submissionsState.data, query, statusFilter) {
                    val q = query.trim()
                    val activeFilter = statusFilter
                    submissionsState.data.filter { sub ->
                        val stOk = activeFilter == null || sub.status == activeFilter.name
                        val qOk = q.isEmpty() ||
                            sub.trackingCode.contains(q, true) ||
                            sub.serviceCode.contains(q, true) ||
                            sub.serviceName.contains(q, true) ||
                            sub.purpose.contains(q, true) ||
                            sub.letterNumber.contains(q, true)
                        stOk && qOk
                    }
                }
                if (filtered.isEmpty()) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp).padding(16.dp),
                    ) {
                        EmptyStateCard(
                            title = if (submissionsState.data.isEmpty()) "Belum ada pengajuan surat" else "Tidak ditemukan",
                            subtitle = if (submissionsState.data.isEmpty()) {
                                "Ajukan layanan surat untuk mulai melacak progresnya di sini."
                            } else {
                                "Ubah kata kunci pencarian atau filter status."
                            },
                            actionLabel = if (submissionsState.data.isEmpty()) "Ajukan Layanan" else null,
                            onAction = if (submissionsState.data.isEmpty()) onStartNew else null,
                        )
                        if (submissionsState.data.isNotEmpty()) {
                            LoadMoreListFooter(
                                hasMore = hasMore,
                                isLoadingMore = isLoadingMore,
                                onLoadMore = onLoadMore,
                                testTag = "citizen_history_load_more",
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
                            Box(Modifier.fillMaxWidth().widthIn(max = 720.dp)) {
                                SubmissionSummaryCard(sub = sub, showApplicant = false, onClick = { onSelectSubmission(sub) })
                            }
                        }
                        if (hasMore || isLoadingMore) {
                            item(key = "load_more_footer") {
                                Box(Modifier.fillMaxWidth().widthIn(max = 720.dp)) {
                                    LoadMoreListFooter(
                                        hasMore = hasMore,
                                        isLoadingMore = isLoadingMore,
                                        onLoadMore = onLoadMore,
                                        testTag = "citizen_history_load_more",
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

@Composable
fun SubmissionSummaryCard(
    sub: LetterSubmission,
    showApplicant: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("submission_card_${sub.trackingCode}"),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(6.dp),
                    ) {
                        Text(
                            sub.serviceCode,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                    Text(
                        sub.trackingCode,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                StatusBadge(sub.statusEnum())
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        sub.serviceName,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (showApplicant) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "${sub.applicantName} • Lingk. ${sub.lingkungan.ifBlank { "-" }} RT ${sub.rt}/RW ${sub.rw}",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (sub.purpose.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "Keperluan: ${sub.purpose}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(Modifier.width(6.dp))
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            val stagePill = when {
                sub.createdByFrontOffice() -> "Ajuan FO"
                sub.bypassedByAdmin -> "Bypass Admin"
                sub.rwVerified -> "RT & RW ✓"
                sub.rtVerified -> "RT ✓"
                else -> null
            }
            val useTertiaryPill = sub.bypassedByAdmin || sub.createdByFrontOffice()
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        FormatUtils.formatDateTime(sub.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (stagePill != null) {
                        Surface(
                            color = if (useTertiaryPill) {
                                MaterialTheme.colorScheme.tertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.secondaryContainer
                            },
                            shape = RoundedCornerShape(6.dp),
                        ) {
                            Text(
                                text = stagePill,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (useTertiaryPill) {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                },
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                if (sub.letterNumber.isNotBlank()) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "No: ${sub.letterNumber}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
